package com.skarif.kairos.online

import android.content.Context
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
) {
    fun positionAt(now: Long) = (if (playing) posMs + (now - at) else posMs).coerceIn(0, maxOf(durMs, posMs))
}

/** What a paired PC may say, checked: null for another line's word, an old number or a wrong shape. */
sealed interface RemoteWord {
    data class State(val song: SongEntity?, val playing: Boolean, val posMs: Long, val durMs: Long, val volume: Float, val index: Int) : RemoteWord
    data class Queue(val songs: List<SongEntity>, val from: Int) : RemoteWord
    /** The PC's music, to go on here. */
    data class Take(val songs: List<SongEntity>, val index: Int, val posMs: Long, val playing: Boolean) : RemoteWord
    /** The PC asks for this phone's music. */
    data object Give : RemoteWord
    data object Pong : RemoteWord

    companion object {
        fun parse(json: String, word: String, after: Long): Pair<Long, RemoteWord>? = runCatching {
            val o = JSONObject(json)
            val seq = o.getLong("seq")
            if (o.getString("n") != word || seq <= after) return null
            seq to when (o.getString("is")) {
                "state" -> State(
                    o.optJSONObject("song")?.let(::songOf), o.getBoolean("playing"), o.getLong("pos"), o.optLong("dur"),
                    o.getDouble("vol").toFloat().coerceIn(0f, 1f), o.getInt("index"),
                )
                "queue" -> Queue(songsOf(o.getJSONArray("songs")), o.getInt("from"))
                "take" -> {
                    val songs = songsOf(o.getJSONArray("songs"))
                    if (songs.isEmpty() || songs.any { !VIDEO_ID.matches(it.fileName) }) return null
                    Take(songs, o.getInt("index").coerceIn(songs.indices), o.getLong("pos").coerceAtLeast(0), o.optBoolean("on", true))
                }
                "give" -> Give
                "pong" -> Pong
                else -> return null
            }
        }.getOrNull()

        private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
        private fun songsOf(a: JSONArray) = (0 until minOf(a.length(), MOST_SONGS)).map { songOf(a.getJSONObject(it)) }
    }
}

private const val MOST_SONGS = 500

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

    private class Link(val pc: RemotePc, val socket: Socket) { val out = Channel<JSONObject>(Channel.UNLIMITED) }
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
        scope.launch(Dispatchers.Main) { player.state.map { it.songId to it.playWhenReady }.distinctUntilChanged().collect { sendMine() } }
    }
    private fun sendMine() {
        val now = player.state.value
        val song = now.songId?.let { lookup(it) }
        send(order("mine").put("title", song?.title ?: "").put("art", song?.artUrl ?: "").put("on", now.playWhenReady))
    }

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
        val pings = scope.launch { while (isActive) { delay(10_000); me.out.trySend(order("ping")) } }
        try {
            me.out.trySend(order("hello").put("nonce", mine).put("name", phoneName()))
            var seen = 0L
            while (true) {
                val (seq, said) = RemoteWord.parse(pc.pair.open(readLine(from) ?: break) ?: break, mine, seen) ?: break
                seen = seq
                withContext(Dispatchers.Main) {
                    if (link !== me) begin(me)
                    hear(pc, said)
                }
            }
        } finally {
            writer.cancel(); pings.cancel(); me.out.close()
            scope.launch(Dispatchers.Main) {
                if (link !== me) return@launch
                link = null; _view.value = null
                if (_onPc.value) _notices.tryEmit("Lost ${pc.name}. Songs you pick play on this phone until it's back")
            }
        }
    }

    /** The PC has shown that it has the key: this is the line now. */
    private fun begin(l: Link) {
        val old = link
        link = l
        runCatching { old?.socket?.close() }
        _view.value = RemoteView(l.pc)
        sendMine()
        if (_pairing.value?.pair?.room == l.pc.pair.room) {
            _pairing.value = null
            save(_pcs.value + l.pc)
            _onPc.value = true
            _notices.tryEmit("Paired with ${l.pc.name}")
        }
    }

    private suspend fun hear(pc: RemotePc, w: RemoteWord) {
        val v = _view.value ?: return
        when (w) {
            is RemoteWord.State -> _view.value = v.copy(song = w.song, playing = w.playing, posMs = w.posMs, durMs = w.durMs, volume = w.volume, index = w.index, at = SystemClock.elapsedRealtime())
            is RemoteWord.Queue -> _view.value = v.copy(queue = w.songs, from = w.from)
            is RemoteWord.Take -> {
                keep(w.songs)
                _onPc.value = false
                player.play(w.songs, w.index, positionMs = w.posMs)
                if (!w.playing) player.pause()
                _notices.tryEmit("The music came over from ${pc.name}")
            }
            RemoteWord.Give -> if (!moveToPc()) _notices.tryEmit("Nothing here can move to ${pc.name}: files on this phone stay on it")
            RemoteWord.Pong -> Unit
        }
    }

    private fun order(what: String) = JSONObject().put("do", what)
    private fun send(o: JSONObject): Boolean = link?.out?.trySend(o)?.isSuccess == true

    fun setPlaying(on: Boolean) { if (send(order("play").put("on", on))) _view.value = _view.value?.let { it.copy(playing = on, posMs = it.positionAt(SystemClock.elapsedRealtime()), at = SystemClock.elapsedRealtime()) } }
    fun next() { send(order("next")) }
    fun previous() { send(order("prev")) }
    fun seekTo(ms: Long) { if (send(order("seek").put("pos", ms))) _view.value = _view.value?.copy(posMs = ms, at = SystemClock.elapsedRealtime()) }
    fun setVolume(to: Float) { if (send(order("volume").put("to", to.toDouble()))) _view.value = _view.value?.copy(volume = to) }
    fun playQueueItem(index: Int) { send(order("at").put("index", index)) }

    /** What the app's lists ask before they play here. True: the PC has it, or said why not. */
    fun play(list: List<SongEntity>, index: Int): Boolean {
        val pc = target() ?: return false
        val (songs, at) = songsForPc(list, index) ?: return true.also { _notices.tryEmit("That's a file on this phone, so it can't play on ${pc.name}") }
        if (send(order("songs").put("songs", jsonOf(songs)).put("index", at))) _notices.tryEmit("Playing on ${pc.name}")
        return true
    }

    fun playNext(list: List<SongEntity>): Boolean {
        val pc = target() ?: return false
        val songs = list.filter { it.isOnline && !it.isStream }.take(MOST_SONGS)
        if (songs.isNotEmpty() && send(order("add").put("songs", jsonOf(songs)))) _notices.tryEmit("Next on ${pc.name}")
        else _notices.tryEmit("Files on this phone can't play on ${pc.name}")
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
        scope.launch(Dispatchers.Main) { hear(v.pc, RemoteWord.Take(songs, at, pos, playing)) }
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

        /** A line, or null at the end of the call, or when it is too long to be one of ours. */
        fun readLine(from: Reader): String? {
            val b = StringBuilder()
            while (b.length < LONGEST) when (val ch = from.read()) { -1 -> return null; '\n'.code -> return b.toString(); else -> b.append(ch.toChar()) }
            return null
        }
    }
}
