package com.skarif.kairos.ui

import android.util.AtomicFile
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.firstArtist
import com.skarif.kairos.data.isVideoUpload
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.itemFromJson
import com.skarif.kairos.online.toJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** What goes with a song of yours ([seed], sung [by]), as looked up [at]. */
class Mix(val seed: Long, val at: Long, val by: String, val songs: List<SongEntity>)

/**
 * The lists that Picked for you and Explore choose from, kept on the phone for a week: each time only a few are looked
 * up, and all of them count. Read when picks are made, not held in memory.
 */
class Mixes(
    file: File,
    /** What goes with a song; empty without a connection. */
    private val radio: suspend (SongEntity) -> List<SongEntity>,
    /** The song of a video, with its own cover and artist, or null when there is no sure one. */
    val song: suspend (SongEntity) -> SongEntity? = { null },
    private val connected: () -> Boolean = { true },
    /** What the settings let through now; they may have changed since a list was kept. */
    private val allowed: (List<SongEntity>) -> List<SongEntity> = { it },
) {
    private val file = AtomicFile(file)
    private val one = Mutex()

    /** Each of [seeds] that has a list, by its id. Looks up the first few without one. Empty with no connection. */
    suspend fun of(seeds: List<SongEntity>, now: Long = System.currentTimeMillis()): Map<Long, Mix> = one.withLock {
        if (!connected()) return emptyMap()
        val kept = read().associateByTo(LinkedHashMap()) { it.seed }
        val due = seeds.filter { s -> kept[s.id].let { it == null || now - it.at !in 0..KEEP_MS } }.take(if (kept.isEmpty()) FIRST else EACH)
        val new = coroutineScope {
            due.map { s ->
                async {
                    val name = async { if (s.isVideoUpload) song(s) else null }
                    radio(s).take(LONG).let { l -> if (l.isEmpty()) { name.cancel(); null } else Mix(s.id, now, firstArtist(name.await() ?: s), l) }
                }
            }.awaitAll().filterNotNull()
        }
        // Every one failed: the connection is gone, though it doesn't say so.
        if (due.isNotEmpty() && new.isEmpty()) return emptyMap()
        for (m in new) kept[m.seed] = m
        if (new.isNotEmpty()) write(kept.values.toList())
        seeds.mapNotNull { s -> kept[s.id]?.let { m -> m.seed to Mix(m.seed, m.at, m.by, allowed(m.songs)) } }.toMap()
    }

    /** From now on [found] (by the id of the video) stand for their videos, so they needn't be looked up again. */
    suspend fun replace(found: Map<Long, SongEntity>) {
        if (found.isEmpty()) return
        one.withLock { write(read().map { m -> if (m.songs.none { it.id in found }) m else Mix(m.seed, m.at, m.by, m.songs.map { found[it.id] ?: it }) }) }
    }

    suspend fun clear() = one.withLock { withContext(Dispatchers.IO) { file.delete() } }

    private suspend fun read(): List<Mix> = withContext(Dispatchers.IO) {
        runCatching {
            val all = JSONArray(file.readFully().decodeToString())
            (0 until all.length()).map { i ->
                val o = all.getJSONObject(i)
                val songs = o.getJSONArray("songs")
                Mix(o.getLong("seed"), o.getLong("at"), o.getString("by"), (0 until songs.length()).mapNotNull { (itemFromJson(songs.getJSONObject(it)) as? OnlineItem.Track)?.song })
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun write(mixes: List<Mix>) = withContext(Dispatchers.IO) {
        runCatching {
            val all = JSONArray()
            for (m in mixes.sortedByDescending { it.at }.take(MOST_KEPT)) {
                all.put(JSONObject().put("seed", m.seed).put("at", m.at).put("by", m.by).put("songs", JSONArray().apply { m.songs.forEach { put(OnlineItem.Track(it).toJson()) } }))
            }
            file.startWrite().let { out -> out.write(all.toString().toByteArray()); file.finishWrite(out) }
        }
        Unit
    }

    companion object {
        private const val KEEP_MS = 7 * 86_400_000L
        private const val LONG = 40
        private const val MOST_KEPT = 32
        /** Looked up at once: the very first time, and later. */
        const val FIRST = 10
        const val EACH = 6
    }
}
