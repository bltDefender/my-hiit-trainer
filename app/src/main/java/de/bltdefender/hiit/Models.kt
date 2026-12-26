package de.bltdefender.hiit

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Group(val id: String, val name: String, val short: String)
data class KneeInfo(val label: String, val text: String)
data class PositionInfo(val label: String, val cue: String)

data class Exercise(
    val id: String,
    val name: String,
    val group: String,
    val level: Int,
    val intensity: Int,
    val primary: List<String>,
    val secondary: List<String>,
    val knee: String,
    val kneeNote: String,
    val how: String,
    val easier: String,
    val harder: String,
    val images: List<String>,
    val imageKind: String,
    val imageNote: String,
    val position: String,
)

class Catalog(
    val levels: Map<Int, String>,
    val groups: List<Group>,
    val knee: Map<String, KneeInfo>,
    val muscles: Map<String, String>,
    val positions: Map<String, PositionInfo>,
    val positionOrder: List<String>,
    val exercises: List<Exercise>,
) {
    val byId: Map<String, Exercise> = exercises.associateBy { it.id }

    fun pos(e: Exercise): PositionInfo = positions.getValue(e.position)

    fun groupName(id: String): String = groups.firstOrNull { it.id == id }?.name ?: id

    companion object {
        fun load(ctx: Context): Catalog {
            val text = ctx.assets.open("catalog.json").bufferedReader().use { it.readText() }
            return parse(text)
        }

        fun parse(text: String): Catalog {
            val o = JSONObject(text)

            val levels = HashMap<Int, String>()
            val lv = o.getJSONObject("levels")
            for (k in lv.keys()) levels[k.toInt()] = lv.getString(k)

            val groups = ArrayList<Group>()
            val ga = o.getJSONArray("groups")
            for (i in 0 until ga.length()) {
                val g = ga.getJSONObject(i)
                groups.add(Group(g.getString("id"), g.getString("name"), g.optStr("short")))
            }

            val knee = LinkedHashMap<String, KneeInfo>()
            val ko = o.getJSONObject("knee")
            for (k in ko.keys()) {
                val v = ko.getJSONObject(k)
                knee[k] = KneeInfo(v.getString("label"), v.getString("text"))
            }

            val muscles = LinkedHashMap<String, String>()
            val mo = o.getJSONObject("muscles")
            for (k in mo.keys()) muscles[k] = mo.getString(k)

            val positions = LinkedHashMap<String, PositionInfo>()
            val po = o.getJSONObject("positions")
            for (k in po.keys()) {
                val v = po.getJSONObject(k)
                positions[k] = PositionInfo(v.getString("label"), v.getString("cue"))
            }

            val order = o.getJSONArray("positionOrder").strings()

            val exercises = ArrayList<Exercise>()
            val ea = o.getJSONArray("exercises")
            for (i in 0 until ea.length()) {
                val e = ea.getJSONObject(i)
                val m = e.getJSONObject("muscles")
                exercises.add(
                    Exercise(
                        id = e.getString("id"),
                        name = e.getString("name"),
                        group = e.getString("group"),
                        level = e.getInt("level"),
                        intensity = e.getInt("intensity"),
                        primary = m.getJSONArray("primary").strings(),
                        secondary = m.getJSONArray("secondary").strings(),
                        knee = e.getString("knee"),
                        kneeNote = e.optStr("kneeNote"),
                        how = e.optStr("how"),
                        easier = e.optStr("easier"),
                        harder = e.optStr("harder"),
                        images = e.getJSONArray("images").strings(),
                        imageKind = e.optStr("imageKind"),
                        imageNote = e.optStr("imageNote"),
                        position = e.getString("position"),
                    )
                )
            }
            return Catalog(levels, groups, knee, muscles, positions, order, exercises)
        }
    }
}

fun JSONArray.strings(): List<String> {
    val l = ArrayList<String>(length())
    for (i in 0 until length()) l.add(getString(i))
    return l
}

/** Wie optString, aber ein JSON-null wird zu "" (nicht zum Text "null"). */
fun JSONObject.optStr(key: String): String = if (isNull(key)) "" else getString(key)
