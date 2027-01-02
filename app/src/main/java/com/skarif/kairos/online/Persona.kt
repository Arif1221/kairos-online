package com.skarif.kairos.online

import org.json.JSONArray
import org.json.JSONObject

/*
 * Who you are in Listen together: a name, a built-in picture and a colour. It travels inside the room's sealed messages and nowhere
 * else. Kairos on Windows has the same in src/lib/profile.ts: change them together.
 */

enum class Picture(val label: String) { RECORD("Record"), CAT("Cat"), MOON("Moon"), TAPE("Tape"), GHOST("Ghost"), FLOWER("Flower"), CUP("Cup"), LETTER("First letter") }

data class Persona(val id: String, val name: String, val pic: Picture, val colour: Int, val on: String = "", val host: Boolean = false) {
    fun json(): JSONObject = JSONObject().put("i", id).put("n", name).put("p", pic.name.lowercase()).put("c", colour).put("d", on).apply { if (host) put("h", 1) }

    companion object {
        val COLOURS = listOf(0xFFF0A24A, 0xFFE8615A, 0xFFC86AD8, 0xFF6F7BF0, 0xFF3AA0E8, 0xFF35B08C, 0xFF8A8F9C)
        private const val LONGEST = 24
        private val HIDDEN = Regex("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}&&[^\\u200c\\u200d]]")

        /** One line, without the characters that turn or hide text. */
        fun cleanName(s: String): String = s.replace(Regex("\\s+"), " ").replace(HIDDEN, "").trim().let { t -> if (t.codePointCount(0, t.length) <= LONGEST) t else t.substring(0, t.offsetByCodePoints(0, LONGEST)) }

        /** Someone in the room; from outside, so nothing in it is trusted to have the right shape. */
        fun parse(o: JSONObject?): Persona? = o?.let {
            Persona(
                o.optString("i").take(16), cleanName(o.optString("n")), Picture.entries.firstOrNull { it.name.equals(o.optString("p"), true) } ?: Picture.LETTER,
                o.optInt("c").takeIf { it in COLOURS.indices } ?: 0, o.optString("d").takeIf { it == "android" || it == "windows" } ?: "", o.optInt("h") == 1,
            )
        }
        fun parse(a: JSONArray?): List<Persona> = (0 until minOf(a?.length() ?: 0, 50)).mapNotNull { parse(a!!.optJSONObject(it)) }

        /** "You, Rahul and Priya", "You, Rahul and 3 others". */
        fun together(people: List<Persona>, me: String): String {
            val others = people.filter { it.id != me }.map { it.name.ifEmpty { "a friend" } }
            val all = listOf("You") + if (others.size > 3) listOf(others[0], "${others.size - 1} others") else others
            return if (all.size < 2) "You" else all.dropLast(1).joinToString(", ") + " and " + all.last()
        }
        fun firstLetter(name: String): String = if (name.isEmpty()) "?" else name.substring(0, name.offsetByCodePoints(0, 1)).uppercase()
    }
}
