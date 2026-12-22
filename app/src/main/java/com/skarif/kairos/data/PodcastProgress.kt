package com.skarif.kairos.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Per podcast episode: where you stopped, the moments you bookmarked, and whether you finished it. */
class PodcastProgress(context: Context) {
    private val prefs = context.getSharedPreferences("podcasts", Context.MODE_PRIVATE)

    private val _played = MutableStateFlow(prefs.getStringSet("played", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet())
    val played: StateFlow<Set<Long>> = _played.asStateFlow()

    private val _marks = MutableStateFlow<Map<Long, List<Long>>>(emptyMap())
    /** Bookmarks (ms) of the episodes read so far; call [loadMarks] for an episode first. */
    val marks: StateFlow<Map<Long, List<Long>>> = _marks.asStateFlow()

    private fun readResume(): List<Long> = prefs.all.keys.filter { it.startsWith("at:") }
        .mapNotNull { k -> k.removePrefix("at:").toLongOrNull()?.takeIf { prefs.contains("pos:$it") && it !in _played.value } }
        .sortedByDescending { prefs.getLong("at:$it", 0) }

    private val _resume = MutableStateFlow(readResume())
    /** Episodes with a saved place and not finished, last listened first. */
    val resume: StateFlow<List<Long>> = _resume.asStateFlow()

    fun position(id: Long): Long = prefs.getLong("pos:$id", 0)

    fun savePosition(id: Long, ms: Long) {
        prefs.edit { putLong("pos:$id", ms); putLong("at:$id", System.currentTimeMillis()) }
        if (_resume.value.firstOrNull() != id) _resume.value = listOf(id) + (_resume.value - id)
    }

    fun setPlayed(id: Long, played: Boolean) {
        _played.value = if (played) _played.value + id else _played.value - id
        prefs.edit {
            putStringSet("played", _played.value.mapTo(HashSet()) { it.toString() })
            if (played) { remove("pos:$id"); remove("at:$id") } // finished: next time it starts from the top
        }
        if (played) _resume.value = _resume.value - id
    }

    fun loadMarks(id: Long) {
        if (id in _marks.value) return
        val l = prefs.getString("marks:$id", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        _marks.value = _marks.value + (id to l)
    }

    fun addMark(id: Long, ms: Long) {
        loadMarks(id)
        val l = (_marks.value[id].orEmpty() + ms).distinct().sorted()
        _marks.value = _marks.value + (id to l)
        prefs.edit { putString("marks:$id", l.joinToString(",")) }
    }

    fun removeMark(id: Long, ms: Long) {
        val l = _marks.value[id].orEmpty() - ms
        _marks.value = _marks.value + (id to l)
        prefs.edit { putString("marks:$id", l.joinToString(",")) }
    }

    /** Everything here, for a backup; null when there is nothing. Episode ids are made from their address, so they are the same on every phone. */
    fun toJson(): JSONObject? {
        val o = JSONObject()
        prefs.all.forEach { (k, v) ->
            when {
                k.startsWith("pos:") || k.startsWith("at:") -> o.put(k, v as Long)
                k.startsWith("marks:") -> (v as? String)?.takeIf { it.isNotEmpty() }?.let { o.put(k, it) }
            }
        }
        if (_played.value.isNotEmpty()) o.put("played", JSONArray(_played.value.map { it.toString() }))
        return o.takeIf { it.length() > 0 }
    }

    /** Adds a backup's: the place listened to last wins, bookmarks are joined, finished stays finished. */
    fun merge(o: JSONObject) {
        val done = o.optJSONArray("played")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).toLongOrNull() } }.orEmpty()
        _played.value = _played.value + done
        prefs.edit {
            putStringSet("played", _played.value.mapTo(HashSet()) { it.toString() })
            o.keys().asSequence().filter { it.startsWith("at:") }.forEach { k ->
                val id = k.removePrefix("at:")
                if (o.getLong(k) > prefs.getLong(k, 0) && o.has("pos:$id")) { putLong(k, o.getLong(k)); putLong("pos:$id", o.getLong("pos:$id")) }
            }
            o.keys().asSequence().filter { it.startsWith("marks:") }.forEach { k ->
                val all = (prefs.getString(k, "").orEmpty().split(',') + o.getString(k).split(',')).mapNotNull { it.toLongOrNull() }.distinct().sorted()
                putString(k, all.joinToString(","))
            }
        }
        _marks.value = emptyMap()
        _resume.value = readResume()
    }
}
