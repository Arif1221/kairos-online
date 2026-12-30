package com.skarif.kairos.ui

import android.util.AtomicFile
import com.skarif.kairos.data.Listen
import com.skarif.kairos.data.Pick
import com.skarif.kairos.data.Picks
import com.skarif.kairos.data.Taste
import com.skarif.kairos.data.byNewArtist
import com.skarif.kairos.data.choosePicks
import com.skarif.kairos.data.MOST
import com.skarif.kairos.data.firstArtist
import com.skarif.kairos.data.isVideoUpload
import com.skarif.kairos.data.newArtistPool
import com.skarif.kairos.data.normalize
import com.skarif.kairos.data.pickSeeds
import com.skarif.kairos.data.rankPicks
import com.skarif.kairos.data.similarSongs
import com.skarif.kairos.data.songKey
import com.skarif.kairos.data.splitArtists
import com.skarif.kairos.data.together
import com.skarif.kairos.data.without
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

/** What the picks are made from. [mine]: songs in your playlists and likes. */
class PickInput(
    val plays: List<Listen>, val byId: Map<Long, SongEntity>, val library: List<SongEntity>,
    val liked: Set<Long>, val mine: Set<Long>, val taste: Taste, val blocked: Set<Long>,
)

/**
 * "Picked for you" on Home: kept on disk, made again four times a day at most, or when asked. With [newArtists] it is
 * Explore: the same, but only artists you have never played, and only from online.
 */
class SongPicks(
    private val scope: CoroutineScope,
    file: File,
    private val input: suspend () -> PickInput,
    /** What goes with a song; empty without a connection. */
    private val radio: suspend (SongEntity) -> List<SongEntity>,
    private val seen: (List<SongEntity>) -> Unit,
    /** The song of a video, with its own cover and artist, or null when there is no sure one. */
    private val song: suspend (SongEntity) -> SongEntity? = { null },
    private val newArtists: Boolean = false,
    /** Explore: what "Picked for you" shows, so nothing stands in both. */
    private val beside: () -> Picks = { Picks() },
) {
    private val file = AtomicFile(file)
    private val _picks = MutableStateFlow(Picks())
    val picks: StateFlow<Picks> = _picks.asStateFlow()
    private val _busy = MutableStateFlow(true)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private var job: Job? = null
    private var loaded = false
    private val loading = Mutex()
    /** The songs shown are the phone's own (Offline mode or no connection): never saved, and made again once online. */
    private var own = false

    /** [online]: from the online source; otherwise from the songs on this phone. */
    fun refresh(online: Boolean, force: Boolean = false) {
        if (job?.isActive == true) return
        job = scope.launch {
            _busy.value = true
            try {
                load()
                val old = _picks.value
                // Everything on this phone is known, so there is nothing to explore in it: what was found stays.
                if (newArtists && !online) return@launch
                val fresh = old.songs.isNotEmpty() && own != online && System.currentTimeMillis() - old.at in 0..KEEP_MS
                if (!force && fresh) return@launch
                make(old, online)
            } finally { _busy.value = false }
        }
    }

    private suspend fun load() = loading.withLock {
        if (loaded) return@withLock
        runCatching { withContext(Dispatchers.IO) { Picks.of(file.readFully().decodeToString()) } }.onSuccess { p -> seen(p.songs.map { it.song }); _picks.value = p }
        loaded = true
    }

    /** What you turned down, for a backup, and back out of one. */
    suspend fun turnedDown(): List<Pair<Long, String>> { load(); return _picks.value.no }
    suspend fun mergeTurnedDown(more: List<Pair<Long, String>>) {
        load()
        _picks.update { p -> val no = (more.filter { (id, by) -> id != 0L || p.no.none { it.second == by } } + p.no).distinct().takeLast(400); p.copy(songs = p.songs.filter { x -> no.none { it.first == x.song.id } }, no = no) }
        save()
    }

    private suspend fun make(old: Picks, online: Boolean) {
        val now = System.currentTimeMillis()
        val turn = old.turn + 1
        val made = withContext(Dispatchers.Default) {
            val i = input()
            val seeds = pickSeeds(i.plays, i.byId, i.liked, now, turn)
                .ifEmpty { i.library.shuffled(Random(turn)).distinctBy { firstArtist(it) }.take(4) }
            if (online) {
                // The very first time nothing is on screen: what there is shows at once.
                val soFar = { list: List<Pick> -> if (old.songs.isEmpty() && list.isNotEmpty()) _picks.update { p -> p.copy(at = now, songs = list.filter { x -> p.no.none { it.first == x.song.id } }) } }
                val found = coroutineScope { seeds.map { s -> async { s to radio(s) } }.awaitAll() }.filter { it.second.isNotEmpty() }
                val known = i.byId.values.filter { !it.isOnline || it.id in i.mine || i.taste.plays.containsKey(it.id) }.mapTo(HashSet(), ::songKey)
                val list = if (newArtists) {
                    val other = beside()
                    known += other.songs.map { songKey(it.song) }
                    val heard = (i.library.asSequence() + i.mine.asSequence().mapNotNull { i.byId[it] }).flatMap { splitArtists(it.artist) }.mapTo(HashSet(), ::normalize)
                    asSongs(newArtistPool(found, known, i.taste, old.copy(no = old.no + other.no), heard), { soFar(it.together(found)) }) {
                        songKey(it.song) !in known && it.song.id !in i.blocked && byNewArtist(it.song, i.taste, heard)
                    }
                } else {
                    val keep = { p: Pick -> songKey(p.song) !in known && p.song.id !in i.blocked }
                    val ranked = rankPicks(found, known, i.taste, old, MOST + 8)
                    soFar(ranked.filter(keep).take(MOST).together(found)) // the songs take their places when found
                    asSongs(ranked, keep = keep)
                }
                if (list.isNotEmpty()) return@withContext true to list.together(found)
                // No connection: what is on screen stays.
                if (newArtists || old.songs.isNotEmpty()) return@withContext null
            }
            val library = i.library.filter { it.id !in i.blocked }
            val found = seeds.map { s -> s to similarSongs(listOf(s), library, i.taste, 24, Random(turn), seeds.mapTo(HashSet()) { it.id }) }
            false to choosePicks(found, seeds.mapTo(HashSet(), ::songKey), i.taste, old)
        } ?: return
        own = !made.first
        // "Not for me" may have been tapped meanwhile: keep its latest list.
        val no = _picks.value.no
        _picks.value = Picks(now, turn, made.second.filter { p -> no.none { it.first == p.song.id } }, no)
        save()
    }

    /**
     * [ranked], with each video as the song itself: a mix is mostly music videos, whose picture is a still with
     * words over it and whose artist is a label. A few at a time, the best first, until the list is full or [LOOK_MS]
     * are over; the rest stay as they are. [keep] judges what a record turned out to be.
     */
    private suspend fun asSongs(ranked: List<Pick>, soFar: (List<Pick>) -> Unit = {}, keep: (Pick) -> Boolean): List<Pick> {
        val out = LinkedHashMap<String, Pick>()
        val until = System.nanoTime() + LOOK_MS * 1_000_000
        for (few in ranked.chunked(4)) {
            if (out.size >= MOST) break
            val now = if (System.nanoTime() > until) few else coroutineScope {
                few.map { p -> async { if (p.song.isVideoUpload) song(p.song)?.let { p.copy(song = it) } ?: p else p } }.awaitAll()
            }
            for (p in now) if (keep(p)) out.putIfAbsent(songKey(p.song), p)
            soFar(out.values.take(MOST))
        }
        return out.values.take(MOST)
    }

    /** Takes [song] away and shows less of its artist from now on. Returns the way back. */
    fun notForMe(song: SongEntity): () -> Unit {
        val before = _picks.value
        _picks.value = before.without(song)
        save()
        return {
            val now = _picks.value
            // Made anew since: only forget the "no".
            _picks.value = if (now.at == before.at) before else now.copy(no = now.no.filter { it.first != song.id })
            save()
        }
    }

    private fun save() {
        // The phone's own songs are not kept (they have no online id), only what you turned down is.
        val p = _picks.value.let { if (own) it.copy(at = 0, songs = emptyList()) else it }
        scope.launch(Dispatchers.IO) {
            synchronized(file) {
                runCatching { file.startWrite().let { out -> out.write(p.json().toByteArray()); file.finishWrite(out) } }
            }
        }
    }

    private companion object { const val KEEP_MS = 6 * 3600_000L; const val LOOK_MS = 8_000L }
}
