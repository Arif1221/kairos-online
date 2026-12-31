package com.skarif.kairos.ui

import android.util.AtomicFile
import com.skarif.kairos.data.Listen
import com.skarif.kairos.data.Pick
import com.skarif.kairos.data.Profile
import com.skarif.kairos.data.Picks
import com.skarif.kairos.data.Taste
import com.skarif.kairos.data.byNewArtist
import com.skarif.kairos.data.choosePicks
import com.skarif.kairos.data.MOST
import com.skarif.kairos.data.MOST_PICKED
import com.skarif.kairos.data.firstArtist
import com.skarif.kairos.data.isVideoUpload
import com.skarif.kairos.data.newArtistPool
import com.skarif.kairos.data.normalize
import com.skarif.kairos.data.Loved
import com.skarif.kairos.data.profile
import com.skarif.kairos.data.rankPicks
import com.skarif.kairos.data.similarSongs
import com.skarif.kairos.data.songKey
import com.skarif.kairos.data.splitArtists
import com.skarif.kairos.data.together
import com.skarif.kairos.data.trust
import com.skarif.kairos.data.without
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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

/** What the picks are made from. [mine]: your likes, and the songs in your playlists and downloads. [likedArtists]: normalized. */
class PickInput(
    val plays: List<Listen>, val byId: Map<Long, SongEntity>, val library: List<SongEntity>,
    val liked: Set<Long>, val mine: Set<Long>, val taste: Taste, val blocked: Set<Long>, val likedArtists: Set<String> = emptySet(),
)

/**
 * "Picked for you" on Home: kept on disk, made again four times a day at most, or when asked. With [newArtists] it is
 * Explore: the same, but only artists you have never played, and only from online.
 * Both choose from what [Mixes] has kept, and ask the online source for nothing.
 */
class SongPicks(
    private val scope: CoroutineScope,
    file: File,
    private val input: suspend () -> PickInput,
    private val mixes: Mixes,
    private val seen: (List<SongEntity>) -> Unit,
    private val newArtists: Boolean = false,
    /** Explore: what "Picked for you" shows, so nothing stands in both. */
    private val beside: () -> Picks = { Picks() },
    /** Waits until Home's rows are there, or can't be had; are there songs in them? */
    private val home: suspend () -> Boolean = { false },
    /** How many times you have played something: a song's radio often comes before its play counts. */
    private val plays: () -> Int = { 0 },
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
    /** What there was to choose by when the picks were made. */
    private var basis = -1 to -1
    private val most = if (newArtists) MOST else MOST_PICKED
    /** Too few picks: more are added as soon as there is more to choose from. */
    val thin: Boolean get() = own || _picks.value.songs.size < most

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
                if (!force && fresh && !(thin && online && basis != mixes.grown to plays())) return@launch
                // Not due yet, only not full: what you see stays where it is, and more songs come after it.
                make(old, online, add = !force && fresh)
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

    private suspend fun make(old: Picks, online: Boolean, add: Boolean) {
        val now = System.currentTimeMillis()
        val turn = old.turn + 1
        basis = mixes.grown to plays()
        val made = withContext(Dispatchers.Default) {
            val i = input()
            // Everything you ever played counts, not only the last days.
            val you = profile(i.plays, i.byId, i.liked, i.mine - i.liked, i.likedArtists, now)
            if (online) {
                val (list, homeHas) = fromKept(old, i, you, now, turn)
                if (list.isNotEmpty()) return@withContext true to list
                // Nothing to choose from: what is on screen stays, and at the very first Home's own rows stand there.
                if (newArtists || old.songs.isNotEmpty() || homeHas) return@withContext null
            }
            val loved = you.seeds(i.plays, now, turn).filter { it.song.id !in i.blocked }
                .ifEmpty { i.library.shuffled(Random(turn)).distinctBy { firstArtist(it) }.take(4).map { Loved(it, 1.0) } }
            val library = i.library.filter { it.id !in i.blocked }
            val seeds = loved.take(6).map { it.song }
            val found = seeds.map { s -> s to similarSongs(listOf(s), library, i.taste, 24, Random(turn), seeds.mapTo(HashSet()) { it.id }) }
            false to choosePicks(found, seeds.mapTo(HashSet(), ::songKey), i.taste, old, most)
        } ?: return
        own = !made.first
        // "Not for me" may have been tapped meanwhile: keep its latest list.
        val latest = _picks.value
        val songs = made.second.filter { p -> latest.no.none { it.first == p.song.id } }
        val fresh = if (add) {
            val there = latest.songs.mapTo(HashSet()) { songKey(it.song) }
            latest.copy(songs = (latest.songs + songs.filter { songKey(it.song) !in there }).take(most))
        } else Picks(now, turn, songs, latest.no, latest.shown)
        // The phone's own songs are ones you know: nothing to learn from them here.
        if (!own) seen(fresh.songs.map { it.song })
        _picks.value = if (own) fresh else fresh.logged(latest)
        save()
    }

    /** The picks from the songs on this phone's list, and whether Home has songs of its own (looked at only when there are no picks). */
    private suspend fun fromKept(old: Picks, i: PickInput, you: Profile, now: Long, turn: Int): Pair<List<Pick>, Boolean> {
        var homeHas = false
        var kept = mixes.all()
        // Of the songs you love, those there is something for.
        fun lovedNow() = Profile(you.songs.filter { it.song.id !in i.blocked && kept.has(it.song) }, you.artists).seeds(i.plays, now, turn)
            .ifEmpty { i.library.filter { it.id !in i.blocked && kept.has(it) }.shuffled(Random(turn)).distinctBy { firstArtist(it) }.take(4).map { Loved(it, 1.0) } }
        var loved = lovedNow()
        if (loved.isEmpty() && old.songs.isEmpty() && !newArtists) {
            homeHas = home()
            basis = basis.copy(first = mixes.grown)
            kept = mixes.all()
            loved = lovedNow()
        }
        val lists = kept.of(loved.map { it.song })
        val led = loved.filter { it.song.id in lists }.sortedByDescending { it.weight }
        val found = led.map { lists.getValue(it.song.id) }
        val trust = trust(old.shown, i.plays, i.liked)
        val top = led.firstOrNull()?.weight ?: 1.0
        val weights = led.map { (it.weight / top).coerceAtLeast(0.2) * (trust[it.song.id] ?: 1.0) }
        val known = i.byId.values.filter { !it.isOnline || it.id in i.mine || i.taste.plays.containsKey(it.id) }.mapTo(HashSet(), ::songKey)
        val list = if (newArtists) {
            val other = beside()
            known += other.songs.map { songKey(it.song) }
            val heard = (i.library.asSequence() + i.mine.asSequence().mapNotNull { i.byId[it] }).flatMap { splitArtists(it.artist) }.mapTo(HashSet(), ::normalize)
            asSongs(newArtistPool(found, known, i.taste, old.copy(no = old.no + other.no), heard, weights, now), kept) {
                // Who sings a label's video isn't known, so it may be someone you have played.
                !it.song.isVideoUpload && songKey(it.song) !in known && it.song.id !in i.blocked && byNewArtist(it.song, i.taste, heard)
            }
        } else asSongs(rankPicks(found, known, i.taste, old, most + 8, weights, you.artists, now), kept) { songKey(it.song) !in known && it.song.id !in i.blocked }
        return list.together(found) to homeHas
    }

    /**
     * [ranked], with each video as the song itself where [kept] has it: a video's picture is a still with words over
     * it, and its artist often a label. [keep] judges what a record turned out to be.
     */
    private fun asSongs(ranked: List<Pick>, kept: Kept, keep: (Pick) -> Boolean): List<Pick> {
        val out = LinkedHashMap<String, Pick>()
        val by = HashMap<String, Int>()
        val spare = LinkedHashMap<String, Pick>()
        for (video in ranked) {
            if (out.size >= most) break
            val p = if (video.song.isVideoUpload) kept.song(video.song)?.let { video.copy(song = it) } ?: video else video
            if (!keep(p)) continue
            // Uploads by one label may turn out to be all by one singer.
            if (songKey(p.song) !in out && by.merge(normalize(firstArtist(p.song)), 1, Int::plus)!! <= most / 6) out[songKey(p.song)] = p
            else spare.putIfAbsent(songKey(p.song), p)
        }
        // Nobody else to show: the limit gives way.
        for ((k, p) in spare) if (out.size < most) out.putIfAbsent(k, p)
        return out.values.take(most)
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

    /** [song] has stood in front of you for a moment: picks you keep passing over make room for others. */
    fun looked(song: SongEntity) {
        val was = _picks.value
        if (own || was.looked(song, System.currentTimeMillis()) === was) return
        _picks.update { it.looked(song, System.currentTimeMillis()) }
        save()
    }

    /** Your listening history was deleted: what was learned from it goes too. "Not for me" stays. */
    suspend fun forget() { load(); _picks.update { Picks(turn = it.turn, no = it.no) }; save() }

    private fun save() {
        // The phone's own songs are not kept (they have no online id), only what you turned down is.
        val p = _picks.value.let { if (own) it.copy(at = 0, songs = emptyList()) else it }
        scope.launch(Dispatchers.IO) {
            synchronized(file) {
                runCatching { file.startWrite().let { out -> out.write(p.json().toByteArray()); file.finishWrite(out) } }
            }
        }
    }

    private companion object { const val KEEP_MS = 6 * 3600_000L }
}
