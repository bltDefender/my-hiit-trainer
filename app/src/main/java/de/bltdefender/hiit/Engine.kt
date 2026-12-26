package de.bltdefender.hiit

import kotlin.math.roundToInt

enum class Kind { PREP, WORK, REST }

/** Ein Abschnitt einer Runde. [i] ist der Index der Übung in der Runde. */
data class Step(val kind: Kind, val seconds: Int, val i: Int)

object Engine {
    /**
     * Ablauf einer Runde: optional Vorbereitung, dann je Übung Arbeit und (außer nach der letzten) Pause.
     * Pause 0 lässt die Pausen weg.
     */
    fun steps(r: RoundCfg, prep: Int): List<Step> {
        val l = ArrayList<Step>()
        if (prep > 0) l.add(Step(Kind.PREP, prep, 0))
        for (i in r.ex.indices) {
            l.add(Step(Kind.WORK, r.work, i))
            if (i < r.ex.size - 1 && r.rest > 0) l.add(Step(Kind.REST, r.rest, i))
        }
        return l
    }

    fun estSeconds(r: RoundCfg, prep: Int): Int =
        prep + r.ex.size * r.work + maxOf(r.ex.size - 1, 0) * r.rest

    fun fmtMin(seconds: Int): String = "ca. " + maxOf((seconds / 60f).roundToInt(), 1) + " min"

    /** Sortiert stabil nach Ausgangsposition, damit weniger Lagewechsel nötig sind. */
    fun sortByPosition(ids: List<String>, cat: Catalog): List<String> =
        ids.withIndex()
            .sortedWith(
                compareBy<IndexedValue<String>>(
                    { cat.positionOrder.indexOf(cat.byId.getValue(it.value).position) },
                    { it.index },
                )
            )
            .map { it.value }

    fun fmtTime(s: Int): String =
        if (s >= 100) "${s / 60}:${(s % 60).toString().padStart(2, '0')}" else maxOf(s, 0).toString()
}

/** Hinweis zur Ausgangsposition der nächsten Übung. */
data class PosCue(val chip: String, val speech: String)

fun posCue(cat: Catalog, from: String?, to: Exercise): PosCue {
    val p = cat.pos(to)
    return if (from != null && from == to.position) {
        PosCue("Position bleibt: ${p.label}", "Position bleibt: ${p.label}")
    } else {
        PosCue(p.cue, "${p.cue}, ${p.label}")
    }
}
