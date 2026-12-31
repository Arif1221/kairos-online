package com.skarif.kairos.ui

import android.util.AtomicFile
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.data.firstArtist
import com.skarif.kairos.data.isVideoUpload
import com.skarif.kairos.data.normalize
import com.skarif.kairos.data.songKey
import com.skarif.kairos.data.songOf
import com.skarif.kairos.data.splitArtists
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.SongMatch
import com.skarif.kairos.online.isStream
import com.skarif.kairos.online.itemFromJson
import com.skarif.kairos.online.toJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** What goes with a song of yours ([seed], sung [by]; empty when only a label's name is known), as it came [at]. Seed 0: songs that came with no song leading to them. */
class Mix(val seed: Long, val at: Long, val by: String, val songs: List<SongEntity>)

/**
 * The songs that Picked for you and Explore choose from: those the online source has sent anyway, for a radio, a search,
 * an artist's page or Home. Nothing is asked for here. Kept on the phone; read when picks are made, not held in memory.
 */
class Mixes(
    private val scope: CoroutineScope,
    file: File,
    /** What the settings let through now; they may have changed since a list was kept. */
    private val allowed: (List<SongEntity>) -> List<SongEntity> = { it },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val file = AtomicFile(file)
    private val one = Mutex()
    private val waiting = ArrayList<Mix>()
    private var saver: Job? = null
    /** Goes up when songs came in. */
    @Volatile var grown = 0
        private set

    /** [songs] came from the source: what goes with [seed], or with null just songs that were shown. */
    fun sent(seed: SongEntity?, songs: List<SongEntity>) {
        val real = songs.filter { it.isOnline && !it.isStream }.take(LONG)
        if (real.isEmpty()) return
        synchronized(waiting) {
            waiting += Mix(seed?.id ?: 0, clock(), seed?.takeIf { !it.isVideoUpload }?.let(::firstArtist).orEmpty(), real)
            grown++
            // Pages often come several at once: one write for all of them.
            saver?.cancel()
            saver = scope.launch(Dispatchers.IO) { delay(SAVE_MS); one.withLock { take() } }
        }
    }

    /** All there is now. */
    suspend fun all(): Kept = withContext(Dispatchers.IO) {
        val lists = one.withLock { take() ?: read() }
        Kept(lists.map { Mix(it.seed, it.at, it.by, allowed(it.songs)) })
    }

    suspend fun clear() = one.withLock { withContext(Dispatchers.IO) { synchronized(waiting) { waiting.clear() }; file.delete() } }

    /** Puts what came in since with the rest, and returns it all; null when nothing did. */
    private suspend fun take(): List<Mix>? = withContext(NonCancellable) {
        val new = synchronized(waiting) { waiting.toList().also { waiting.clear() } }
        if (new.isEmpty()) return@withContext null
        val old = read()
        val led = old.filter { it.seed != 0L }.associateByTo(HashMap()) { it.seed }
        for (m in new) if (m.seed != 0L) led[m.seed] = if (m.by.isEmpty()) Mix(m.seed, m.at, led[m.seed]?.by.orEmpty(), m.songs) else m
        val shown = (new.reversed() + old).filter { it.seed == 0L }
        val all = led.values.sortedByDescending { it.at }.take(MOST_KEPT) +
            listOfNotNull(shown.firstOrNull()?.let { m -> Mix(0, m.at, "", shown.flatMap { it.songs }.distinctBy { it.id }.take(MOST_SHOWN)) })
        write(all)
        all
    }

    private fun read(): List<Mix> = runCatching {
        val all = JSONArray(file.readFully().decodeToString())
        val now = clock()
        (0 until all.length()).map { i ->
            val o = all.getJSONObject(i)
            val songs = o.getJSONArray("songs")
            Mix(o.getLong("seed"), o.getLong("at"), o.getString("by"), (0 until songs.length()).mapNotNull { (itemFromJson(songs.getJSONObject(it)) as? OnlineItem.Track)?.song })
        }.filter { now - it.at < KEEP_MS }
    }.getOrDefault(emptyList())

    private fun write(mixes: List<Mix>) {
        runCatching {
            val all = JSONArray()
            for (m in mixes) all.put(JSONObject().put("seed", m.seed).put("at", m.at).put("by", m.by).put("songs", JSONArray().apply { m.songs.forEach { put(OnlineItem.Track(it).toJson()) } }))
            file.startWrite().let { out -> out.write(all.toString().toByteArray()); file.finishWrite(out) }
        }
    }

    private companion object {
        const val KEEP_MS = 60 * 86_400_000L
        const val LONG = 50
        const val MOST_KEPT = 60
        const val MOST_SHOWN = 600
        const val SAVE_MS = 3_000L
    }
}

/** What [Mixes] had when picks were made. */
class Kept(lists: List<Mix>) {
    private val led = lists.filter { it.seed != 0L && it.songs.isNotEmpty() }
    private val byId = led.associateBy { it.seed }
    private val songs = lists.flatMap { it.songs }.distinctBy { it.id }
    private val proper = songs.filter { !it.isVideoUpload }.groupBy { SongMatch.titleKey(it.title) }
    private val shownBy: Map<String, List<SongEntity>> = HashMap<String, ArrayList<SongEntity>>().apply {
        for (m in lists) if (m.seed == 0L) for (s in m.songs) if (!s.isVideoUpload) splitArtists(s.artist).forEach { getOrPut(normalize(it), ::ArrayList) += s }
    }

    /** Is there anything that goes with [song]: a list of its own, or other songs of its artist? */
    fun has(song: SongEntity): Boolean = song.id in byId || shown(song).any { songKey(it) != songKey(song) }

    private fun shown(song: SongEntity) = if (song.isVideoUpload) emptyList() else shownBy[normalize(firstArtist(song))].orEmpty()

    /** What goes with each of [seeds] (the most loved first), the seed with its real singer: its own list, then for the first song of an artist what else was shown of them. */
    fun of(seeds: List<SongEntity>): Map<Long, Pair<SongEntity, List<SongEntity>>> {
        val artists = HashSet<String>()
        return seeds.associate { s ->
            val own = byId[s.id]
            val by = own?.by?.ifEmpty { null } ?: firstArtist(if (s.isVideoUpload) song(s) ?: s else s)
            val more = if (artists.add(normalize(by))) shown(s) else emptyList()
            s.id to (s.copy(artist = by) to (own?.songs.orEmpty() + more).distinctBy { it.id })
        }.filterValues { it.second.isNotEmpty() }
    }

    /** The song of a [video], with its own cover and artist, when it is among the songs here; null when it isn't. */
    fun song(video: SongEntity): SongEntity? = proper[SongMatch.titleKey(video.title)]?.firstNotNullOfOrNull { songOf(video, it) }
}
