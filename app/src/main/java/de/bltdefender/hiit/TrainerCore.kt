package de.bltdefender.hiit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Anzeige-Daten des laufenden Abschnitts. */
data class RunUi(
    val round: Int,
    val kind: Kind,
    val phase: String,
    val count: String,
    val title: String,
    val chip: String,
    val note: String,
    val images: List<String>,
    /** Hinweis, wenn das Foto nur eine verwandte Übung zeigt. */
    val imageNote: String,
)

/** Anzeige-Daten nach einer Runde. */
data class DoneUi(val round: Int, val last: Boolean, val title: String, val sub: String)

/**
 * Zustand und Ablauf des Trainings. Enthält keine Android-Klassen, sondern nur die Schnittstellen
 * [AudioPort] und [StatePort], damit der Ablauf auf der JVM getestet werden kann.
 */
class TrainerCore(
    val catalog: Catalog,
    private val store: StatePort,
    private val audio: AudioPort,
    private val scope: CoroutineScope,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L },
    private val fadeStepMs: Long = 70L,
    private val startLoop: Boolean = true,
    private val wallClock: () -> Long = { System.currentTimeMillis() },
) {
    var app by mutableStateOf(store.load(catalog))
        private set

    /** Aktueller Abschnitt, null wenn kein Training läuft. */
    var run by mutableStateOf<RunUi?>(null)
        private set

    /** Verbleibende Sekunden des aktuellen Abschnitts. */
    var secs by mutableIntStateOf(0)
        private set

    var paused by mutableStateOf(false)
        private set

    /** Rundenende-Ansicht, null solange nicht angezeigt. */
    var done by mutableStateOf<DoneUi?>(null)
        private set

    private var steps: List<Step> = emptyList()
    private var roundIdx = 0
    private var si = 0
    private var endAt = 0L
    private var remaining = 0L
    private var lastSec = -1
    private var sessionId = 0L
    private var loop: Job? = null
    private var fade: Job? = null
    private var baseVol = -1

    init {
        // Falls die App beendet wurde, während die Musik leiser gestellt war: Lautstärke wiederherstellen.
        val b = store.duckBase
        if (b >= 0) {
            audio.setMusicVolume(b)
            store.duckBase = -1
        }
    }

    fun update(f: (AppState) -> AppState) {
        app = f(app)
        store.save(app)
    }

    // ---------- Pläne ----------

    fun newPlan() = update { Plans.create(it, wallClock(), Plans.newId()) }
    fun copyPlan() = update { Plans.copy(it, Plans.newId()) }
    fun deletePlan(id: String) = update { Plans.delete(it, id) }
    fun selectPlan(id: String) = update { Plans.select(it, id) }
    fun editPlan(f: (Plan) -> Plan) = update { Plans.edit(it, f) }
    fun toggleSel(id: String, on: Boolean) = update { Plans.toggleSel(it, id, on) }
    fun applySel() = update { Plans.applySel(it) }
    fun resetSel() = update { Plans.resetSel(it) }

    /** Schaltet eine Übung direkt im Plan um (Auswahl im Plan-Dialog). */
    fun togglePlanExercise(id: String, on: Boolean) = update { a ->
        Plans.edit(a) { p -> p.copy(ex = if (on) (if (p.ex.contains(id)) p.ex else p.ex + id) else p.ex - id) }
    }

    // ---------- Training ----------

    fun startRound(ri: Int) {
        val r = app.rounds.getOrNull(ri) ?: return
        if (r.ex.isEmpty()) return
        if (sessionId == 0L) sessionId = System.currentTimeMillis()
        roundIdx = ri
        steps = Engine.steps(r, app.set.prep)
        paused = false
        done = null
        if (app.set.autoMusic && !audio.musicActive()) audio.mediaKey(AudioPort.KEY_PLAY)
        duck(false)
        enter(0, clock())
        loop?.cancel()
        if (startLoop) {
            loop = scope.launch {
                while (isActive) {
                    tick()
                    delay(100)
                }
            }
        }
    }

    private fun ceilSec(ms: Long): Int = ((ms + 999) / 1000).toInt()

    private fun enter(i: Int, t0: Long) {
        si = i
        val st = steps[i]
        endAt = t0 + st.seconds * 1000L
        lastSec = -1
        onStep(st)
        paint(st)
        secs = ceilSec(endAt - clock())
    }

    /** Wird alle 100 ms aufgerufen. */
    fun tick() {
        if (paused || run == null) return
        var t = clock()
        while (t >= endAt) {
            if (si + 1 >= steps.size) {
                endRound()
                return
            }
            enter(si + 1, endAt)
            t = clock()
        }
        val s = ceilSec(endAt - t)
        if (s != lastSec) {
            lastSec = s
            secs = s
            if (s in 1..3 && app.set.tone) audio.beepCountdown()
        }
    }

    private fun exercises(): List<Exercise> = app.rounds[roundIdx].ex.map { catalog.byId.getValue(it) }

    private fun paint(st: Step) {
        val r = app.rounds[roundIdx]
        val ex = exercises()
        val total = ex.size
        run = when (st.kind) {
            Kind.PREP -> {
                val e = ex[0]
                RunUi(roundIdx, st.kind, "Bereit", "$total Übungen", "Als Nächstes: ${e.name}", catalog.pos(e).cue, "", e.images, e.imageNote)
            }
            Kind.WORK -> {
                val e = ex[st.i]
                val nx = ex.getOrNull(st.i + 1)
                val note = if (nx == null) {
                    "Letzte Übung dieser Runde"
                } else {
                    (if (r.rest > 0) "Danach ${r.rest} s Pause, dann ${nx.name}" else "Danach: ${nx.name}") +
                        (if (nx.position != e.position) ", ${catalog.pos(nx).label}" else "")
                }
                RunUi(roundIdx, st.kind, "Übung", "${st.i + 1} von $total", e.name, catalog.pos(e).label, note, e.images, e.imageNote)
            }
            Kind.REST -> {
                val cur = ex[st.i]
                val nx = ex[st.i + 1]
                val note = if (nx.position != cur.position) {
                    "Position wechselt: ${catalog.pos(cur).label} zu ${catalog.pos(nx).label}"
                } else {
                    ""
                }
                RunUi(
                    roundIdx, st.kind, "Pause", "${st.i + 1} von $total geschafft",
                    "Als Nächstes: ${nx.name}", posCue(catalog, cur.position, nx).chip, note, nx.images, nx.imageNote,
                )
            }
        }
    }

    private fun onStep(st: Step) {
        val ex = exercises()
        val s = app.set
        when (st.kind) {
            Kind.PREP -> {
                val e = ex[0]
                if (s.speech) audio.say("Runde ${roundIdx + 1}. Erste Übung: ${e.name}. ${catalog.pos(e).cue}.")
                if (s.vib) audio.vibrate(longArrayOf(0, 60))
            }
            Kind.WORK -> {
                if (s.tone) audio.beepGo()
                if (s.vib) audio.vibrate(longArrayOf(0, 200))
                duck(false)
            }
            Kind.REST -> {
                val cur = ex[st.i]
                val nx = ex[st.i + 1]
                if (s.tone) audio.beepRest()
                if (s.vib) audio.vibrate(longArrayOf(0, 100, 60, 100))
                if (s.speech) audio.say("Pause. Als Nächstes ${nx.name}. ${posCue(catalog, cur.position, nx).speech}.")
                duck(true)
            }
        }
    }

    fun pauseToggle() {
        if (run == null) return
        if (paused) {
            paused = false
            endAt = clock() + remaining
        } else {
            paused = true
            remaining = maxOf(endAt - clock(), 0L)
        }
    }

    /** Springt zum nächsten Abschnitt. */
    fun skip() {
        if (run == null) return
        paused = false
        if (si + 1 >= steps.size) endRound() else enter(si + 1, clock())
    }

    private fun endRound() {
        loop?.cancel()
        loop = null
        val ri = roundIdx
        val r = app.rounds[ri]
        val last = ri >= app.rounds.size - 1
        val entry = HistEntry(
            System.currentTimeMillis(), sessionId, ri + 1, r.work, r.rest,
            r.ex.map { catalog.byId.getValue(it).name },
        )
        update { it.copy(hist = (it.hist + entry).takeLast(60)) }
        run = null
        paused = false
        done = DoneUi(
            ri, last,
            if (last) "Training geschafft" else "Runde ${ri + 1} geschafft",
            "${r.ex.size} Übungen. " +
                if (last) "Gut gemacht." else "Die Musik läuft leiser weiter. Starte die nächste Runde, wenn du bereit bist.",
        )
        if (app.set.tone) audio.beepRoundEnd()
        if (app.set.vib) audio.vibrate(longArrayOf(0, 300, 100, 300))
        if (app.set.speech) audio.say(if (last) "Training geschafft. Gut gemacht." else "Runde ${ri + 1} geschafft.")
        if (last) {
            if (app.set.autoMusic) audio.mediaKey(AudioPort.KEY_PAUSE)
            duck(false)
        } else {
            duck(true)
        }
    }

    /** Schließt die Trainingsansicht. [finished] heißt: ganzes Training abgeschlossen. */
    fun closeWorkout(finished: Boolean) {
        loop?.cancel()
        loop = null
        audio.stopSpeech()
        run = null
        done = null
        paused = false
        if (finished) sessionId = 0L
        duck(false)
    }

    fun setFeedback(load: Boolean, value: String) {
        val h = app.hist.lastOrNull() ?: return
        val n = if (load) h.copy(load = value) else h.copy(knee = value)
        update { it.copy(hist = it.hist.dropLast(1) + n) }
    }

    // ---------- Musiklautstärke ----------

    private fun duck(on: Boolean) {
        if (on) {
            if (!app.set.duckEnabled) return
            if (baseVol < 0) {
                baseVol = audio.musicVolume()
                store.duckBase = baseVol
            }
            if (baseVol <= 0) return
            fadeTo((baseVol * app.set.duck / 100f).roundToInt(), false)
        } else {
            if (baseVol < 0) return
            fadeTo(baseVol, true)
        }
    }

    private fun fadeTo(target: Int, restore: Boolean) {
        fade?.cancel()
        fade = scope.launch {
            var cur = audio.musicVolume()
            while (cur != target) {
                cur += if (target > cur) 1 else -1
                audio.setMusicVolume(cur)
                if (fadeStepMs > 0) delay(fadeStepMs)
            }
            if (restore) {
                baseVol = -1
                store.duckBase = -1
            }
        }
    }

    // ---------- Tests und Texte ----------

    fun testSound() {
        audio.beepGo()
        audio.say("Pause. Als Nächstes Air Squat. Aufstehen.")
        audio.vibrate(longArrayOf(0, 200))
    }

    fun testDuck() {
        if (run != null) return
        duck(true)
        scope.launch {
            delay(4000)
            if (run == null) duck(false)
        }
    }

    private fun dateText(ms: Long): String = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(Date(ms))

    fun sessionText(): String {
        val rows = app.hist.filter { it.sid == sessionId }
        return "HIIT-Training ${dateText(wallClock())}, Plan ${app.plan.name}\n" + rows.joinToString("\n") { histLine(it, false) }
    }

    fun historyText(): String =
        if (app.hist.isEmpty()) "Noch kein Verlauf." else app.hist.joinToString("\n") { histLine(it, true) }

    private fun histLine(h: HistEntry, withDate: Boolean): String =
        (if (withDate) dateText(h.d) + " " else "") +
            "Runde ${h.r}: ${h.work} s Übung, ${h.rest} s Pause, ${h.ex.size} Übungen (${h.ex.joinToString(", ")}). " +
            "Belastung: ${h.load ?: "keine Angabe"}. Knie: ${h.knee ?: "keine Angabe"}."

    fun selectionText(): String {
        val l = catalog.exercises.filter { app.sel.contains(it.id) }
        return if (l.isEmpty()) "Noch nichts ausgewählt." else l.withIndex().joinToString("\n") {
            "${it.index + 1}. ${it.value.name} (${catalog.pos(it.value).label})"
        }
    }

    /** Stellt die Lautstärke wieder her und gibt Ressourcen frei. */
    fun shutdown() {
        loop?.cancel()
        fade?.cancel()
        if (baseVol >= 0) {
            audio.setMusicVolume(baseVol)
            store.duckBase = -1
            baseVol = -1
        }
        audio.release()
    }
}
