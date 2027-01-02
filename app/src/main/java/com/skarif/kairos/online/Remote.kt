package com.skarif.kairos.online

import android.content.Context
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.playback.PlayerConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.Reader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/** A PC this phone is paired with: a room name and a key only the two know. */
class RemotePc(val pair: TogetherInvite, val name: String) {
    companion object {
        /** The link in the PC's QR code starts with this. */
        const val LINK = "kairos://pair/"

        fun parse(text: String): RemotePc? {
            val at = text.indexOf(LINK).takeIf { it >= 0 } ?: return null
            val pair = TogetherInvite.parse(text.substring(at).replaceFirst(LINK, "kairos-together:")) ?: return null
            val name = Regex("""#(\S+)""").find(text, at)?.groupValues?.get(1)?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
            return RemotePc(pair, name?.take(60) ?: "PC")
        }
    }
}

/** What the PC is playing. A song that is a file on the PC has no video id ([SongEntity.fileName] is empty). */
data class RemoteView(
    val pc: RemotePc, val song: SongEntity? = null, val playing: Boolean = false, val posMs: Long = 0, val durMs: Long = 0,
    val volume: Float = 1f, val index: Int = 0, val at: Long = 0,
    /** The songs around the current one; the first is number [from] in the PC's queue. */
    val queue: List<SongEntity> = emptyList(), val from: Int = 0,
    val shuffle: Boolean = false, val repeat: String = "off", val liked: Boolean = false,
    /** What this PC's Kairos understands beyond the first version, see [CAN]. */
    val can: Set<String> = emptySet(),
    /** The line dropped a moment ago: what is shown is the last that was heard, while the two find each other again. */
    val away: Boolean = false,
) {
    /** Its queue can be changed from here. */
    val edits: Boolean get() = "queue" in can && !away
    val next: List<SongEntity> get() = queue.drop((index - from + 1).coerceAtLeast(0))
    fun positionAt(now: Long) = (if (playing) posMs + (now - at) else posMs).coerceIn(0, maxOf(durMs, posMs))
}

/**
 * What this version understands beyond the first one: editing the queue, being steered by the PC, playlists as a whole, and keeping the
 * libraries the same. The two apps are updated apart. Up to 0.9.4.35 and 0.16 each hung up on a word it didn't know, so neither says a
 * new one until the other has listed it in "can"; and what it doesn't know, it now passes over. Extra fields were always passed over.
 */
val CAN = listOf("queue", "steer", "list", "step") // "sync" was a test version that could wait forever for an answer

/** What a paired PC may say, checked: null for another line's word, an old number or a wrong shape. */
sealed interface RemoteWord {
    data class State(val song: SongEntity?, val playing: Boolean, val posMs: Long, val durMs: Long, val volume: Float, val index: Int, val shuffle: Boolean = false, val repeat: String = "off", val liked: Boolean = false, val can: Set<String> = emptySet()) : RemoteWord
    data class Queue(val songs: List<SongEntity>, val from: Int) : RemoteWord
    /** The PC's music, to go on here. */
    data class Take(val songs: List<SongEntity>, val index: Int, val posMs: Long, val playing: Boolean) : RemoteWord
    /** The PC asks for this phone's music. */
    data object Give : RemoteWord
    data object Pong : RemoteWord
    /** The PC steers this phone: the same orders as the phone gives a PC. */
    class Steer(val what: String, val o: JSONObject) : RemoteWord
    data class ListPiece(val piece: Piece) : RemoteWord
    /** Of the talk that makes the two libraries the same; null: the PC stopped doing that. */
    data class Step(val word: StepWord?) : RemoteWord
    /** From a newer version. */
    data object Unknown : RemoteWord

    companion object {
        fun parse(json: String, word: String, after: Long): Pair<Long, RemoteWord>? = runCatching {
            val o = JSONObject(json)
            val seq = o.getLong("seq")
            if (o.getString("n") != word || seq <= after) return null
            seq to when (o.getString("is")) {
                "state" -> State(
                    o.optJSONObject("song")?.let(::songOf), o.getBoolean("playing"), o.getLong("pos"), o.optLong("dur"),
                    o.getDouble("vol").toFloat().coerceIn(0f, 1f), o.getInt("index"),
                    o.optBoolean("shuf"), o.optString("rep").takeIf { it in REPEATS } ?: "off", o.optBoolean("liked"),
                    o.optJSONArray("can")?.let { a -> (0 until minOf(a.length(), 32)).mapTo(HashSet()) { a.optString(it) } } ?: emptySet(),
                )
                "queue" -> Queue(songsOf(o.getJSONArray("songs")), o.getInt("from"))
                "take" -> {
                    val songs = songsOf(o.getJSONArray("songs"))
                    if (songs.isEmpty() || songs.any { !VIDEO_ID.matches(it.fileName) }) return null
                    Take(songs, o.getInt("index").coerceIn(songs.indices), o.getLong("pos").coerceAtLeast(0), o.optBoolean("on", true))
                }
                "give" -> Give
                "pong" -> Pong
                "do" -> Steer(o.getString("do"), o)
                "list" -> ListPiece(Piece.of(o) ?: return null)
                "sync" -> if (o.optBoolean("off")) Step(null) else StepWord.of(o)?.let(::Step) ?: Unknown
                "" -> return null
                else -> Unknown
            }
        }.getOrNull()

        private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
        private fun songsOf(a: JSONArray) = (0 until minOf(a.length(), MOST_SONGS)).map { songOf(a.getJSONObject(it)) }
    }
}

private const val MOST_SONGS = 500
private val REPEATS = listOf("off", "all", "one") // the player's own numbers for them are 0, 2 and 1
fun repeatName(mode: Int): String = when (mode) { 1 -> "one"; 2 -> "all"; else -> "off" }

/** The part of [list] that can play on a PC, around [index], and where [index]'s song is in it; null when that one is a file or a station. */
fun songsForPc(list: List<SongEntity>, index: Int): Pair<List<SongEntity>, Int>? {
    fun ok(s: SongEntity) = s.isOnline && !s.isStream
    if (list.getOrNull(index)?.let(::ok) != true) return null
    val from = (index - 50).coerceAtLeast(0)
    val part = list.subList(from, minOf(from + MOST_SONGS, list.size))
    return part.filter(::ok) to part.take(index - from).count(::ok)
}

/**
 * This phone as a remote for Kairos on a PC, over your own Wi-Fi, and the way music moves between the two. The PC calls the phone
 * (its firewall would stop it the other way round): it asks the Wi-Fi "kairos?", this answers, and the PC connects. Every line is
 * sealed with the key from the PC's QR code and carries the other side's word and a rising number, so nothing recorded can be
 * played back. The PC has the same in src/lib/remote.ts and src/player/remote.ts: change them together.
 */
class Remote(private val app: Context, private val player: PlayerConnection, private val scope: CoroutineScope) {
    private val prefs = app.getSharedPreferences("devices", Context.MODE_PRIVATE)
    private val _pcs = MutableStateFlow(load())
    val pcs: StateFlow<List<RemotePc>> = _pcs.asStateFlow()

    // shortcut: one PC at a time; show a view per PC when someone uses two at once.
    private val _view = MutableStateFlow<RemoteView?>(null)
    /** The connected PC and what it plays, or null. */
    val view: StateFlow<RemoteView?> = _view.asStateFlow()

    private val _onPc = MutableStateFlow(false)
    /** Whether the songs you pick in the app play on the PC. */
    val onPc: StateFlow<Boolean> = _onPc.asStateFlow()

    private val _pairing = MutableStateFlow<RemotePc?>(null)
    /** The PC whose code was just scanned, until it calls. */
    val pairing: StateFlow<RemotePc?> = _pairing.asStateFlow()

    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val notices: SharedFlow<String> = _notices.asSharedFlow()

    /** Set by the ViewModel: a song by id, and keeping songs that came from the PC. */
    @Volatile var lookup: (Long) -> SongEntity? = { null }
    @Volatile var keep: suspend (List<SongEntity>) -> Unit = {}

    /** The ViewModel's too: the heart of a song here. */
    @Volatile var isLiked: (Long) -> Boolean = { false }
    @Volatile var like: (SongEntity, Boolean) -> Unit = { _, _ -> }
    /** Before the PC plays, pauses or seeks here; false: not now. And its Next and Previous. */
    @Volatile var mayAct: () -> Boolean = { true }
    @Volatile var skip: (Boolean) -> Unit = { if (it) player.next() else player.previous() }

    private class Link(val pc: RemotePc, val socket: Socket) {
        val out = Channel<JSONObject>(Channel.UNLIMITED)
        val list = Joiner()
        var talk: StepTalk? = null
        val turn = Mutex()
        var can: Set<String> = emptySet()
    }
    @Volatile private var link: Link? = null
    private var ears: Job? = null
    private var wanted = false

    private val _offer = MutableStateFlow<RemotePc?>(null)
    /** A pairing link opened from outside the app (the phone's camera): it pairs only once you say so. */
    val offer: StateFlow<RemotePc?> = _offer.asStateFlow()
    /** False when the link isn't one. */
    fun offer(link: String): Boolean { _offer.value = RemotePc.parse(link) ?: return false; return true }
    fun dropOffer() { _offer.value = null }

    init {
        // The PC shows what plays on this phone.
        scope.launch(Dispatchers.Main) { player.state.map { it.copy(queue = emptyList(), output = null, streamTitle = null) }.distinctUntilChanged().collectLatest { delay(60); sendMine() } }
        scope.launch(Dispatchers.Main) { player.seeks.collect { sendMine() } }
        scope.launch(Dispatchers.Main) { player.state.map { it.queue }.distinctUntilChanged { a, b -> a === b }.collectLatest { delay(300); sendQueue() } }
    }

    private val audio = app.getSystemService(AudioManager::class.java)
    private fun loudest() = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    private fun sendMine() {
        if (link == null) return
        val now = player.state.value
        val song = now.songId?.let { lookup(it) }
        send(
            order("mine").put("title", song?.title ?: "").put("art", song?.artUrl ?: "").put("on", now.playWhenReady)
                .put("artist", song?.artist ?: "").put("id", song?.let(::sharedId) ?: "").put("pos", player.livePositionMs()).put("dur", now.durationMs)
                .put("vol", audio.getStreamVolume(AudioManager.STREAM_MUSIC).toDouble() / loudest()).put("index", now.queuePosition)
                .put("shuf", now.shuffle).put("rep", repeatName(now.repeatMode)).put("liked", song != null && isLiked(song.id)),
        )
    }
    /** Files of this phone have no id elsewhere. */
    private fun sharedId(s: SongEntity) = if (s.isOnline && !s.isStream) s.fileName else ""
    private fun sendQueue() {
        if (link?.can?.contains("steer") != true) return
        val now = player.state.value
        val from = (now.queuePosition - 50).coerceAtLeast(0)
        val rows = now.queue.drop(from).take(MOST_SONGS).map { e -> lookup(e.songId)?.let { songJson(it).put("id", sharedId(it)) } ?: JSONObject().put("id", "").put("t", e.title).put("a", e.artist) }
        send(order("queue").put("from", from).put("songs", JSONArray(rows)))
    }

    /** The PC steers what plays here. It named the song it meant: if the queue moved on meanwhile, nothing happens. */
    private fun obey(w: RemoteWord.Steer) {
        val now = player.state.value
        fun entry(i: Int) = now.queue.getOrNull(i)
        fun isStill(i: Int) = entry(i)?.let { e -> lookup(e.songId)?.let(::sharedId) ?: "" } == w.o.optString("id")
        when (w.what) {
            "play" -> if (w.o.optBoolean("on") != player.livePlayWhenReady() && mayAct()) player.toggle()
            "next" -> skip(true)
            "prev" -> skip(false)
            "seek" -> if (mayAct()) player.seekTo(w.o.optLong("pos"))
            "at" -> entry(w.o.optInt("index", -1))?.let { player.playQueueItem(it.index) }
            "volume" -> { audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(w.o.optDouble("to", 0.0).coerceIn(0.0, 1.0) * loudest()).toInt(), 0); sendMine() }
            "move" -> { val from = w.o.optInt("from", -1); val to = entry(w.o.optInt("to", -1)); if (to != null && isStill(from)) player.moveQueueItem(entry(from)!!.index, to.index) else sendQueue() }
            "drop" -> { val i = w.o.optInt("index", -1); if (isStill(i) && i != now.queuePosition) player.removeQueueItem(entry(i)!!.index) else sendQueue() }
            "clear" -> player.clearUpcoming()
            "shuffle" -> if (w.o.optBoolean("on") != now.shuffle) player.toggleShuffle()
            "repeat" -> w.o.optString("to").let { to -> if (to in REPEATS) player.setRepeat(REPEATS.indexOf(to).let { n -> if (n == 0) 0 else 3 - n }) }
            "like" -> now.songId?.let { lookup(it) }?.takeIf { sharedId(it) == w.o.optString("id") }?.let { like(it, w.o.optBoolean("on")) }
        }
    }
    /** The heart of the song that plays here was tapped. */
    fun heartChanged() = sendMine()

    /** The PC or this phone was picked: songs you tap play there from now on, and music that is playing goes along. */
    fun use(pc: Boolean) {
        val v = _view.value ?: return
        if (!pc) { if (v.playing) moveHere(); _onPc.value = false; return }
        if (player.livePlayWhenReady() && !moveToPc()) _notices.tryEmit("That's a file on this phone, so it can't move to ${v.pc.name}")
        _onPc.value = true
    }

    /** While the app is on screen a paired PC can find this phone. A PC that is already connected stays so. */
    fun listen(on: Boolean) { wanted = on; relisten() }

    private fun relisten() {
        ears?.cancel(); ears = null
        if (!wanted || (_pcs.value.isEmpty() && _pairing.value == null)) return
        ears = scope.launch(Dispatchers.IO) {
            val udp = DatagramSocket(null).apply { reuseAddress = true }
            val tcp = ServerSocket().apply { reuseAddress = true }
            // Some phones drop calls to the whole Wi-Fi unless an app says it wants them.
            val lock = runCatching { app.getSystemService(WifiManager::class.java).createMulticastLock("kairos-remote").apply { acquire() } }.getOrNull()
            val shut = launch { try { awaitCancellation() } finally { udp.close(); tcp.close() } } // ends a waiting accept()
            try {
                while (isActive && !(runCatching { if (!udp.isBound) udp.bind(InetSocketAddress(PORT)); if (!tcp.isBound) tcp.bind(InetSocketAddress(PORT), 4) }.isSuccess)) delay(1000)
                launch { answer(udp) }
                val guests = AtomicInteger()
                while (isActive) {
                    val s = runCatching { tcp.accept() }.getOrNull() ?: break
                    if (guests.incrementAndGet() > 4) { s.close(); guests.decrementAndGet(); continue }
                    // Not a child of this job: the call goes on when the phone stops looking for one.
                    scope.launch(Dispatchers.IO) { try { s.use { talk(it) } } catch (_: Exception) { } finally { guests.decrementAndGet() } }
                }
            } finally {
                shut.cancel(); udp.close(); tcp.close()
                runCatching { lock?.release() }
            }
        }
    }

    private fun answer(udp: DatagramSocket) {
        val b = ByteArray(16)
        while (!udp.isClosed) runCatching {
            val p = DatagramPacket(b, b.size)
            udp.receive(p)
            if (String(b, 0, p.length) == "kairos?") udp.send(DatagramPacket("kairos!".toByteArray(), 7, p.socketAddress))
        }
    }

    private suspend fun talk(s: Socket) {
        s.soTimeout = 15_000 // the PC says something every 5 s
        s.tcpNoDelay = true
        val from = s.getInputStream().bufferedReader()
        val first = JSONObject(readLine(from) ?: return)
        val rooms = first.getJSONArray("rooms").let { a -> (0 until a.length()).map(a::getString) }
        val pc = (_pcs.value + listOfNotNull(_pairing.value)).firstOrNull { it.pair.room in rooms } ?: return
        if (link.let { it != null && it.pc.pair.room != pc.pair.room }) return
        val theirs = first.getString("nonce")
        val mine = UUID.randomUUID().toString()
        val me = Link(pc, s)
        val writer = scope.launch(Dispatchers.IO) {
            var seq = 0L
            runCatching { for (o in me.out) s.getOutputStream().write("${pc.pair.room} ${pc.pair.seal(o.put("n", theirs).put("seq", ++seq).toString())}\n".toByteArray()) }
            runCatching { s.close() }
        }
        val pings = scope.launch(Dispatchers.Main) {
            var vol = -1; var n = 0
            while (isActive) {
                delay(2_000)
                val v = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                // Where it is now, too: a song that waited for the network is behind what the PC thinks.
                if (link === me && (v != vol || n % 5 == 4 && player.livePlayWhenReady())) { vol = v; sendMine() }
                if (++n % 5 == 0) me.out.trySend(order("ping"))
            }
        }
        try {
            me.out.trySend(order("hello").put("nonce", mine).put("name", phoneName()).put("can", JSONArray(CAN)))
            var seen = 0L
            while (true) {
                val (seq, said) = RemoteWord.parse(pc.pair.open(readLine(from) ?: break) ?: break, mine, seen) ?: break
                seen = seq
                withContext(Dispatchers.Main) {
                    if (link !== me) begin(me)
                    hear(me, said)
                }
            }
        } finally {
            writer.cancel(); pings.cancel(); me.out.close()
            scope.launch(Dispatchers.Main) {
                me.talk?.close()
                if (link !== me) return@launch
                link = null
                if (_stepNow.value[pc.pair.room] is StepNews.Busy) _stepNow.value -= pc.pair.room // it starts again when the PC is back
                _view.value = _view.value?.copy(playing = false, posMs = _view.value!!.positionAt(SystemClock.elapsedRealtime()), away = true)
                // Mostly it is back in a few seconds, as when this phone slept. Only time with the app open counts.
                missing?.cancel()
                missing = scope.launch(Dispatchers.Main) {
                    var left = MISSING_S
                    while (left > 0) { delay(1_000); if (wanted) left-- }
                    _view.value = null
                    if (_onPc.value) _notices.tryEmit("Lost ${pc.name}. Songs you pick play on this phone until it's back")
                }
            }
        }
    }

    /** The PC has shown that it has the key: this is the line now. */
    private fun begin(l: Link) {
        val old = link
        link = l
        runCatching { old?.socket?.close() }
        missing?.cancel()
        _view.value = _view.value?.takeIf { it.pc.pair.room == l.pc.pair.room }?.copy(away = false) ?: RemoteView(l.pc)
        sendMine()
        if (_pairing.value?.pair?.room == l.pc.pair.room) {
            _pairing.value = null
            save(_pcs.value + l.pc)
            _onPc.value = true
            _notices.tryEmit("Paired with ${l.pc.name}")
        }
    }

    private var missing: Job? = null

    private suspend fun hear(l: Link, w: RemoteWord) {
        val v = _view.value ?: return
        val pc = l.pc
        when (w) {
            is RemoteWord.State -> _view.value = v.copy(song = w.song, playing = w.playing, posMs = w.posMs, durMs = w.durMs, volume = w.volume, index = w.index, at = SystemClock.elapsedRealtime(), shuffle = w.shuffle, repeat = w.repeat, liked = w.liked, can = w.can).also {
                if (l.can.isEmpty() && w.can.isNotEmpty()) { l.can = w.can; sendQueue(); if (inStep(pc)) offerLibrary(l, again = true) }
            }
            is RemoteWord.Queue -> _view.value = v.copy(queue = w.songs, from = w.from)
            is RemoteWord.Take -> {
                keep(w.songs)
                _onPc.value = false
                player.play(w.songs, w.index, positionMs = w.posMs)
                if (!w.playing) player.pause()
                _notices.tryEmit("The music came over from ${pc.name}")
            }
            RemoteWord.Give -> if (!moveToPc()) _notices.tryEmit("Nothing here can move to ${pc.name}: files on this phone stay on it")
            RemoteWord.Pong, RemoteWord.Unknown -> Unit
            is RemoteWord.Steer -> obey(w)
            is RemoteWord.ListPiece -> l.list.add(w.piece)?.let { gotList(pc, it) }
            is RemoteWord.Step -> if (w.word == null) setStep(pc, 0) else {
                val t = talkOn(l)
                // Not waited for: it takes a while with a big library, and the line goes on meanwhile. One at a time, in order.
                scope.launch(Dispatchers.Main) { l.turn.withLock { t.heard(w.word) } }
            }
        }
    }

    // ---- playlists: one sent over, or all of them kept the same ----

    /** Set by the app's container. */
    var library: LibraryInStep? = null
        set(value) { field = value; value?.let { lib -> scope.launch(Dispatchers.Main) { lib.changes.collect { link?.takeIf { l -> "step" in l.can && inStep(l.pc) }?.let { offerLibrary(it) } } } } }
    private val _steps = MutableStateFlow(_pcs.value.associate { it.pair.room to prefs.getLong("step ${it.pair.room}", 0) })
    /** When the playlists and likes of each PC (by room) and this phone were last the same; 1: turned on, not met yet; 0 or none: off. */
    val steps: StateFlow<Map<String, Long>> = _steps.asStateFlow()
    private fun inStep(pc: RemotePc) = (_steps.value[pc.pair.room] ?: 0) > 0
    private fun setStep(pc: RemotePc, at: Long) {
        _steps.value += pc.pair.room to at
        prefs.edit().putLong("step ${pc.pair.room}", at).apply()
    }
    private val _stepNow = MutableStateFlow<Map<String, StepNews>>(emptyMap())
    /** How that goes now, by room, while it goes on or when it failed. */
    val stepNow: StateFlow<Map<String, StepNews>> = _stepNow.asStateFlow()

    /** Turns it on or off. On again: compares them once more. */
    fun keepInStep(pc: RemotePc, on: Boolean) {
        if (!on || !inStep(pc)) setStep(pc, if (on) 1 else 0)
        _stepNow.value -= pc.pair.room
        val l = link?.takeIf { it.pc.pair.room == pc.pair.room && "step" in it.can } ?: return
        if (on) offerLibrary(l, again = true) else send(order("sync").put("off", true))
    }
    private fun talkOn(l: Link): StepTalk = l.talk ?: StepTalk(
        scope, { library!!.text() }, { library!!.take(it) }, { w -> check(l.out.trySend(w.into(order("sync"))).isSuccess) { "the line is gone" } },
    ) { n -> if (link === l) stepNews(l.pc, n) }.also { l.talk = it }
    /** Sends this phone's library, unless the PC has the same one already. */
    private fun offerLibrary(l: Link, again: Boolean = false) { if (library != null) { val t = talkOn(l); scope.launch(Dispatchers.Main) { l.turn.withLock { if (link === l) t.offer(again) } } } }
    private fun stepNews(pc: RemotePc, n: StepNews) {
        if (n !is StepNews.Same) { _stepNow.value += pc.pair.room to n; return }
        _stepNow.value -= pc.pair.room
        val first = (_steps.value[pc.pair.room] ?: 0) <= 1
        setStep(pc, System.currentTimeMillis())
        val came = listOfNotNull(countOf(n.lists, "playlist").takeIf { n.lists > 0 }, countOf(n.likes, "favourite").takeIf { n.likes > 0 }).joinToString(" and ")
        if (first) _notices.tryEmit(if (came.isEmpty()) "Playlists and favourites are the same as on ${pc.name} now" else "$came came from ${pc.name}")
    }
    private fun sendLong(what: String, text: String) { val id = UUID.randomUUID().toString(); inParts(text, id).forEach { send(it.into(order(what))) } }

    /** Gives the PC a playlist, as a new one there. */
    fun sendList(name: String, songs: List<SongEntity>) {
        val pc = link?.pc ?: return
        val ok = songs.filter { it.isOnline && !it.isStream }
        if (ok.isEmpty()) { _notices.tryEmit("Files on this phone can't go to ${pc.name}"); return }
        sendLong("list", JSONObject().put("name", name).put("songs", jsonOf(ok)).toString())
        _notices.tryEmit("Sent $name to ${pc.name}" + if (ok.size < songs.size) ", without ${countOf(songs.size - ok.size, "file")} of this phone" else "")
    }
    private suspend fun gotList(pc: RemotePc, text: String) {
        val o = runCatching { JSONObject(text) }.getOrNull() ?: return
        val name = o.optString("name").take(200).ifBlank { return }
        val a = o.optJSONArray("songs") ?: return
        val songs = (0 until a.length()).mapNotNull { i -> runCatching { songOf(a.getJSONObject(i)) }.getOrNull()?.takeIf { it.fileName.matches(Regex("[A-Za-z0-9_-]{11}")) } }.distinctBy { it.id }
        if (songs.isEmpty()) return
        library?.add(name, songs)
        _notices.tryEmit("$name came from ${pc.name}: ${countOf(songs.size, "song")}")
    }
    private fun countOf(n: Int, what: String) = "$n $what${if (n == 1) "" else "s"}"

    private fun order(what: String) = JSONObject().put("do", what)
    private fun send(o: JSONObject): Boolean = link?.out?.trySend(o)?.isSuccess == true

    fun setPlaying(on: Boolean) { if (send(order("play").put("on", on))) _view.value = _view.value?.let { it.copy(playing = on, posMs = it.positionAt(SystemClock.elapsedRealtime()), at = SystemClock.elapsedRealtime()) } }
    fun next() { send(order("next")) }
    fun previous() { send(order("prev")) }
    fun seekTo(ms: Long) { if (send(order("seek").put("pos", ms))) _view.value = _view.value?.copy(posMs = ms, at = SystemClock.elapsedRealtime()) }
    fun setVolume(to: Float) { if (send(order("volume").put("to", to.toDouble()))) _view.value = _view.value?.copy(volume = to) }
    fun playQueueItem(index: Int) { send(order("at").put("index", index)) }

    // The queue on the PC, changed from here. It shows at once; the PC's own list follows and is the one that counts.
    private fun idAt(v: RemoteView, i: Int) = v.queue.getOrNull(i - v.from)?.fileName
    fun moveInQueue(from: Int, to: Int) {
        val v = _view.value ?: return
        val id = idAt(v, from) ?: return
        if (from == to || idAt(v, to) == null || !send(order("move").put("from", from).put("to", to).put("id", id))) return
        val index = when { v.index == from -> to; from < v.index && to >= v.index -> v.index - 1; from > v.index && to <= v.index -> v.index + 1; else -> v.index }
        _view.value = v.copy(queue = v.queue.toMutableList().apply { add(to - v.from, removeAt(from - v.from)) }, index = index)
    }
    fun removeFromQueue(i: Int) {
        val v = _view.value ?: return
        val id = idAt(v, i) ?: return
        if (i == v.index || !send(order("drop").put("index", i).put("id", id))) return
        _view.value = v.copy(queue = v.queue.filterIndexed { k, _ -> k != i - v.from }, index = if (i < v.index) v.index - 1 else v.index)
    }
    fun clearNext() { val v = _view.value ?: return; if (send(order("clear"))) _view.value = v.copy(queue = v.queue.take((v.index - v.from + 1).coerceAtLeast(0))) }
    /** Songs picked in the app go to the PC from now on. What plays here isn't moved. */
    fun pickHere() { if (_view.value != null) _onPc.value = true }
    /** The PC's queue as a playlist on this phone. */
    fun saveQueue() {
        val v = _view.value ?: return
        val songs = v.queue.filter { it.fileName.isNotEmpty() }.distinctBy { it.id }
        if (songs.isEmpty()) { _notices.tryEmit("Files on ${v.pc.name} can't be in a playlist here"); return }
        scope.launch { library?.add("Queue from ${v.pc.name}", songs); _notices.tryEmit("Saved as Queue from ${v.pc.name}") }
    }
    fun setShuffle(on: Boolean) { if (send(order("shuffle").put("on", on))) _view.value = _view.value?.copy(shuffle = on) }
    fun setRepeat(to: String) { if (send(order("repeat").put("to", to))) _view.value = _view.value?.copy(repeat = to) }
    fun setLiked(on: Boolean) {
        val v = _view.value ?: return
        val id = v.song?.fileName?.takeIf { it.isNotEmpty() } ?: return
        if (send(order("like").put("id", id).put("on", on))) _view.value = v.copy(liked = on)
    }

    /** What the app's lists ask before they play here. True: the PC has it, or said why not. */
    fun play(list: List<SongEntity>, index: Int): Boolean {
        if (coming()) return true
        val pc = target() ?: return false
        val (songs, at) = songsForPc(list, index) ?: return true.also { _notices.tryEmit("That's a file on this phone, so it can't play on ${pc.name}") }
        if (send(order("songs").put("songs", jsonOf(songs)).put("index", at))) _notices.tryEmit("Playing on ${pc.name}")
        return true
    }

    fun playNext(list: List<SongEntity>): Boolean {
        if (coming()) return true
        val pc = target() ?: return false
        val songs = list.filter { it.isOnline && !it.isStream }.take(MOST_SONGS)
        if (songs.isNotEmpty() && send(order("add").put("songs", jsonOf(songs)))) _notices.tryEmit("Next on ${pc.name}")
        else _notices.tryEmit("Files on this phone can't play on ${pc.name}")
        return true
    }

    /** Songs go to a PC whose line dropped a moment ago: says so, rather than startling you with sound from the phone. */
    private fun coming(): Boolean {
        val v = _view.value?.takeIf { it.away && _onPc.value } ?: return false
        _notices.tryEmit("Reconnecting to ${v.pc.name}. Try again in a moment")
        return true
    }
    private fun target() = link?.pc?.takeIf { _onPc.value }

    /** Sends what plays here to the PC, at the same second. */
    private fun moveToPc(): Boolean {
        val now = player.state.value
        val (songs, at) = songsForPc(now.queue.mapNotNull { lookup(it.songId) }.let { l -> l.ifEmpty { return false } }, now.queue.take(now.queuePosition).count { lookup(it.songId) != null }) ?: return false
        if (!send(order("songs").put("songs", jsonOf(songs)).put("index", at).put("pos", player.livePositionMs()).put("on", player.livePlayWhenReady()))) return false
        player.pause()
        _onPc.value = true
        return true
    }

    /** Brings the PC's music here, at the same second. */
    private fun moveHere() {
        val v = _view.value ?: return
        val (songs, at) = songsForPc(v.queue, v.index - v.from) ?: return Unit.also { _notices.tryEmit("That's a file on ${v.pc.name}, so it can't play on this phone") }
        val pos = v.positionAt(SystemClock.elapsedRealtime())
        val playing = v.playing
        setPlaying(false)
        val l = link ?: return
        scope.launch(Dispatchers.Main) { hear(l, RemoteWord.Take(songs, at, pos, playing)) }
    }

    /** Waits for the PC whose code this is. False when it isn't a code. */
    fun pair(code: String): Boolean { pair(RemotePc.parse(code) ?: return false); return true }
    fun pair(pc: RemotePc) {
        _pairing.value = pc
        runCatching { link?.socket?.close() } // a new PC takes the line
        relisten()
    }
    fun stopPairing() { _pairing.value = null; relisten() }
    fun forget(pc: RemotePc) {
        save(_pcs.value.filter { it.pair.room != pc.pair.room })
        link?.takeIf { it.pc.pair.room == pc.pair.room }?.let { runCatching { it.socket.close() } }
        relisten()
    }

    private fun load(): List<RemotePc> = prefs.getStringSet("pcs", null).orEmpty().mapNotNull(RemotePc::parse)
    private fun save(l: List<RemotePc>) {
        val kept = l.distinctBy { it.pair.room }
        _pcs.value = kept
        prefs.edit().putStringSet("pcs", kept.map { "${RemotePc.LINK}${it.pair.text().substringAfter("kairos-together:")}#${java.net.URLEncoder.encode(it.name, "UTF-8")}" }.toSet()).apply()
    }

    private fun phoneName(): String = Settings.Global.getString(app.contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() } ?: Build.MODEL
    private fun jsonOf(songs: List<SongEntity>) = JSONArray(songs.map(::songJson))

    private companion object {
        const val PORT = 47654
        const val LONGEST = 1_000_000
        const val MISSING_S = 20

        /** A line, or null at the end of the call, or when it is too long to be one of ours. */
        fun readLine(from: Reader): String? {
            val b = StringBuilder()
            while (b.length < LONGEST) when (val ch = from.read()) { -1 -> return null; '\n'.code -> return b.toString(); else -> b.append(ch.toChar()) }
            return null
        }
    }
}
