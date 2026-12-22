package com.skarif.kairos.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.DownloadInfo
import com.skarif.kairos.data.DownloadMode
import com.skarif.kairos.data.StreamQuality
import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.song
import com.skarif.kairos.online.Flavor
import com.skarif.kairos.online.OnlineMusic
import com.skarif.kairos.online.onlineId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Downloads that finish, or fail, when the test says so. */
internal class FakeDownloads : OnlineMusic by Flavor.online {
    val started = CopyOnWriteArrayList<String>()
    val stopped = CopyOnWriteArrayList<String>()
    val saved: MutableSet<String> = ConcurrentHashMap.newKeySet()
    var info: Map<String, DownloadInfo> = emptyMap()
    private val gates = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    override suspend fun download(context: Context, song: SongEntity, quality: StreamQuality, progress: (Float) -> Unit) {
        val gate = CompletableDeferred<Unit>()
        gates[song.fileName] = gate
        started += song.fileName
        progress(0.4f)
        try { gate.await() } catch (e: Throwable) { if (!gate.isCompleted) stopped += song.fileName; throw e }
        saved += song.fileName
    }
    fun finish(id: String) { gates.getValue(id).complete(Unit) }
    fun fail(id: String) { gates.getValue(id).completeExceptionally(IllegalStateException("boom")) }

    override fun isDownloaded(context: Context, song: SongEntity) = song.fileName in saved
    override fun downloadedIds(context: Context): Set<String> = saved.toSet()
    override fun downloadedVideoIds(context: Context): Set<String> = info.filterValues { it.videoBytes > 0 }.keys
    override fun downloadBytes(context: Context): Long = info.values.sumOf { it.bytes }
    override fun downloadInfo(context: Context) = info
    override fun removeDownload(context: Context, videoId: String) { saved -= videoId }
    override fun removeVideoDownload(context: Context, songId: String) {}
}

internal fun onlineSong(id: String, title: String = id) = song(onlineId(id), title = title).copy(fileName = id, volume = ONLINE_VOLUME, album = "")

/** The download queue itself: order, pause, Wi-Fi only and trying again, with the real workers. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DownloadQueueTest {
    private val app = ApplicationProvider.getApplicationContext<PlayerApp>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val fake = FakeDownloads()
    private lateinit var o: OnlineFeatures

    private fun network(vararg caps: Int) {
        val cm = app.getSystemService(ConnectivityManager::class.java)
        val nc = ShadowNetworkCapabilities.newInstance()
        caps.forEach { shadowOf(nc).addCapability(it) }
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, nc)
        shadowOf(cm).networkCallbacks.forEach { it.onCapabilitiesChanged(cm.activeNetwork!!, nc) }
    }
    private val mobile = intArrayOf(NetworkCapabilities.NET_CAPABILITY_INTERNET, NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    private val wifi = mobile + NetworkCapabilities.NET_CAPABILITY_NOT_METERED

    @Before fun open() {
        kotlinx.coroutines.runBlocking { app.container.settings.update { it.copy(fetchLyricsOnline = false, downloadWifiOnly = false) } }
        network(*wifi)
        o = OnlineFeatures(app, app.container, scope, seen = {}, online = fake)
        until("online") { o.downloadHold.value == DownloadHold.NONE }
    }
    @After fun close() = scope.cancel()

    private fun until(what: String, check: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!check()) { assertTrue("timed out waiting for: $what; started ${fake.started}, stopped ${fake.stopped}", System.currentTimeMillis() < end); Thread.sleep(10) }
    }
    private fun add(vararg ids: String) = o.download(ids.map { onlineSong(it) }, DownloadMode.AUDIO_ONLY)

    @Test fun nextJumpsTheLine() {
        add("a", "b", "c", "d", "e", "f", "g")
        until("four running") { fake.started.size == 4 }
        until("listed in order") { o.downloadingSongs.value.takeLast(3).map { it.fileName } == listOf("e", "f", "g") }
        o.downloadNext(onlineSong("g"))
        until("g leads the waiting ones") { o.downloadingSongs.value.takeLast(3).map { it.fileName } == listOf("g", "e", "f") }
        fake.finish("a")
        until("a fifth") { fake.started.size == 5 }
        assertEquals("g", fake.started[4])
    }

    @Test fun pauseStopsEverythingAndResumeCarriesOn() {
        add("a", "b", "c", "d", "e", "f")
        until("four running") { fake.started.size == 4 }
        o.pauseDownloads(true)
        until("all stopped") { fake.stopped.size == 4 }
        Thread.sleep(300)
        assertEquals("nothing may start while paused", 4, fake.started.size)
        assertEquals("nothing is lost", 6, o.downloadingSongs.value.size)
        o.pauseDownloads(false)
        until("running again") { fake.started.size == 8 }
        assertEquals("the ones that had begun go first", setOf("a", "b", "c", "d"), fake.started.subList(4, 8).toSet())
        listOf("a", "b", "c", "d").forEach(fake::finish)
        until("the rest") { fake.started.size == 10 }
        fake.finish("e"); fake.finish("f")
        until("done") { o.downloading.value.isEmpty() }
        assertEquals(6, fake.saved.size)
    }

    @Test fun wifiOnlyWaitsOnMobileData() {
        kotlinx.coroutines.runBlocking { app.container.settings.update { it.copy(downloadWifiOnly = true) } }
        network(*mobile)
        until("held") { o.downloadHold.value == DownloadHold.WIFI }
        add("a")
        Thread.sleep(300)
        assertEquals(0, fake.started.size)
        network(*wifi)
        until("starts on Wi-Fi") { fake.started.size == 1 }
        network(*mobile)
        until("stops when Wi-Fi goes") { fake.stopped.size == 1 }
        assertEquals(1, o.downloadingSongs.value.size)
    }

    @Test fun failedOnesAreKeptAndCanBeTriedAgain() {
        add("a", "b")
        until("running") { fake.started.size == 2 }
        fake.fail("a"); fake.finish("b")
        until("listed as failed") { o.failedDownloads.value.map { it.song.fileName } == listOf("a") }
        until("queue empty") { o.downloading.value.isEmpty() }
        o.retryDownloads(setOf(onlineId("a")))
        until("tried again") { fake.started.size == 3 }
        assertEquals("no longer failed", 0, o.failedDownloads.value.size)
        fake.finish("a")
        until("saved") { "a" in fake.saved && o.downloading.value.isEmpty() }
    }

    @Test fun cancelledWhileWaitingNeverStarts() {
        add("a", "b", "c", "d", "e", "f")
        until("four running") { fake.started.size == 4 }
        until("e waits") { o.downloadingSongs.value.size == 6 }
        o.cancelDownload(onlineSong("e"))
        fake.finish("a"); fake.finish("b")
        until("f runs") { "f" in fake.started }
        Thread.sleep(200)
        assertTrue("e" !in fake.started)
    }
}
