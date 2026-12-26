package de.bltdefender.hiit

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class RoundCfg(val work: Int, val rest: Int, val ex: List<String>)

data class Settings(
    val tone: Boolean = true,
    val speech: Boolean = true,
    val vib: Boolean = true,
    val prep: Int = 8,
    /** Musik-Lautstärke in den Pausen absenken. */
    val duckEnabled: Boolean = true,
    /** Anteil der Übungslautstärke in Prozent. */
    val duck: Int = 50,
    /** Beim Start Play senden, am Ende Pause (Medientasten, funktioniert mit Spotify). */
    val autoMusic: Boolean = false,
    val playlist: String = "",
)

data class HistEntry(
    val d: Long,
    val sid: Long,
    val r: Int,
    val work: Int,
    val rest: Int,
    val ex: List<String>,
    val load: String? = null,
    val knee: String? = null,
)

/** Zeiten einer Runde. Die Übungen gehören zum Plan und sind für alle Runden gleich. */
data class RoundTimes(val work: Int, val rest: Int)

/** Ein Trainingsplan für einen Termin. [at] ist der geplante Start (Epoch-Millisekunden). */
data class Plan(
    val id: String,
    val name: String,
    val at: Long,
    val ex: List<String>,
    val times: List<RoundTimes>,
)


data class AppState(
    val plans: List<Plan> = listOf(Presets.starter("starter", Plans.nextQuarter(System.currentTimeMillis()))),
    val activeId: String = plans.first().id,
    /** Auswahl im Katalog (Entwurf). Wird mit "In Plan übernehmen" in den aktiven Plan geschrieben. */
    val sel: List<String> = plans.first().ex,
    val set: Settings = Settings(),
    val hist: List<HistEntry> = emptyList(),
) {
    val plan: Plan get() = plans.firstOrNull { it.id == activeId } ?: plans.first()

    /** Die drei Runden des aktiven Plans: eigene Zeiten, gemeinsame Übungen. */
    val rounds: List<RoundCfg> get() = plan.times.map { RoundCfg(it.work, it.rest, plan.ex) }
}

object Presets {
    val times: List<RoundTimes> = listOf(RoundTimes(30, 10), RoundTimes(40, 10), RoundTimes(35, 20))

    /** Platzhalter aus Einstiegsübungen zum Ausprobieren. */
    fun starter(id: String, at: Long): Plan = Plan(
        id, "Einstieg", at,
        listOf(
            "vorfuss-jack", "air-squat", "hohes-marschieren", "sumo-squat", "wadenheben", "good-morning",
            "push-up", "plank", "superman", "reverse-snow-angel", "dead-bug", "triceps-dip",
        ),
        times,
    )
}

/** Reine Funktionen auf dem Zustand: Pläne anlegen, kopieren, löschen, wechseln, bearbeiten. */
object Plans {
    const val ROUNDS = 3
    private const val QUARTER = 15 * 60_000L

    fun newId(): String = java.util.UUID.randomUUID().toString().take(8)

    /** Nächste volle Viertelstunde nach [now]. */
    fun nextQuarter(now: Long): Long = (now / QUARTER + 1) * QUARTER

    fun shiftDays(at: Long, days: Int): Long {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = at
        c.add(java.util.Calendar.DAY_OF_YEAR, days)
        return c.timeInMillis
    }

    fun shiftMinutes(at: Long, minutes: Int): Long = at + minutes * 60_000L

    private fun clamp(v: Int, lo: Int, hi: Int): Int = if (v < lo) lo else if (v > hi) hi else v

    private fun fix(p: Plan): Plan = p.copy(
        name = p.name.take(40),
        ex = p.ex.distinct(),
        times = (0 until ROUNDS).map { i ->
            val t = p.times.getOrNull(i) ?: Presets.times[i]
            RoundTimes(clamp(t.work, 5, 300), clamp(t.rest, 0, 300))
        },
    )

    private fun activate(a: AppState, p: Plan, plans: List<Plan>): AppState =
        a.copy(plans = plans, activeId = p.id, sel = p.ex)

    /** Neuer, leerer Plan für die nächste Viertelstunde. Er wird aktiv. */
    fun create(a: AppState, now: Long, id: String): AppState {
        val p = Plan(id, "Neuer Plan", nextQuarter(now), emptyList(), Presets.times)
        return activate(a, p, a.plans + p)
    }

    /** Kopie des aktiven Plans für den Folgetag. Sie wird aktiv. */
    fun copy(a: AppState, id: String): AppState {
        val src = a.plan
        val p = fix(src.copy(id = id, name = (src.name.take(30) + " (Kopie)"), at = shiftDays(src.at, 1)))
        return activate(a, p, a.plans + p)
    }

    /** Löscht einen Plan. Der letzte verbleibende Plan bleibt erhalten. */
    fun delete(a: AppState, id: String): AppState {
        if (a.plans.size <= 1 || a.plans.none { it.id == id }) return a
        val rest = a.plans.filter { it.id != id }
        if (a.activeId != id) return a.copy(plans = rest)
        val next = rest.sortedBy { it.at }.first()
        return activate(a, next, rest)
    }

    /** Wechselt den aktiven Plan. Der Katalog zeigt danach dessen Übungen als angehakt. */
    fun select(a: AppState, id: String): AppState {
        val p = a.plans.firstOrNull { it.id == id } ?: return a
        return activate(a, p, a.plans)
    }

    /** Ändert den aktiven Plan. Ändern sich dabei die Übungen, folgt die Katalog-Auswahl. */
    fun edit(a: AppState, f: (Plan) -> Plan): AppState {
        val old = a.plan
        val new = fix(f(old))
        val plans = a.plans.map { if (it.id == old.id) new else it }
        return a.copy(plans = plans, sel = if (new.ex != old.ex) new.ex else a.sel)
    }

    /** Schaltet eine Übung im Entwurf des Katalogs um. */
    fun toggleSel(a: AppState, id: String, on: Boolean): AppState =
        a.copy(sel = if (on) (if (a.sel.contains(id)) a.sel else a.sel + id) else a.sel - id)

    /** Übernimmt die Katalog-Auswahl in den aktiven Plan: Reihenfolge bleibt, Neues kommt ans Ende. */
    fun applySel(a: AppState): AppState {
        val keep = a.plan.ex.filter { a.sel.contains(it) }
        val added = a.sel.filter { !a.plan.ex.contains(it) }
        return edit(a) { it.copy(ex = keep + added) }
    }

    /** Verwirft Änderungen im Katalog und zeigt wieder die Übungen des Plans. */
    fun resetSel(a: AppState): AppState = a.copy(sel = a.plan.ex)

    /** Gibt es Katalog-Änderungen, die noch nicht im Plan sind? */
    fun pending(a: AppState): Boolean = a.sel.toSet() != a.plan.ex.toSet()
}

object StateJson {
    fun toJson(a: AppState): JSONObject {
        val o = JSONObject()
        o.put("activeId", a.activeId)
        o.put("sel", JSONArray(a.sel))
        val plans = JSONArray()
        for (p in a.plans) {
            val times = JSONArray()
            for (t in p.times) times.put(JSONObject().put("work", t.work).put("rest", t.rest))
            plans.put(
                JSONObject().put("id", p.id).put("name", p.name).put("at", p.at)
                    .put("ex", JSONArray(p.ex)).put("times", times)
            )
        }
        o.put("plans", plans)
        val s = a.set
        o.put(
            "set",
            JSONObject().put("tone", s.tone).put("speech", s.speech).put("vib", s.vib).put("prep", s.prep)
                .put("duckEnabled", s.duckEnabled).put("duck", s.duck).put("autoMusic", s.autoMusic)
                .put("playlist", s.playlist),
        )
        val hist = JSONArray()
        for (h in a.hist) {
            val ho = JSONObject().put("d", h.d).put("sid", h.sid).put("r", h.r).put("work", h.work)
                .put("rest", h.rest).put("ex", JSONArray(h.ex))
            if (h.load != null) ho.put("load", h.load)
            if (h.knee != null) ho.put("knee", h.knee)
            hist.put(ho)
        }
        o.put("hist", hist)
        return o
    }

    private fun clamp(v: Int, lo: Int, hi: Int): Int = if (v < lo) lo else if (v > hi) hi else v

    private fun parsePlan(o: JSONObject, cat: Catalog, now: Long): Plan {
        val times = ArrayList<RoundTimes>()
        val ta = o.optJSONArray("times")
        for (i in 0 until Plans.ROUNDS) {
            val t = ta?.optJSONObject(i)
            times.add(RoundTimes(clamp(t?.optInt("work", 30) ?: 30, 5, 300), clamp(t?.optInt("rest", 10) ?: 10, 0, 300)))
        }
        val ex = o.optJSONArray("ex")?.strings()?.filter { cat.byId.containsKey(it) }?.distinct() ?: emptyList()
        return Plan(
            id = o.optStr("id").ifEmpty { Plans.newId() },
            name = o.optStr("name").ifEmpty { "Plan" }.take(40),
            at = o.optLong("at", Plans.nextQuarter(now)),
            ex = ex,
            times = times,
        )
    }

    /** Liest den Zustand. Das ältere Format mit Übungen je Runde wird in einen Plan umgewandelt. */
    fun fromJson(o: JSONObject, cat: Catalog, now: Long = System.currentTimeMillis()): AppState {
        val plans = ArrayList<Plan>()
        if (o.has("plans")) {
            val pa = o.getJSONArray("plans")
            for (i in 0 until pa.length()) plans.add(parsePlan(pa.getJSONObject(i), cat, now))
        } else if (o.has("rounds")) {
            val ra = o.getJSONArray("rounds")
            val times = ArrayList<RoundTimes>()
            var ex: List<String> = emptyList()
            for (i in 0 until minOf(ra.length(), Plans.ROUNDS)) {
                val r = ra.getJSONObject(i)
                times.add(RoundTimes(clamp(r.optInt("work", 30), 5, 300), clamp(r.optInt("rest", 10), 0, 300)))
                if (i == 0) ex = r.getJSONArray("ex").strings().filter { cat.byId.containsKey(it) }.distinct()
            }
            while (times.size < Plans.ROUNDS) times.add(Presets.times[times.size])
            plans.add(Plan(Plans.newId(), "Plan 1", Plans.nextQuarter(now), ex, times))
        }
        if (plans.isEmpty()) plans.add(Presets.starter(Plans.newId(), Plans.nextQuarter(now)))

        val activeId = o.optStr("activeId").let { id -> if (plans.any { it.id == id }) id else plans.first().id }
        val active = plans.first { it.id == activeId }
        val sel = if (o.has("sel")) o.getJSONArray("sel").strings().filter { cat.byId.containsKey(it) }.distinct() else active.ex

        var set = Settings()
        if (o.has("set")) {
            val s = o.getJSONObject("set")
            set = Settings(
                tone = s.optBoolean("tone", true),
                speech = s.optBoolean("speech", true),
                vib = s.optBoolean("vib", true),
                prep = clamp(s.optInt("prep", 8), 0, 30),
                duckEnabled = s.optBoolean("duckEnabled", true),
                duck = clamp(s.optInt("duck", 50), 10, 100),
                autoMusic = s.optBoolean("autoMusic", false),
                playlist = s.optStr("playlist"),
            )
        }

        val hist = ArrayList<HistEntry>()
        if (o.has("hist")) {
            val ha = o.getJSONArray("hist")
            for (i in 0 until ha.length()) {
                val h = ha.getJSONObject(i)
                hist.add(
                    HistEntry(
                        d = h.getLong("d"),
                        sid = h.optLong("sid", 0L),
                        r = h.getInt("r"),
                        work = h.getInt("work"),
                        rest = h.getInt("rest"),
                        ex = h.getJSONArray("ex").strings(),
                        load = if (h.has("load")) h.getString("load") else null,
                        knee = if (h.has("knee")) h.getString("knee") else null,
                    )
                )
            }
        }
        return AppState(plans, activeId, sel, set, hist.takeLast(60))
    }
}

/** Speicher-Schnittstelle, damit der Ablauf ohne Android getestet werden kann. */
interface StatePort {
    fun load(cat: Catalog): AppState
    fun save(a: AppState)

    /** Ausgangslautstärke, solange die Musik leiser gestellt ist (Sicherung gegen Absturz), sonst -1. */
    var duckBase: Int
}

class Store(ctx: Context) : StatePort {
    private val p = ctx.getSharedPreferences("hiit", Context.MODE_PRIVATE)

    override fun load(cat: Catalog): AppState {
        val s = p.getString("state", null) ?: return AppState()
        return try {
            StateJson.fromJson(JSONObject(s), cat)
        } catch (e: Exception) {
            AppState()
        }
    }

    override fun save(a: AppState) {
        p.edit().putString("state", StateJson.toJson(a).toString()).apply()
    }

    override var duckBase: Int
        get() = p.getInt("duck_base", -1)
        set(v) {
            p.edit().putInt("duck_base", v).apply()
        }
}
