package com.skarif.kairos.online

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

/** What two devices say while they get their libraries the same. */
sealed interface StepWord {
    data class Part(val piece: Piece) : StepWord
    /** "Mine is this one now too." */
    data class Same(val sign: String) : StepWord
    data object Sorry : StepWord
    fun into(o: JSONObject): JSONObject = when (this) { is Part -> piece.into(o); is Same -> o.put("same", sign); Sorry -> o.put("sorry", true) }
    companion object {
        /** Null for a newer version's word. */
        fun of(o: JSONObject): StepWord? = if (o.has("same")) Same(o.getString("same")) else if (o.optBoolean("sorry")) Sorry else Piece.of(o)?.let(::Part)
    }
}

/** What to show: comparing now, the same since this moment (and what came over), or why it didn't work. */
sealed interface StepNews {
    data object Busy : StepNews
    data class Same(val lists: Int, val likes: Int) : StepNews
    data class Failed(val why: Why) : StepNews
    enum class Why { SILENT, LIBRARY, OTHER }
}

/**
 * How two devices get their libraries the same, over a line that carries messages. No network and no database in here, so it's tested.
 * Kairos on Windows has the same in src/lib/stepTalk.ts: change them together.
 *
 * Each sends what it has. Who gets one puts the two together: when the other side doesn't have all of it yet, it answers with the
 * whole, and otherwise says that they are the same. So both always hear how it ended; one that hears nothing says so, and can ask again.
 * Call it from one thread.
 */
class StepTalk(
    private val scope: CoroutineScope, private val text: suspend () -> Pair<String, String>, private val take: suspend (String) -> LibraryInStep.Taken?,
    private val send: (StepWord) -> Unit, private val patienceMs: Long = 40_000, private val tell: (StepNews) -> Unit,
) {
    private val join = Joiner()
    private var sign = "" // of the library both had last, as far as this side knows
    private var came: StepNews.Same? = null // since the last time they were the same
    private var timer: Job? = null

    private fun waitLong() { timer?.cancel(); timer = scope.launch { delay(patienceMs); fail(StepNews.Why.SILENT) } }
    private fun fail(why: StepNews.Why) { timer?.cancel(); sign = ""; tell(StepNews.Failed(why)) }
    private fun done() { timer?.cancel(); tell(came ?: StepNews.Same(0, 0)); came = null }
    private fun sendAll(t: String) { waitLong(); inParts(t, UUID.randomUUID().toString()).forEach { send(StepWord.Part(it)) } }

    /** Sends this library, unless the other has the same one already. */
    suspend fun offer(again: Boolean = false) = guarded {
        val (t, s) = text()
        if (!again && s == sign) return@guarded
        sign = s
        tell(StepNews.Busy)
        sendAll(t)
    }

    suspend fun heard(w: StepWord) {
        when (w) {
            StepWord.Sorry -> fail(StepNews.Why.OTHER)
            is StepWord.Same -> if (w.sign == sign) done() // else it changed here meanwhile: the answer to that is still to come
            is StepWord.Part -> {
                waitLong()
                if (w.piece.i == 0) tell(StepNews.Busy)
                val t = join.add(w.piece) ?: return
                if (!guarded {
                        val got = take(t) ?: error("not a library")
                        sign = got.sign
                        if (came == null) came = StepNews.Same(got.lists, got.likes)
                        if (got.answer != null) sendAll(got.answer) else { send(StepWord.Same(got.sign)); done() }
                    }) send(StepWord.Sorry)
            }
        }
    }
    fun close() { timer?.cancel() }

    private suspend fun guarded(f: suspend () -> Unit): Boolean = try { f(); true } catch (e: CancellationException) { throw e } catch (e: Exception) {
        Log.w("KairosRemote", "making the libraries the same", e)
        fail(StepNews.Why.LIBRARY); false
    }
}
