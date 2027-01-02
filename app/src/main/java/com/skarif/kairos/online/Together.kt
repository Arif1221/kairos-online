package com.skarif.kairos.online

import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * A Listen together room: the relay topic and the key every message is encrypted with. Both travel only inside the
 * invite text the host shares, so the relay sees ciphertext and a random topic name.
 */
class TogetherInvite(val room: String, val key: ByteArray) {
    val topic: String get() = "kairos-$room"

    /** A link friends can tap. The room and key come after the #, so the website never gets them; every version of Kairos finds them there. */
    fun text(): String = "Listen with me on Kairos Music: https://kairos-music.vercel.app/join#kairos-together:$room.${URL.encodeToString(key)}"

    /** AES-256-GCM with a fresh 12-byte nonce: base64(nonce || ciphertext). */
    fun seal(plain: String): String {
        val nonce = ByteArray(NONCE).also(random::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        }
        return Base64.getEncoder().encodeToString(nonce + c.doFinal(plain.toByteArray()))
    }

    /** The plain text, or null for anything not sealed with this key (wrong room, garbage, tampering). */
    fun open(body: String): String? = runCatching {
        val raw = Base64.getDecoder().decode(body.trim())
        if (raw.size <= NONCE) return null
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, raw, 0, NONCE))
        }
        String(c.doFinal(raw, NONCE, raw.size - NONCE))
    }.getOrNull()

    companion object {
        private const val NONCE = 12
        private val random = SecureRandom()
        private val URL = Base64.getUrlEncoder().withoutPadding()
        private val TOKEN = Regex("""kairos-together:([A-Za-z0-9_-]{22})\.([A-Za-z0-9_-]{43})""")

        fun create(): TogetherInvite {
            val room = ByteArray(16).also(random::nextBytes)
            val key = ByteArray(32).also(random::nextBytes)
            return TogetherInvite(URL.encodeToString(room), key)
        }

        /** Finds an invite anywhere in pasted text (chat messages add words, line breaks, punctuation). */
        fun parse(text: String): TogetherInvite? {
            val m = TOKEN.find(text) ?: return null
            val key = runCatching { Base64.getUrlDecoder().decode(m.groupValues[2]) }.getOrNull() ?: return null
            return if (key.size == 32) TogetherInvite(m.groupValues[1], key) else null
        }
    }
}

/**
 * What is playing, sent whole every time so any single message is enough to catch up. Everyone sends these
 * (shared control); [host] marks the host's, the only ones that may change the song or end the session.
 * [at] is the sender's clock when [pos] was read; [song] is null when the host plays a file from their phone.
 * [seq] is a Lamport clock and [from] the sender's id: together they order every message, latest wins.
 */
data class Snapshot(
    val seq: Long,
    val at: Long,
    val playing: Boolean,
    val pos: Long,
    val song: SongEntity?,
    val end: Boolean = false,
    val from: String = "",
    val host: Boolean = true,
    /** The host's switch: may friends play, pause, seek and skip? */
    val guestsControl: Boolean = true,
    /** How many friends the host hears from (host's messages only). */
    val listeners: Int = 0,
    /** Playing the music video rather than the audio track: they often differ in intro and length. */
    val video: Boolean = false,
    /** From the host: who is here. Empty from versions without profiles. */
    val people: List<Persona> = emptyList(),
) {
    /** With as many of the [people] as there is room for. */
    fun json(): String {
        for (n in people.size downTo 1) text(people.take(n)).let { if (it.toByteArray().size <= ROOM) return it }
        return text(emptyList())
    }
    private fun text(people: List<Persona>): String = JSONObject().apply {
        put("v", 1); put("seq", seq); put("at", at); put("playing", playing); put("pos", pos)
        // Radio and podcast streams have no shared timeline: guests treat them like the host's own files.
        put("song", song?.takeIf { it.isOnline && !it.isStream }?.let(::songJson) ?: JSONObject.NULL)
        if (end) put("end", true)
        put("from", from)
        if (!host) put("h", false)
        if (!guestsControl) put("ctl", false)
        if (video) put("vid", true)
        if (listeners > 0) put("n", listeners)
        if (people.isNotEmpty()) put("room", org.json.JSONArray(people.map { it.json() }))
    }.toString()

    companion object {
        private const val ROOM = 2800 // bytes that still fit in the relay's 4 KB once sealed
        fun parse(json: String): Snapshot? = runCatching {
            val o = JSONObject(json)
            if (o.getInt("v") != 1) return null
            val s = o.optJSONObject("song")
            Snapshot(
                seq = o.getLong("seq"), at = o.getLong("at"), playing = o.getBoolean("playing"), pos = o.getLong("pos"),
                song = s?.let(::songOf),
                end = o.optBoolean("end"),
                from = o.optString("from"),
                host = o.optBoolean("h", true),
                guestsControl = o.optBoolean("ctl", true),
                video = o.optBoolean("vid"),
                listeners = o.optInt("n"),
                people = Persona.parse(o.optJSONArray("room")),
            )
        }.getOrNull()
    }
}

/** A song as phones and PCs send it to each other. */
fun songJson(s: SongEntity): JSONObject = JSONObject().put("id", s.fileName).put("t", s.title).put("a", s.artist).put("d", s.durationMs)
    .put("al", s.album).put("art", s.artUrl ?: "")

fun songOf(o: JSONObject): SongEntity = onlineSong(o.getString("id"), o.getString("t"), o.getString("a"), o.optLong("d"), o.optString("al"), o.optString("art"))

/** A guest's Next or Previous: only the host has the queue, so the host does it and sends the new song. */
data class TogetherSkip(val seq: Long, val from: String, val forward: Boolean) {
    fun json(): String = JSONObject().put("v", 1).put("seq", seq).put("from", from)
        .put("skip", if (forward) "next" else "previous").toString()

    companion object {
        fun parse(json: String): TogetherSkip? = runCatching {
            val o = JSONObject(json)
            if (o.getInt("v") != 1) return null
            val skip = o.getString("skip")
            TogetherSkip(o.getLong("seq"), o.getString("from"), skip == "next")
        }.getOrNull()
    }
}

/** A guest saying it's here (on joining, then every few minutes) or gone (on leaving), so the host can count. */
data class TogetherPresence(val seq: Long, val from: String, val here: Boolean, val who: Persona? = null) {
    fun json(): String = JSONObject().put("v", 1).put("seq", seq).put("from", from)
        .put("presence", if (here) "here" else "gone").apply { who?.let { put("who", it.json()) } }.toString()

    companion object {
        fun parse(json: String): TogetherPresence? = runCatching {
            val o = JSONObject(json)
            if (o.getInt("v") != 1) return null
            TogetherPresence(o.getLong("seq"), o.getString("from"), o.getString("presence") == "here", Persona.parse(o.optJSONObject("who")))
        }.getOrNull()
    }
}

/** A guest checks in every 5 min; two missed check-ins and it counts as gone (closed app, lost signal). */
const val PRESENCE_EVERY_MS = 5 * 60_000L
private const val PRESENCE_TIMEOUT_MS = 12 * 60_000L

fun countListeners(lastSeen: Map<String, Long>, nowMs: Long): Int = lastSeen.values.count { nowMs - it <= PRESENCE_TIMEOUT_MS }

/** Message order: the higher clock wins; on a tie, the sender id decides, the same way on every phone. */
fun isNewer(seq: Long, from: String, lastSeq: Long, lastFrom: String): Boolean =
    seq > lastSeq || (seq == lastSeq && from > lastFrom)

/**
 * Whether a guest should act on [s]. A friend's play/pause/seek counts only for the song the host is on: a late one
 * for the previous song must not pull everyone back to it.
 */
fun followable(s: Snapshot, hostSongId: Long?): Boolean =
    s.host || (!s.end && s.song != null && s.song.id == hostSongId)

/** Where the host is now, by the guest's clock. Phone clocks are trusted as they are (spec: within a few seconds). */
fun expectedPosition(s: Snapshot, nowMs: Long): Long {
    val pos = (if (s.playing) s.pos + (nowMs - s.at) else s.pos).coerceAtLeast(0)
    val d = s.song?.durationMs ?: 0
    return if (d > 0) pos.coerceAtMost(d) else pos
}

/** Longer than the host's heartbeat gap with room to spare: a playing host this quiet is gone. */
const val TOGETHER_AWAY_MS = 12 * 60_000L

sealed interface GuestStep {
    data class Load(val song: SongEntity, val posMs: Long, val play: Boolean) : GuestStep
    /** Jump to [posMs], and play or pause to match: one message can carry both (pause, then a seek). */
    data class Seek(val posMs: Long, val play: Boolean) : GuestStep
    data object Play : GuestStep
    data object Pause : GuestStep
    data object HostLocal : GuestStep
    data object HostAway : GuestStep
    data object Ended : GuestStep
    data object None : GuestStep
}

private const val SEEK_THRESHOLD_MS = 1_500

/** What a guest's player should do to match [s]. */
fun guestStep(s: Snapshot, localSongId: Long?, localPosMs: Long, localPlaying: Boolean, nowMs: Long): GuestStep {
    if (s.end) return GuestStep.Ended
    val song = s.song ?: return GuestStep.HostLocal
    // An old "playing" snapshot the relay kept after the host vanished: its position means nothing now.
    if (s.playing && nowMs - s.at > TOGETHER_AWAY_MS) return GuestStep.HostAway
    val target = expectedPosition(s, nowMs)
    return when {
        song.id != localSongId -> GuestStep.Load(song, target, s.playing)
        kotlin.math.abs(localPosMs - target) > SEEK_THRESHOLD_MS -> GuestStep.Seek(target, s.playing)
        s.playing && !localPlaying -> GuestStep.Play
        !s.playing && localPlaying -> GuestStep.Pause
        else -> GuestStep.None
    }
}

private const val DRIFT_THRESHOLD_MS = 2_000

/**
 * Where to seek a guest that has drifted while both are playing, or null. Wider than [guestStep]'s threshold because a
 * seek rebuffers, and buffering time alone would otherwise trigger the next seek.
 */
fun driftSeek(s: Snapshot, localSongId: Long?, localPosMs: Long, localPlaying: Boolean, nowMs: Long): Long? {
    if (!s.playing || !localPlaying || s.end || s.song?.id != localSongId) return null
    val target = expectedPosition(s, nowMs)
    return if (kotlin.math.abs(localPosMs - target) > DRIFT_THRESHOLD_MS) target else null
}

/**
 * Playback speed that slides a guest back into step without a jump: [errMs] is how far it is ahead of the host
 * (negative: behind). Up to 6% faster or slower, which the time-stretcher keeps at the same pitch; 1 when close enough.
 */
fun syncRate(errMs: Long): Float =
    if (kotlin.math.abs(errMs) < NUDGE_DEADBAND_MS) 1f else (1f - errMs / 5_000f).coerceIn(1f - MAX_NUDGE, 1f + MAX_NUDGE)

private const val NUDGE_DEADBAND_MS = 40
private const val MAX_NUDGE = 0.06f

/**
 * The host's own check: is it no longer where its last message says (it stalled to buffer, or the song ran on at a
 * different speed)? Then guests are off by the same amount and it should say so now, not at the next keep-alive.
 */
fun hostOffTrack(sent: Snapshot, songId: Long?, posMs: Long, nowMs: Long): Boolean =
    sent.playing && sent.song?.id == songId && kotlin.math.abs(posMs - expectedPosition(sent, nowMs)) > HOST_TRACK_MS

private const val HOST_TRACK_MS = 400

/** SNTP: how far this phone's clock is behind true time, from the four timestamps of one exchange. */
fun ntpOffset(t0: Long, t1: Long, t2: Long, t3: Long): Long = ((t1 - t0) + (t2 - t3)) / 2

/** An NTP timestamp (seconds since 1900, then a 32-bit fraction) at [at] in [b], as Unix milliseconds. */
fun ntpMs(b: ByteArray, at: Int): Long {
    fun u32(i: Int) = (0..3).fold(0L) { acc, k -> (acc shl 8) or (b[i + k].toLong() and 0xFF) }
    return (u32(at) - 2_208_988_800L) * 1000 + u32(at + 4) * 1000 / 0x1_0000_0000L
}

/**
 * Keeps the host under the relay's budget: at most one send per [minGapMs]. The caller waits [offer]'s delay, sends
 * the latest state then (a newer offer replaces a pending one), and reports it with [sent].
 */
class SendGate(val minGapMs: Long = 2_000) {
    private var last = Long.MIN_VALUE / 2

    fun offer(nowMs: Long): Long = (last + minGapMs - nowMs).coerceAtLeast(0)

    fun sent(nowMs: Long) { last = nowMs }
}
