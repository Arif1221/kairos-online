package com.skarif.kairos.ui

import com.skarif.kairos.data.DownloadMode
import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.song
import com.skarif.kairos.online.onlineId
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DownloadTaskTest {
    private fun task(videoId: String, mode: DownloadMode) =
        DownloadTask(song(onlineId(videoId), title = videoId).copy(fileName = videoId, volume = ONLINE_VOLUME), mode)

    @Test fun waitingDownloadsSurviveAClosedApp() {
        val back = DownloadTask.decode(DownloadTask.encode(listOf(task("abc", DownloadMode.AUDIO_VIDEO), task("def", DownloadMode.SAVE_TO_PHONE))))
        assertEquals(listOf("abc" to DownloadMode.AUDIO_VIDEO, "def" to DownloadMode.SAVE_TO_PHONE), back.map { it.song.fileName to it.mode })
        assertEquals(onlineId("abc"), back[0].song.id)
        assertEquals(0, DownloadTask.decode(null).size)
        assertEquals(0, DownloadTask.decode("broken").size)
    }

    @Test fun cancellingASaveToPhoneKeepsTheDownloadInKairos() {
        for (mode in listOf(DownloadMode.SAVE_TO_PHONE, DownloadMode.SAVE_VIDEO_TO_PHONE)) for (had in listOf(true, false)) {
            assertEquals(DownloadTask.Cleanup.NOTHING, task("abc", mode).cleanup(had))
        }
        assertEquals(DownloadTask.Cleanup.VIDEO, task("abc", DownloadMode.AUDIO_VIDEO).cleanup(audioWasDownloaded = true))
        assertEquals(DownloadTask.Cleanup.ALL, task("abc", DownloadMode.AUDIO_ONLY).cleanup(audioWasDownloaded = false))
    }

    @Test fun whyADownloadFailedIsKept() {
        val t = task("abc", DownloadMode.AUDIO_ONLY)
        val back = DownloadTask.decode(DownloadTask.encode(listOf(DownloadTask(t.song, t.mode, "Connection timed out"), t)))
        assertEquals(listOf("Connection timed out", null), back.map { it.error })
    }
}
