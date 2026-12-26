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

data class AppState(
    val sel: List<String> = emptyList(),
    val rounds: List<RoundCfg> = Presets.rounds,
    val set: Settings = Settings(),
    val hist: List<HistEntry> = emptyList(),
)

object Presets {
    /** Platzhalter aus Einstiegsübungen zum Ausprobieren. */
    val rounds: List<RoundCfg> = listOf(
        RoundCfg(
            30, 10,
            listOf(
                "vorfuss-jack", "air-squat", "hohes-marschieren", "sumo-squat", "wadenheben", "good-morning",
                "push-up", "plank", "superman", "reverse-snow-angel", "dead-bug", "triceps-dip",
            ),
        ),
        RoundCfg(
            40, 10,
            listOf(
                "star-reach-squat", "tempo-squat", "step-up", "wall-sit", "hohes-marschieren", "wadenheben",
                "push-up", "plank", "superman", "reverse-snow-angel", "dead-bug", "triceps-dip",
            ),
        ),
        RoundCfg(
            35, 20,
            listOf(
                "vorfuss-jack", "sumo-squat", "air-squat", "good-morning", "star-reach-squat", "wall-sit",
                "push-up", "plank", "reverse-snow-angel", "superman", "dead-bug", "triceps-dip",
            ),
        ),
    )
}

object StateJson {
    fun toJson(a: AppState): JSONObject {
        val o = JSONObject()
        o.put("sel", JSONArray(a.sel))
        val rounds = JSONArray()
        for (r in a.rounds) {
            rounds.put(JSONObject().put("work", r.work).put("rest", r.rest).put("ex", JSONArray(r.ex)))
        }
        o.put("rounds", rounds)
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

    fun fromJson(o: JSONObject, cat: Catalog): AppState {
        val sel = if (o.has("sel")) o.getJSONArray("sel").strings().filter { cat.byId.containsKey(it) } else emptyList()

        var rounds = Presets.rounds
        if (o.has("rounds")) {
            val ra = o.getJSONArray("rounds")
            if (ra.length() == 3) {
                val l = ArrayList<RoundCfg>()
                for (i in 0 until 3) {
                    val r = ra.getJSONObject(i)
                    l.add(
                        RoundCfg(
                            clamp(r.optInt("work", 30), 5, 300),
                            clamp(r.optInt("rest", 10), 0, 300),
                            r.getJSONArray("ex").strings().filter { cat.byId.containsKey(it) },
                        )
                    )
                }
                rounds = l
            }
        }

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
        return AppState(sel, rounds, set, hist.takeLast(60))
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
