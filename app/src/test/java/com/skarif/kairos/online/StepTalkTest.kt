package com.skarif.kairos.online

import android.os.Looper
import androidx.room.Room
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.db.FavoriteEntity
import com.skarif.kairos.data.db.PlayerDatabase
import com.skarif.kairos.data.db.SongEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.net.Socket

/** Two libraries become the same over the line, big ones too, and both sides always hear how it ended. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StepTalkTest {
    @get:Rule val folder = TemporaryFolder()
    private val open = ArrayList<PlayerDatabase>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val far = "x".repeat(110)
    private fun song(n: Int, title: String = "Some usual song title"): SongEntity = onlineSong("s%010d".format(n), "$title $n", "An artist", 200_000, "", "https://lh3.googleusercontent.com/$far=w544-h544")

    private inner class Device(val db: PlayerDatabase = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), PlayerDatabase::class.java).allowMainThreadQueries().build().also { open += it }) {
        val liked = LikedOnline(RuntimeEnvironment.getApplication(), "liked ${System.nanoTime()}")
        val lib = LibraryInStep(folder.newFolder(), db, liked)
        val news = Channel<StepNews>(Channel.UNLIMITED)
        suspend fun like(songs: List<SongEntity>) { db.songs().upsertAll(songs); songs.forEachIndexed { i, s -> db.favorites().add(FavoriteEntity(s.id, i + 1L)) } }
        suspend fun likes() = db.favorites().observeIds().first().toSet()
        suspend fun end(): StepNews = withTimeout(60_000) { var n: StepNews; do n = news.receive() while (n is StepNews.Busy); n }
    }
    @After fun close() { scope.cancel(); open.forEach { it.close() } }

    /** Both ends on one sealed line. [lose]: nothing arrives. */
    private fun connect(a: Device, b: Device, lose: Boolean = false, patienceMs: Long = 40_000, takeB: (suspend (String) -> LibraryInStep.Taken?)? = null): Pair<StepTalk, StepTalk> {
        val key = TogetherInvite.create()
        fun line(to: () -> StepTalk): (StepWord) -> Unit {
            val words = Channel<String>(Channel.UNLIMITED)
            scope.launch { for (w in words) to().heard(StepWord.of(JSONObject(key.open(w)!!))!!) }
            return { w -> val sealed = key.seal(w.into(JSONObject()).toString()); assertTrue("a line of ${sealed.length}", sealed.length < 512 * 1024); if (!lose) words.trySend(sealed) }
        }
        lateinit var x: StepTalk; lateinit var y: StepTalk
        x = StepTalk(scope, a.lib::text, a.lib::take, line { y }, patienceMs) { a.news.trySend(it) }
        y = StepTalk(scope, b.lib::text, takeB ?: b.lib::take, line { x }, patienceMs) { b.news.trySend(it) }
        return x to y
    }

    @Test fun `big libraries become the same, asked on one side only`() = runBlocking {
        val a = Device(); val b = Device()
        a.like((0 until 700).map { song(it) }); b.like((500 until 1300).map { song(it, "তোমার জন্য একটা লম্বা গানের নাম") })
        a.liked.setArtists(listOf(OnlineItem.Artist("https://www.youtube.com/channel/UC0C-w0YjGpqDXGB8IHb662A", "Anna", null, null)))
        b.liked.setCollections(listOf(OnlineItem.Collection("https://music.youtube.com/playlist?list=OLAK5uy_kAbCdEfGhIjK", "Sea", "Anna", null, true, 9)))
        connect(a, b).first.offer()
        assertEquals(StepNews.Same(0, 601), a.end())
        assertEquals(StepNews.Same(0, 501), b.end())
        assertEquals(1300, a.likes().size)
        assertEquals(a.likes(), b.likes())
        assertTrue(LikedOnline.same(b.liked.collections.value.single().id, a.liked.collections.value.single().id))
        assertEquals("Anna", b.liked.artists.value.single().name)
    }

    @Test fun `the same already, a fault and silence all end`() = runBlocking {
        val a = Device(); val b = Device()
        a.like(listOf(song(1))); b.like(listOf(song(1)))
        connect(a, b).let { (x, y) -> x.offer(); y.offer(); assertTrue(a.end() is StepNews.Same); assertTrue(b.end() is StepNews.Same) }
        kotlinx.coroutines.delay(1000); for (d in listOf(a, b)) while (d.news.tryReceive().isSuccess) Unit // both had asked, so each may have said it twice
        a.like(listOf(song(2)))
        connect(a, b, takeB = { error("the disk is full") }).first.offer()
        assertEquals(StepNews.Failed(StepNews.Why.OTHER), a.end())
        while (b.end() != StepNews.Failed(StepNews.Why.LIBRARY)) Unit
        connect(a, b, lose = true, patienceMs = 100).first.offer(again = true)
        while (a.end() != StepNews.Failed(StepNews.Why.SILENT)) Unit
        assertEquals(setOf(song(1).id, song(2).id), a.likes())
    }

    /** The app's own [Remote] against a PC on a real socket, as on your Wi-Fi. */
    @Suppress("UNCHECKED_CAST")
    @Test fun `the phone and a PC finish over the real line`() = runBlocking {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<PlayerApp>()
        shadowOf(app).declareActionUnbindable(androidx.media3.session.MediaSessionService.SERVICE_INTERFACE)
        shadowOf(app).declareActionUnbindable(androidx.media3.session.MediaLibraryService.SERVICE_INTERFACE)
        shadowOf(app).declareComponentUnbindable(android.content.ComponentName(app, com.skarif.kairos.playback.PlaybackService::class.java))
        val remote = app.container.remote; val db = app.container.db
        val mine = (0 until 450).map { song(it) }
        db.songs().upsertAll(mine); mine.forEach { db.favorites().add(FavoriteEntity(it.id, 1)) }
        val pc = RemotePc(TogetherInvite.create(), "PC"); val theirs = Device()
        theirs.like((400 until 900).map { song(it) })
        (Remote::class.java.getDeclaredField("_pcs").apply { isAccessible = true }.get(remote) as MutableStateFlow<List<RemotePc>>).value = listOf(pc)
        remote.keepInStep(pc, true) // turned on before the PC is there
        remote.listen(true)
        var socket = Socket()
        val done = scope.launch(Dispatchers.IO) {
            for (i in 0..50) if (runCatching { socket = Socket(); socket.connect(InetSocketAddress("127.0.0.1", 47654), 500) }.isSuccess) break else Thread.sleep(100)
            val word = "pc-word"; var nonce = ""; var seq = 0
            val out = socket.getOutputStream(); val from = socket.getInputStream().bufferedReader()
            fun say(o: JSONObject) = synchronized(out) { out.write((pc.pair.seal(o.put("n", nonce).put("seq", ++seq).toString()) + "\n").toByteArray()) }
            out.write((JSONObject().put("v", 1).put("nonce", word).put("rooms", JSONArray().put(pc.pair.room)).toString() + "\n").toByteArray())
            val talk = StepTalk(scope, theirs.lib::text, theirs.lib::take, { say(it.into(JSONObject().put("is", "sync"))) }) { theirs.news.trySend(it) }
            while (true) {
                val o = JSONObject(pc.pair.open((from.readLine() ?: break).substringAfter(' '))!!)
                assertEquals(word, o.getString("n"))
                when (o.getString("do")) {
                    "hello" -> { nonce = o.getString("nonce"); say(JSONObject("""{"is":"state","song":null,"playing":false,"pos":0,"dur":0,"vol":1,"index":0}""").put("can", JSONArray(CAN))) }
                    "sync" -> talk.heard(StepWord.of(o)!!)
                }
            }
        }
        // The app's main thread is this one.
        val end = System.currentTimeMillis() + 60_000
        while ((remote.steps.value[pc.pair.room] ?: 0) <= 1 && System.currentTimeMillis() < end) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
        remote.listen(false); socket.close(); done.cancel()
        assertEquals("how it stands: ${remote.stepNow.value}", true, (remote.steps.value[pc.pair.room] ?: 0) > 1)
        assertEquals(StepNews.Same(0, 400), theirs.end())
        assertEquals(900, db.favorites().observeIds().first().size)
        assertEquals(theirs.likes(), db.favorites().observeIds().first().toSet())
    }
}
