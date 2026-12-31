package com.skarif.kairos.data

import android.util.AtomicFile
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * What was marked "Not for me" (song id and artist) while Home had Picked for you. Nothing uses it now, but it is the
 * listener's own: it stays in [file], in the form Picked for you wrote it, and goes along in every backup.
 */
class TurnedDown(file: File) {
    private val file = AtomicFile(file)

    private fun read(): JSONObject? = runCatching { JSONObject(file.readFully().decodeToString()) }.getOrNull()

    private fun JSONObject.no(): List<Pair<Long, String>> = optJSONArray("no")?.let { a ->
        (0 until a.length()).mapNotNull { a.optJSONArray(it) }.map { it.optLong(0) to it.optString(1) }
    }.orEmpty()

    @Synchronized fun all(): List<Pair<Long, String>> = read()?.no().orEmpty()

    /** Adds what a backup brings. An id of 0 is a song of another phone's own: only its artist counts. */
    @Synchronized fun merge(more: List<Pair<Long, String>>) {
        if (more.isEmpty()) return
        val old = read()
        val had = old?.no().orEmpty()
        val no = (more.filter { (id, by) -> id != 0L || had.none { it.second == by } } + had).distinct().takeLast(MOST)
        write((old ?: empty()).put("no", no.json()))
    }

    /** The listening history was deleted: the songs once picked from it go too, what was turned down stays. */
    @Synchronized fun forgetPicks() {
        val old = read() ?: return
        write(empty().put("turn", old.optInt("turn")).put("no", old.no().json()))
    }

    private fun empty() = JSONObject().put("at", 0L).put("turn", 0).put("songs", JSONArray())

    private fun List<Pair<Long, String>>.json() = JSONArray().also { a -> forEach { (id, by) -> a.put(JSONArray().put(id).put(by)) } }

    private fun write(o: JSONObject) {
        val out = file.startWrite()
        try { out.write(o.toString().toByteArray()); file.finishWrite(out) } catch (e: Exception) { file.failWrite(out); throw e }
    }

    private companion object { const val MOST = 400 }
}
