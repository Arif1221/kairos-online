package com.skarif.kairos.ui

import com.skarif.kairos.data.DownloadMode
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.itemFromJson
import com.skarif.kairos.online.toJson
import org.json.JSONArray

/** One song waiting or downloading, and what to make of it. */
internal class DownloadTask(val song: SongEntity, val mode: DownloadMode) {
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
            JSONArray().apply { tasks.forEach { put(OnlineItem.Track(it.song).toJson().put("mode", it.mode.name)) } }.toString()

        fun decode(text: String?): List<DownloadTask> = runCatching {
            val arr = JSONArray(text ?: "[]")
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                (itemFromJson(o) as? OnlineItem.Track)?.let { DownloadTask(it.song, DownloadMode.valueOf(o.getString("mode"))) }
            }
        }.getOrDefault(emptyList())
    }
}
