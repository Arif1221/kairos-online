package com.skarif.kairos.online

import com.skarif.kairos.data.db.PlayerDatabase
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.playback.PlayerConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Listen together through [NtfyRelay], with shared control: anyone in the session can play, pause and seek, and a
 * guest's Next/Previous asks the host (who has the queue) to skip. Every phone sends what its listener did and follows
 * what the others did; the latest action wins ([isNewer]). Lives app-wide (next to the sleep timer) so it keeps going
 * with the screen off. Player calls run on the main thread, as MediaController needs.
 */
class ListenTogether(
    private val player: PlayerConnection,
    private val db: PlayerDatabase,
    private val relay: NtfyRelay,
    private val scope: CoroutineScope,
) {
    sealed interface Mode {
        data object Off : Mode
        data class Hosting(val invite: TogetherInvite) : Mode
        data class Following(val title: String?, val status: Status) : Mode
    }

    enum class Status { CONNECTING, LIVE, RECONNECTING, AWAY, HOST_LOCAL, CANT_PLAY }

    private val _mode = MutableStateFlow<Mode>(Mode.Off)
    val mode: StateFlow<Mode> = _mode.asStateFlow()

    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val notices: SharedFlow<String> = _notices.asSharedFlow()

    /** Host's switch: may friends play, pause, seek and skip? On a guest, what the host last said. */
    private val _guestsControl = MutableStateFlow(true)
    val guestsControl: StateFlow<Boolean> = _guestsControl.asStateFlow()

    /** Friends in the session: counted by the host, passed on to guests in its messages. */
    private val _listeners = MutableStateFlow(0)
    val listeners: StateFlow<Int> = _listeners.asStateFlow()

    private val _people = MutableStateFlow<List<Persona>>(emptyList())
    /** Everyone here, the host first, when the host's Kairos says so. */
    val people: StateFlow<List<Persona>> = _people.asStateFlow()
    /** This phone's own id among [people]. */
    val myId: String get() = me
    /** Who you are, from Settings. */
    @Volatile var persona: () -> Persona = { Persona("", "", Picture.RECORD, 0) }
    private fun self() = persona().copy(id = me, on = "android", host = hosting)
    private fun nameOf(id: String) = _people.value.firstOrNull { it.id == id }?.name?.ifEmpty { null } ?: "A friend"
    private var tellName: () -> Unit = {}
    /** You changed your name, picture or colour. */
    fun personaChanged() = tellName()

    /** Finds a song by id; the screen sets this to also see online songs not saved yet. */
    @Volatile var lookup: (Long) -> SongEntity? = { null }

    /**
     * Switches this phone between the audio track and the music video; the screen sets it. Everyone plays the same one:
     * a video often has its own intro and length, so the same second of audio and video don't line up.
     */
    @Volatile var videoSwitch: (Boolean) -> Unit = {}

    private fun matchVideo(s: Snapshot) {
        if (s.song != null && !s.end && s.video != player.state.value.videoActive) { quiet(); videoSwitch(s.video) }
    }

    private var job: Job? = null
    private var invite: TogetherInvite? = null
    private var hosting = false
    private var me = ""
    private var clock = 0L // Lamport clock: above every message seen or sent
    private var limited = false
    /** Changes the player makes while applying a friend's action are not the listener's: don't send them back. */
    private var quietUntil = 0L
    private var quietAt = 0L
    /** This phone's clock error, so every phone measures "when" alike (see [trueNow]). */
    private var clockOffset = 0L
    private fun trueNow() = System.currentTimeMillis() + clockOffset
    /** The speed a guest is using to slide back into step (1 when in step). */
    private var nudge = 1f
    private fun setNudge(rate: Float) {
        if (kotlin.math.abs(rate - nudge) < 0.005f) return
        nudge = rate; player.setSpeed(rate)
    }
    /** Asks the running session to send now (the host's switch changed, a friend joined). */
    private var sendNow: () -> Unit = {}
    /** When this phone's listener last tapped play/pause/seek. A guest sends only those, never a phone call's pause. */
    private var actedAt = 0L

    val following: Boolean get() = _mode.value is Mode.Following

    fun host(): TogetherInvite {
        val inv = TogetherInvite.create()
        start(inv, host = true)
        _mode.value = Mode.Hosting(inv)
        return inv
    }

    fun join(text: String): Boolean {
        val inv = TogetherInvite.parse(text) ?: return false
        start(inv, host = false)
        _mode.value = Mode.Following(null, Status.CONNECTING)
        return true
    }

    private fun start(inv: TogetherInvite, host: Boolean) {
        stop()
        invite = inv; hosting = host; limited = false; clock = 0; quietUntil = 0; quietAt = 0; actedAt = 0
        _listeners.value = 0
        if (!host) _guestsControl.value = true
        me = java.util.UUID.randomUUID().toString().take(8)
        _people.value = if (host) listOf(self()) else emptyList()
        job = scope.launch(Dispatchers.Main) { run(inv) }
    }

    fun stop() {
        if (nudge != 1f || following) { nudge = 1f; player.setSpeed(1f) }
        val m = _mode.value
        job?.cancel(); job = null
        val inv = invite
        // Tell guests once, unless the relay already refused us for the day.
        if (m is Mode.Hosting && inv != null && !limited) {
            val end = Snapshot(++clock, trueNow(), false, 0, null, end = true, from = me)
            scope.launch { relay.publish(inv.topic, inv.seal(end.json())) }
        }
        // Guests say goodbye, so the host's count drops at once.
        if (m is Mode.Following && inv != null && !limited) {
            val bye = TogetherPresence(++clock, me, here = false)
            scope.launch { relay.publish(inv.topic, inv.seal(bye.json())) }
        }
        sendNow = {}
        tellName = {}
        _listeners.value = 0
        _people.value = emptyList()
        invite = null
        _mode.value = Mode.Off
    }

    /** A guest picked other music (a song, a list): that replaces the host's song, so they leave. */
    fun userControl() {
        if (!following) return
        stop()
        _notices.tryEmit("Stopped listening together")
    }

    /** The listener tapped play/pause, seek or skip in the app: share it. */
    fun userAct() { actedAt = System.currentTimeMillis() }

    /** Host: let friends control playback, or keep it to yourself. Sent to everyone right away. */
    fun setGuestsControl(on: Boolean) {
        if (!hosting || _guestsControl.value == on) return
        _guestsControl.value = on
        sendNow()
    }

    /** A guest when the host keeps control to themself: true (with a note) means don't do it. */
    fun blocked(): Boolean {
        if (!following || _guestsControl.value) return false
        _notices.tryEmit("The host is controlling the music")
        return true
    }

    /** A guest's Next/Previous: true when it was sent to the host instead (the guest has no queue of its own). */
    fun skip(forward: Boolean): Boolean {
        if (!following) return false
        val inv = invite ?: return true
        if (limited) { _notices.tryEmit("Your taps can't reach the others today: the relay's daily limit was reached"); return true }
        val k = TogetherSkip(++clock, me, forward)
        scope.launch { if (relay.publish(inv.topic, inv.seal(k.json())) == NtfyRelay.Sent.LIMITED) limitedAsGuest() }
        return true
    }

    /** The guest's player couldn't play the host's song (blocked here, age-gated, stream error). */
    fun playbackFailed() {
        val m = _mode.value as? Mode.Following ?: return
        player.pause()
        _mode.value = m.copy(status = Status.CANT_PLAY)
        _notices.tryEmit("Can't play this one here")
    }

    private fun quiet() { quietAt = System.currentTimeMillis(); quietUntil = quietAt + QUIET_MS }

    private fun limitedAsGuest() {
        if (limited) return
        limited = true
        _notices.tryEmit("Your taps can't reach the others today: the free relay's daily limit was reached. You still follow along.")
    }

    private suspend fun run(inv: TogetherInvite) = kotlinx.coroutines.coroutineScope {
        launch { clockOffsetMs()?.let { clockOffset = it } } // until it answers, the phone's own clock
        var hostSongId: Long? = null
        var lastSeq = Long.MIN_VALUE
        var lastFrom = ""
        var last: Snapshot? = null // newest from the host, for the drift fix and the away watch
        var heardAt = System.currentTimeMillis()
        var driftTries = 0
        var settled = Status.CONNECTING // the status to go back to when a reconnect brings nothing new
        val skipsDone = HashSet<Pair<String, Long>>()
        val seen = HashMap<String, Long>() // host: friends' last check-in
        val known = HashMap<String, Persona>()
        fun gather() { val t = System.currentTimeMillis(); _people.value = listOf(self()) + seen.filterValues { countListeners(mapOf("" to it), t) == 1 }.keys.map { known[it] ?: Persona(it, "", Picture.LETTER, 6) } }
        var appliedOtherSinceSend = false

        // --- Sending what this phone's listener did ---
        val gate = SendGate()
        var pending: Job? = null
        var lastSentAt = 0L
        var lastSent: Snapshot? = null // host: what it last told everyone, to notice when it no longer holds
        fun schedule() {
            val now = System.currentTimeMillis()
            // Quiet mutes only what applying a friend's action did, never a tap made since.
            if (now < quietUntil && actedAt < quietAt) return
            if (!hosting) {
                // A guest shares only taps (not a phone call's pause), only for the host's song, only when in step.
                if (limited || now - actedAt > ACT_WINDOW_MS) return
                if ((_mode.value as? Mode.Following)?.status != Status.LIVE) return
                if (player.state.value.songId != hostSongId) return
            }
            pending?.cancel()
            pending = launch {
                delay(gate.offer(System.currentTimeMillis()))
                // Nothing loaded yet: say nothing rather than "host is playing a file from their phone".
                if (player.state.value.songId == null) return@launch
                gate.sent(System.currentTimeMillis())
                lastSentAt = System.currentTimeMillis()
                appliedOtherSinceSend = false
                val snap = snapshot()
                // A guest's own tap is now the newest state: follow it, not the host's older message (or the drift fix
                // would pull this phone straight back to where it was before the seek).
                if (!hosting) { last = snap; driftTries = 0 } else lastSent = snap
                // A send that has started finishes even if a newer change arrives meanwhile.
                val sent = withContext(NonCancellable) { relay.publish(inv.topic, inv.seal(snap.json())) }
                if (sent == NtfyRelay.Sent.LIMITED) {
                    if (hosting) {
                        limited = true
                        _notices.tryEmit("Listen together paused: the free relay's daily limit was reached. Try on Wi-Fi or tomorrow.")
                        stop()
                    } else limitedAsGuest()
                }
            }
        }
        sendNow = { if (hosting) { actedAt = System.currentTimeMillis(); schedule() } }
        if (hosting) tellName = { gather(); sendNow() }
        // playWhenReady, not isPlaying: buffering still means "playing".
        launch { player.state.map { Triple(it.songId, it.playWhenReady, it.videoActive) }.distinctUntilChanged().collect { schedule() } }
        launch { player.seeks.collect { schedule() } }

        if (hosting) launch {
            // Heartbeat, so guests can tell a quiet host from a gone one; and drop friends who stopped checking in.
            var tick = 0L
            while (isActive) {
                delay(1_000); tick += 1_000
                // Stalled or slipped: tell everyone where we really are (once playing again, so the spot is real).
                // Not at 1x (the listener's own speed): positions run apart by design, so don't chase them. And at most
                // one correction per 10 s, so nothing odd can spend the relay's daily allowance.
                val sent = lastSent
                if (sent != null && player.livePlaying() && pending?.isActive != true &&
                    kotlin.math.abs(player.liveSpeed() - 1f) < 0.01f && System.currentTimeMillis() - lastSentAt > 10_000 &&
                    hostOffTrack(sent, player.state.value.songId, player.livePositionMs(), trueNow())
                ) sendNow()
                if (tick % 60_000 != 0L) continue
                val n = countListeners(seen, System.currentTimeMillis())
                if (n < _listeners.value) {
                    _listeners.value = n
                    val were = _people.value
                    gather()
                    _notices.tryEmit("${were.firstOrNull { w -> _people.value.none { it.id == w.id } }?.name?.ifEmpty { null } ?: "A friend"} left")
                }
                if (player.livePlayWhenReady() && System.currentTimeMillis() - lastSentAt >= HEARTBEAT_MS) schedule()
            }
        } else launch {
            // Check in, so the host can count who's here.
            val again = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
            tellName = { again.trySend(Unit) }
            while (isActive) {
                if (!limited) relay.publish(inv.topic, inv.seal(TogetherPresence(++clock, me, here = true, who = self()).json()))
                if (withTimeoutOrNull(PRESENCE_EVERY_MS) { again.receive() } != null) delay(1_000)
            }
        }
        if (!hosting) launch {
            // Away watcher and drift fix between messages: a gentle speed change for small gaps, a jump for big ones
            // (never play/pause, so a phone call's pause is never undone mid-call).
            while (isActive) {
                delay(DRIFT_CHECK_MS)
                val s = last ?: continue
                val m = _mode.value as? Mode.Following ?: continue
                if (s.playing && System.currentTimeMillis() - heardAt > TOGETHER_AWAY_MS && m.status == Status.LIVE) {
                    _mode.value = m.copy(status = Status.AWAY)
                    _notices.tryEmit("Host seems to be away")
                }
                // At most two tries per message: on a slow line each seek rebuffers and lands behind again.
                // The listener just tapped here: let it settle and be sent before checking the gap.
                if (System.currentTimeMillis() - actedAt < ACT_WINDOW_MS + 1_000) continue
                val inStep = m.status == Status.LIVE && s.playing && player.livePlaying() && s.song?.id == player.state.value.songId
                if (!inStep) { setNudge(1f); continue }
                val target = expectedPosition(s, trueNow())
                // At most two jumps per message: on a slow line each seek rebuffers and lands behind again.
                val jump = if (driftTries < 2) driftSeek(s, player.state.value.songId, player.livePositionMs(), true, trueNow()) else null
                if (jump != null) { driftTries++; setNudge(1f); quiet(); player.seekTo(jump) }
                else setNudge(syncRate(player.livePositionMs() - target))
            }
        }

        // --- Following what the others did ---
        suspend fun receive(text: String) {
            // Anything that decrypts means the stream is back.
            (_mode.value as? Mode.Following)?.let { if (it.status == Status.RECONNECTING) _mode.value = it.copy(status = settled) }
            TogetherPresence.parse(text)?.let { p ->
                clock = maxOf(clock, p.seq)
                if (!hosting || p.from == me) return
                val wasHere = countListeners(seen, System.currentTimeMillis()) > 0 && p.from in seen
                val who = nameOf(p.from)
                if (p.here) seen[p.from] = System.currentTimeMillis() else seen.remove(p.from)
                val was = known[p.from]
                p.who?.let { known[p.from] = it.copy(id = p.from, host = false) }
                gather()
                val n = countListeners(seen, System.currentTimeMillis())
                if (n != _listeners.value) {
                    if (p.here && !wasHere) _notices.tryEmit("${nameOf(p.from)} joined")
                    if (!p.here && n < _listeners.value) _notices.tryEmit("$who left")
                    _listeners.value = n
                    sendNow() // the newcomer (and everyone's count) gets the current state now
                } else if (was != null && was != known[p.from]) sendNow() // a new name or picture
                return
            }
            TogetherSkip.parse(text)?.let { k ->
                clock = maxOf(clock, k.seq)
                // Only the host has the queue. A skip is done once, even when the relay replays it.
                if (hosting && k.from != me && _guestsControl.value && skipsDone.add(k.from to k.seq)) {
                    actedAt = System.currentTimeMillis() // the new song is the host's to send, quiet or not
                    if (k.forward) player.next() else player.previous()
                    _notices.tryEmit("${nameOf(k.from)} ${if (k.forward) "skipped" else "went back"}")
                }
                return
            }
            val s = Snapshot.parse(text) ?: return
            clock = maxOf(clock, s.seq)
            if (!isNewer(s.seq, s.from, lastSeq, lastFrom)) {
                if (s.seq == lastSeq && s.from == lastFrom) {
                    // The relay replays its newest message on reconnect: we're back, nothing changed.
                    (_mode.value as? Mode.Following)?.let { if (it.status == Status.RECONNECTING) _mode.value = it.copy(status = settled) }
                }
                return
            }
            lastSeq = s.seq; lastFrom = s.from
            if (s.host) {
                hostSongId = s.song?.id
                if (!hosting) { _guestsControl.value = s.guestsControl; _listeners.value = s.listeners; _people.value = s.people }
            } else if (hostSongId == null) hostSongId = s.song?.id // joined after a friend's tap: it names the host's song
            if (s.from == me) {
                // Our own message came back as the newest. If we applied someone else's in the meantime (a tie that
                // went the other way here), ours is still the winner everywhere: apply it so we end up the same.
                if (!appliedOtherSinceSend) return
                appliedOtherSinceSend = false
            } else appliedOtherSinceSend = true
            if (hosting) { applyAsHost(s); return }
            if (!followable(s, hostSongId)) return
            // The newest action, the host's or a friend's, is what to drift against.
            last = s; driftTries = 0
            // Never later than the host's own clock says: an old cached message must not look fresh.
            if (s.host) heardAt = minOf(System.currentTimeMillis(), s.at - clockOffset)
            applyAsGuest(s)
            (_mode.value as? Mode.Following)?.let { settled = it.status }
        }

        var attempt = 0
        while (isActive) {
            try {
                relay.subscribe(inv.topic).collect { body ->
                    attempt = 0
                    inv.open(body)?.let { receive(it) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Stream dropped or never opened; reconnect below.
            }
            (_mode.value as? Mode.Following)?.let {
                if (it.status != Status.RECONNECTING) settled = it.status
                _mode.value = it.copy(status = Status.RECONNECTING)
            }
            delay(BACKOFF_S[attempt.coerceAtMost(BACKOFF_S.lastIndex)] * 1000L)
            attempt++
        }
    }

    private suspend fun snapshot(): Snapshot {
        val id = player.state.value.songId
        val song = id?.let { lookup(it) ?: db.songs().observe(it).first() }
        return Snapshot(
            ++clock, trueNow(), player.livePlayWhenReady(), player.livePositionMs(), song, from = me, host = hosting,
            video = player.state.value.videoActive,
            guestsControl = if (hosting) _guestsControl.value else true, listeners = if (hosting) _listeners.value else 0,
            people = if (hosting) _people.value else emptyList(),
        )
    }

    /** The host follows a friend's play/pause/seek, for the song it's on; the song itself stays the host's call. */
    private fun applyAsHost(s: Snapshot) {
        if (s.end || s.song == null || s.song.id != player.state.value.songId) return
        // Our own winning message (see receive) is already true here; a friend's counts only if friends may control.
        if (s.from != me && !_guestsControl.value) return
        matchVideo(s)
        when (val step = guestStep(s, s.song.id, player.livePositionMs(), player.livePlayWhenReady(), trueNow())) {
            is GuestStep.Seek -> { quiet(); player.seekTo(step.posMs); matchPlay(step.play) }
            GuestStep.Play -> { quiet(); player.toggle(); _notices.tryEmit("${nameOf(s.from)} pressed play") }
            GuestStep.Pause -> { quiet(); player.pause(); _notices.tryEmit("${nameOf(s.from)} paused") }
            else -> Unit
        }
    }

    private suspend fun applyAsGuest(s: Snapshot) {
        val m = _mode.value as? Mode.Following ?: return
        // This song already failed here: stay paused instead of retrying (and re-erroring) on every heartbeat.
        if (m.status == Status.CANT_PLAY && s.song != null && s.song.id == player.state.value.songId) return
        matchVideo(s)
        val step = guestStep(s, player.state.value.songId, player.livePositionMs(), player.livePlayWhenReady(), trueNow())
        when (step) {
            GuestStep.Ended -> { stop(); _notices.tryEmit("Session ended"); return }
            GuestStep.HostLocal -> {
                quiet(); player.pause()
                if (m.status != Status.HOST_LOCAL) _notices.tryEmit("Host is playing a song from their phone")
                _mode.value = m.copy(status = Status.HOST_LOCAL)
                return
            }
            GuestStep.HostAway -> {
                quiet(); player.pause()
                if (m.status != Status.AWAY) _notices.tryEmit("Host seems to be away")
                _mode.value = m.copy(title = s.song?.title ?: m.title, status = Status.AWAY)
                return
            }
            is GuestStep.Load -> {
                _mode.value = m.copy(title = step.song.title, status = Status.LIVE)
                quiet()
                // Only a song the guest doesn't have yet: an existing row keeps its date added and genre.
                if (db.songs().observe(step.song.id).first() == null) db.songs().upsertAll(listOf(step.song))
                player.play(listOf(step.song), 0)
                if (!s.playing) player.pause() // paused session: load without a burst of sound
                withTimeoutOrNull(LOAD_WAIT_MS) { player.state.first { it.songId == step.song.id } }
                quiet()
                player.seekTo(expectedPosition(s, trueNow()))
                if (!s.playing) player.pause()
                return
            }
            is GuestStep.Seek -> { quiet(); player.seekTo(step.posMs); matchPlay(step.play) }
            GuestStep.Play -> if (!player.livePlayWhenReady()) {
                quiet(); player.toggle()
                if (m.status == Status.LIVE) _notices.tryEmit("${nameOf(s.from)} pressed play")
            }
            GuestStep.Pause -> {
                quiet(); player.pause()
                if (m.status == Status.LIVE) _notices.tryEmit("${nameOf(s.from)} paused")
            }
            GuestStep.None -> Unit
        }
        _mode.value = m.copy(title = s.song?.title ?: m.title, status = Status.LIVE)
    }

    private fun matchPlay(play: Boolean) {
        if (play && !player.livePlayWhenReady()) player.toggle() else if (!play && player.livePlayWhenReady()) player.pause()
    }

    private companion object {
        /** Only says "still here": position changes are sent when they happen (see hostOffTrack). */
        const val HEARTBEAT_MS = 5 * 60_000L
        const val DRIFT_CHECK_MS = 1_000L
        const val LOAD_WAIT_MS = 15_000L
        /** Long enough for a seek or a load to settle on a slow line. */
        const val QUIET_MS = 2_500L
        /** A tap and the player change it causes arrive this close together. */
        const val ACT_WINDOW_MS = 2_000L
        val BACKOFF_S = longArrayOf(2, 5, 15, 30)
    }
}
