package com.skarif.kairos.online

import kotlinx.coroutines.Job
import kotlinx.coroutines.asContextElement
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException

/** Who is waiting for an answer: you, right now; what plays now or next; or a list made in the background. */
enum class Urgency { NOW, SOON, LATER }

/** What is said when the source refuses the network the phone is on; nothing on the phone is wrong. */
const val REFUSED_HERE = "YouTube refuses this network for now"

/** Refused with a web page where an answer belongs: [how] is the way it came, like "HTTP 403 from music.youtube.com". */
class RefusedException(how: String) : IOException("$REFUSED_HERE ($how)")

/** Not asked at all, until [until]: this network was refused ([refused]), or couldn't reach the source a moment ago. */
class RestingException(val until: Long, now: Long, val refused: Boolean) : IOException(
    if (refused) "$REFUSED_HERE. Try again in ${((until - now + 59_999) / 60_000).coerceAtLeast(1)} min" else "No internet connection",
)

/**
 * The pace of every request to the online source. A network that asks too much too quickly is refused for a while, and
 * asking on while refused makes it last longer. So:
 *
 * - what you asked for goes at once; background requests keep a gap, and lists wait for what plays next;
 * - after a refusal the background is quiet for ten minutes on that network, longer each time it happens again. What
 *   you tap is still tried, but not again within half a minute of being refused. Another network has its own record;
 * - when the source can't be found at all (no connection, though the phone thinks there is one) the background waits half a minute.
 */
class Pace(internal var now: () -> Long = System::currentTimeMillis, internal var sleep: (Long) -> Unit = Thread::sleep) {
    /** A piece of work and how urgent it is. Someone who comes to need it sooner may raise [urgency] while it runs. */
    class Lane(
        @Volatile var urgency: Urgency, internal val asked: Boolean = false, internal val probe: Boolean = false, private val job: Job? = null,
    ) { internal fun check() { job?.ensureActive() } }

    /** Background requests on a network wait until [quiet]; what you tap only until [closed], and only at the address that refused: another may still answer. */
    private class Record { var quiet = 0L; val closed = HashMap<String, Long>(); var refusedAt = 0L; var strikes = 0 }

    private val lane = ThreadLocal<Lane?>()
    private val waiting = IntArray(Urgency.entries.size)
    private var lastStart = 0L
    private val records = HashMap<String, Record>()
    private var network = ""
    private var here = records.getOrPut(network) { Record() }
    private var joinedAt = 0L
    private var lostUntil = 0L

    /** Keeps the pauses when the app is closed: a cold start is the busiest moment there is. */
    var keep: (String) -> Unit = {}
    private fun save() {
        val t = now()
        keep(records.filter { it.value.quiet > t }.entries.joinToString("\n") { (id, r) -> "${r.quiet} ${r.strikes} $id" })
    }
    @Synchronized fun restore(kept: String) {
        for (line in kept.lines()) {
            val (until, strikes, id) = line.split(' ', limit = 3).takeIf { it.size == 3 } ?: continue
            // A time further off than any pause is from a clock that was wrong.
            val quiet = until.toLongOrNull()?.takeIf { it - now() in 1..LONGEST_QUIET_MS } ?: continue
            records.getOrPut(id) { Record() }.apply { this.quiet = quiet; this.strikes = strikes.toIntOrNull() ?: 1 }
        }
    }

    /** The phone is on [id] now: a pause belongs to the network that was refused. */
    @Synchronized fun onNetwork(id: String) {
        lostUntil = 0
        if (id == network) return
        network = id
        here = records.getOrPut(id) { Record() }
        joinedAt = now()
    }

    /** True while background requests are refused on this network. */
    val resting: Boolean @Synchronized get() = now() < here.quiet
    val restingUntil: Long @Synchronized get() = here.quiet

    /** The work this thread is doing, or null for what was asked for just now. */
    val current: Lane? get() = lane.get()

    /** Would a request of the work this thread is doing be let through now? */
    val open: Boolean get() { val l = lane.get(); return synchronized(this) { now() >= until(l, null) } }

    private fun until(l: Lane?, host: String?): Long = when {
        l?.probe == true -> 0
        l == null || l.asked || l.urgency == Urgency.NOW -> (if (host != null) here.closed[host] else here.closed.values.maxOrNull()) ?: 0
        else -> maxOf(here.quiet, lostUntil)
    }

    /**
     * Runs [block] with its requests at [urgency]; once this coroutine is cancelled it starts no new ones.
     * [asked]: you asked for it, so it is tried in a pause as a tap is, but it is long enough to need its gaps.
     * [probe]: it is only to see what is wrong, so no pause holds it back.
     */
    suspend fun <T> at(urgency: Urgency, asked: Boolean = false, probe: Boolean = false, block: suspend () -> T): T =
        withContext(lane.asContextElement(Lane(urgency, asked, probe, currentCoroutineContext()[Job]))) { block() }

    /** [at] for blocking code. What is already in a lane stays in it. */
    fun <T> blocking(urgency: Urgency, block: () -> T): T {
        if (lane.get() != null) return block()
        lane.set(Lane(urgency))
        try { return block() } finally { lane.remove() }
    }

    /** Call before each request to [host]: waits for its turn and returns the time it starts, or throws [RestingException]. */
    fun enter(host: String = ""): Long {
        val l = lane.get()
        var mine = -1
        try {
            while (true) {
                l?.check()
                val u = l?.urgency ?: Urgency.NOW
                val wait = synchronized(this) {
                    val t = now()
                    val until = until(l, host)
                    if (t < until) throw RestingException(until, t, refused = t < here.quiet)
                    if (mine < 0) { mine = u.ordinal; waiting[mine]++ }
                    val gap = when (u) { Urgency.NOW -> 0L; Urgency.SOON -> SOON_GAP_MS; Urgency.LATER -> LATER_GAP_MS }
                    val left = if (lastStart > t) 0 else lastStart + gap - t // the clock was set back
                    if (u == Urgency.NOW || left <= 0 && !(u == Urgency.LATER && waiting[Urgency.SOON.ordinal] > 0)) { lastStart = t; return t }
                    left.coerceIn(20, 200)
                }
                sleep(wait)
            }
        } finally { if (mine >= 0) synchronized(this) { waiting[mine]-- } }
    }

    /** The request (or the work) that began at [started] was refused by [host] for asking too much. */
    @Synchronized fun refused(started: Long, host: String = "") {
        // From before the network changed: it says nothing about this one.
        if (started < joinedAt) return
        val t = now()
        // Several on their way together are refused together: that is one refusal.
        if (started <= here.refusedAt) { here.closed[host] = maxOf(here.closed[host] ?: 0, t + FIRST_CLOSED_MS); return }
        if (lane.get()?.probe == true && t < here.quiet) return
        here.refusedAt = t
        here.strikes++
        here.closed[host] = t + (FIRST_CLOSED_MS shl (here.strikes - 1).coerceAtMost(3))
        here.quiet = maxOf(here.quiet, t + (FIRST_QUIET_MS shl (here.strikes - 1).coerceAtMost(4)).coerceAtMost(LONGEST_QUIET_MS))
        save()
    }

    /** The source couldn't be found at all. */
    @Synchronized fun lost() { lostUntil = now() + LOST_MS }

    /** There is a way to it again: what waited for that goes on. A refusal stands. */
    @Synchronized fun found() { lostUntil = 0 }

    /** The request that began at [started] was answered: once the pause is over, the next refusal counts as a first one again. */
    @Synchronized fun answered(started: Long) {
        if (started < joinedAt) return
        lostUntil = 0
        if (here.strikes > 0 && started >= here.quiet) { here.strikes = 0; save() }
    }

    companion object {
        const val SOON_GAP_MS = 250L
        const val LATER_GAP_MS = 600L
        const val FIRST_CLOSED_MS = 30_000L
        const val FIRST_QUIET_MS = 10 * 60_000L
        const val LONGEST_QUIET_MS = 2 * 3600_000L
        const val LOST_MS = 30_000L
    }
}

/** The one pace for YouTube, whoever asks. */
val youtubePace = Pace()
