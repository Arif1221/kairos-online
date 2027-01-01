package com.skarif.kairos.online

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap

/** What a song that hasn't started is waiting for. */
enum class Waiting {
    /** The source hasn't said yet where the sound is. */
    ADDRESS,
    /** The sound was refused; another address is being tried. */
    REFUSED,
    /** The address is known, but nothing has come from it yet. */
    SOUND,
    /** The sound is coming, only slowly. */
    SLOW,
}

const val NO_ANSWER = "YouTube didn't answer"
const val SOUND_REFUSED = "YouTube refuses to send the sound"

/** The source was asked where the sound is, more than once, and said nothing in time. */
class NoAnswerException(cause: Throwable) : IOException(NO_ANSWER, cause)

/** One fresh address after another was refused. */
class SoundRefusedException : IOException(SOUND_REFUSED)

/**
 * The player's own retries, for songs: it opens a song up to four times before it says anything went wrong. What was
 * already tried more than once inside isn't tried all over again, and a silent connection gets two chances, not four:
 * together they kept a song at 0:00 for minutes.
 */
@OptIn(UnstableApi::class)
class SongRetries : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val why = generateSequence<Throwable>(loadErrorInfo.exception) { it.cause }
        // Radio stations keep the usual patience.
        if (loadErrorInfo.loadEventInfo.dataSpec.uri.scheme?.startsWith("kairos-yt") == true &&
            why.any { it is NoAnswerException || it is SoundRefusedException || it is SocketTimeoutException && loadErrorInfo.errorCount >= 2 }
        ) return C.TIME_UNSET
        return super.getRetryDelayMsFor(loadErrorInfo)
    }
}

/** For each song being opened: what it waits for, and how many of its addresses were refused in a row. */
internal class SongStarts(private val now: () -> Long = System::currentTimeMillis) {
    private class Row(val refused: Int, val at: Long, val waiting: Waiting)
    private val rows = ConcurrentHashMap<String, Row>()

    fun waiting(id: String): Waiting? = rows[id]?.waiting

    fun asking(id: String) = set(id) { Waiting.ADDRESS }
    /** The address is known; the next word is the sound's. */
    fun opening(id: String) = set(id) { if (it > 0) Waiting.REFUSED else Waiting.SOUND }
    fun opened(id: String) { rows[id] = Row(0, now(), Waiting.SLOW) }

    /** Another address of [id] was refused: returns how many in a row. Throws [SoundRefusedException] once that is enough for now: each costs about three requests. */
    fun refused(id: String): Int {
        val n = count(id) + 1
        rows[id] = Row(n, now(), Waiting.REFUSED)
        if (n > MOST) throw SoundRefusedException()
        return n
    }

    private fun count(id: String) = rows[id]?.takeIf { now() - it.at in 0..MEMORY_MS }?.refused ?: 0
    private fun set(id: String, to: (Int) -> Waiting) {
        val n = count(id)
        if (rows.size > 100) rows.entries.removeIf { now() - it.value.at !in 0..MEMORY_MS }
        rows[id] = Row(n, now(), to(n))
    }

    companion object {
        const val MOST = 4
        const val MEMORY_MS = 60_000L
    }
}

/** Said when the [what] ("song", "video") hasn't started after five seconds. Only what is known: nobody measured the connection. */
fun waitNotice(waiting: Waiting?, what: String): String = when (waiting) {
    Waiting.ADDRESS -> "YouTube hasn't answered yet. Still trying to load the $what…"
    Waiting.REFUSED -> "YouTube refused to send the $what. Trying another way…"
    Waiting.SOUND -> "YouTube hasn't sent the $what yet. Still waiting…"
    Waiting.SLOW -> "The $what is coming in slowly. Still loading…"
    null -> "The $what is still loading…"
}
