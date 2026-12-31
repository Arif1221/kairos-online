package com.skarif.kairos.online

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicLong

class PaceTest {
    private val clock = AtomicLong(1_000_000)
    private val pace = Pace({ clock.get() }, { clock.addAndGet(it) })
    private fun later() = pace.blocking(Urgency.LATER) { pace.enter() }
    private fun soon() = pace.blocking(Urgency.SOON) { pace.enter() }
    private val minute = 60_000L

    @Test fun `what you tap goes at once, the rest keeps its gap`() {
        assertEquals(List(5) { 1_000_000L }, List(5) { pace.enter() })
        assertEquals(1_000_000L + Pace.LATER_GAP_MS, later())
        assertEquals(1_000_000L + Pace.LATER_GAP_MS + Pace.SOON_GAP_MS, soon())
        assertEquals("a tap doesn't wait for them", clock.get(), pace.enter())
    }

    @Test fun `lookups started together leave one at a time`() = runBlocking<Unit> {
        val real = Pace()
        val starts = pace(real)
        starts.zipWithNext { a, b -> assertTrue("$a then $b", b - a >= Pace.LATER_GAP_MS) }
    }

    private suspend fun pace(p: Pace): List<Long> = p.at(Urgency.LATER) {
        kotlinx.coroutines.coroutineScope { (0 until 4).map { async(Dispatchers.IO) { p.enter() } }.awaitAll().sorted() }
    }

    @Test fun `a refusal quietens the background, then a tap is tried again first`() {
        pace.refused(pace.enter())
        assertTrue(pace.resting)
        assertThrows(RestingException::class.java) { pace.enter() }
        clock.addAndGet(Pace.FIRST_CLOSED_MS)
        pace.enter()
        assertThrows(RestingException::class.java) { later() }
        assertThrows(RestingException::class.java) { soon() }
        clock.addAndGet(Pace.FIRST_QUIET_MS)
        later()
        assertFalse(pace.resting)
    }

    @Test fun `a long piece of work you asked for keeps its gaps, but is tried in a pause`() = runBlocking {
        pace.refused(pace.enter())
        assertFalse(pace.at(Urgency.LATER, asked = true) { pace.open })
        clock.addAndGet(minute)
        assertFalse(pace.at(Urgency.LATER) { pace.open })
        val (a, b) = pace.at(Urgency.LATER, asked = true) { assertTrue(pace.open); pace.enter() to pace.enter() }
        assertEquals(Pace.LATER_GAP_MS, b - a)
    }

    @Test fun `refused again means a longer pause, refused together counts once, and an answer after it starts over`() {
        val a = pace.enter(); val b = pace.enter()
        clock.addAndGet(100)
        pace.refused(a); pace.refused(b)
        assertEquals(clock.get() + 10 * minute, pace.restingUntil)
        clock.addAndGet(minute)
        pace.refused(pace.enter())
        assertEquals(clock.get() + 20 * minute, pace.restingUntil)
        clock.addAndGet(5 * minute)
        pace.answered(pace.enter())
        assertTrue("one answer in the middle doesn't end it", pace.resting)
        clock.addAndGet(20 * minute)
        pace.answered(pace.enter())
        clock.addAndGet(1)
        pace.refused(pace.enter())
        assertEquals(clock.get() + 10 * minute, pace.restingUntil)
    }

    @Test fun `the pause outlives the app, a senseless one doesn't`() {
        var kept = ""
        pace.keep = { kept = it }
        pace.onNetwork("wifi 192.168.1.1")
        pace.refused(pace.enter())
        val next = Pace({ clock.get() }, { clock.addAndGet(it) }).apply { restore(kept); onNetwork("wifi 192.168.1.1") }
        assertTrue(next.resting)
        next.enter() // a tap is tried
        assertFalse(Pace({ clock.get() }).apply { restore("${clock.get() + 30L * 24 * 60 * minute} 1 "); restore("nonsense\n") }.resting)
    }

    @Test fun `a pause belongs to the network that was refused`() {
        pace.onNetwork("wifi")
        val old = pace.enter()
        pace.refused(pace.enter())
        clock.addAndGet(minute)
        pace.onNetwork("mobile")
        assertFalse(pace.resting)
        later()
        pace.refused(old) // sent over the Wi-Fi, refused after the switch
        assertFalse(pace.resting)
        pace.onNetwork("wifi")
        assertTrue("back on it, it still wants its pause", pace.resting)
    }

    @Test fun `a tap is held back only at the address that refused`() {
        pace.refused(pace.enter("music"), "music")
        assertThrows(RestingException::class.java) { pace.enter("music") }
        pace.enter("player")
        assertThrows(RestingException::class.java) { pace.blocking(Urgency.SOON) { pace.enter("player") } }
    }

    @Test fun `with nobody to be found the background waits half a minute, a tap doesn't`() {
        pace.lost()
        assertFalse(assertThrows(RestingException::class.java) { later() }.refused)
        assertFalse(pace.resting)
        pace.answered(pace.enter())
        later()
        pace.lost(); clock.addAndGet(Pace.LOST_MS); later()
        pace.lost(); pace.onNetwork("another"); later()
    }

    @Test fun `a check goes through a pause and doesn't make it longer`() = runBlocking {
        pace.refused(pace.enter())
        val until = pace.restingUntil
        clock.addAndGet(1000)
        pace.at(Urgency.SOON, probe = true) { pace.refused(pace.enter()) }
        assertEquals(until, pace.restingUntil)
    }

    @Test fun `cancelled work asks for nothing more`() = runBlocking<Unit> {
        val inside = CompletableDeferred<Unit>()
        val go = CompletableDeferred<Unit>()
        var after: Throwable? = null
        val job = launch(Dispatchers.IO) {
            pace.at(Urgency.SOON) {
                inside.complete(Unit)
                try { go.await() } catch (_: CancellationException) { }
                after = runCatching { pace.enter() }.exceptionOrNull()
            }
        }
        inside.await()
        job.cancelAndJoin()
        assertTrue("$after", after is CancellationException)
    }

    @Test fun `work someone starts waiting for hurries up`() {
        pace.refused(pace.enter())
        clock.addAndGet(minute)
        pace.blocking(Urgency.SOON) {
            assertThrows(RestingException::class.java) { pace.enter() }
            pace.current!!.urgency = Urgency.NOW
            pace.enter()
        }
    }
}
