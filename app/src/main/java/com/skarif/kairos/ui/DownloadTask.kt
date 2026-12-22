package com.skarif.kairos.ui

import com.skarif.kairos.data.DownloadMode
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.itemFromJson
import com.skarif.kairos.online.toJson
import org.json.JSONArray

/** Why no download is running although some are waiting. */
enum class DownloadHold {
    NONE, PAUSED, OFFLINE, WIFI;

    /** A lost connection isn't one: those downloads fail by themselves, and a short drop shouldn't stop them. */
    val stopsRunning: Boolean get() = this == PAUSED || this == WIFI
}

/** The downloads waiting their turn, in order. Safe to use from the four workers and the screen at once. */
internal class DownloadLine {
    private val waiting = ArrayList<DownloadTask>()

    @Synchronized fun add(tasks: List<DownloadTask>) { waiting += tasks }
    /** Back to the front: it had already started. */
    @Synchronized fun putBack(task: DownloadTask) { waiting.add(0, task) }
    @Synchronized fun next(): DownloadTask? = waiting.removeFirstOrNull()
    @Synchronized fun remove(songId: Long) { waiting.removeAll { it.song.id == songId } }
    @Synchronized fun clear() = waiting.clear()
    @Synchronized fun ids(): List<Long> = waiting.map { it.song.id }

    /** Lets [songId] go next. False if it isn't waiting (any more). */
    @Synchronized fun moveFirst(songId: Long): Boolean {
        val i = waiting.indexOfFirst { it.song.id == songId }
        if (i < 0) return false
        waiting.add(0, waiting.removeAt(i))
        return true
    }
}

/** One song waiting or downloading, and what to make of it. */
internal class DownloadTask(
    val song: SongEntity, val mode: DownloadMode,
    /** Why it failed, for the ones waiting to be tried again. */
    val error: String? = null,
) {
    enum class Cleanup { NOTHING, VIDEO, ALL }

    /**
     * What cancelling deletes from the downloads inside Kairos. Saving to the phone only writes a
     * temporary file, so a song already downloaded in Kairos must stay as it is.
     */
    fun cleanup(audioWasDownloaded: Boolean): Cleanup = when {
        mode.toPhone -> Cleanup.NOTHING
        audioWasDownloaded -> Cleanup.VIDEO
        else -> Cleanup.ALL
    }

    companion object {
        /** The waiting downloads as text, so they carry on after the app was closed. */
        fun encode(tasks: List<DownloadTask>): String =
            JSONArray().apply { tasks.forEach { put(OnlineItem.Track(it.song).toJson().put("mode", it.mode.name).put("error", it.error)) } }.toString()

        fun decode(text: String?): List<DownloadTask> = runCatching {
            val arr = JSONArray(text ?: "[]")
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                (itemFromJson(o) as? OnlineItem.Track)?.let { DownloadTask(it.song, DownloadMode.valueOf(o.getString("mode")), o.optString("error").ifEmpty { null }) }
            }
        }.getOrDefault(emptyList())
    }
}
