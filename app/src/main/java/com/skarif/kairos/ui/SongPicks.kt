package com.skarif.kairos.ui

import android.util.AtomicFile
import com.skarif.kairos.data.Picks
import com.skarif.kairos.data.Taste
import com.skarif.kairos.data.choosePicks
import com.skarif.kairos.data.firstArtist
import com.skarif.kairos.data.normalize
import com.skarif.kairos.data.pickSeeds
import com.skarif.kairos.data.similarSongs
import com.skarif.kairos.data.songKey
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
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

/** What the picks are made from. [mine]: songs in your playlists and likes. */
class PickInput(
    val plays: List<Pair<Long, Long>>, val byId: Map<Long, SongEntity>, val library: List<SongEntity>,
    val liked: Set<Long>, val mine: Set<Long>, val taste: Taste, val blocked: Set<Long>,
)

/** "Picked for you" on Home: kept on disk, made again four times a day at most, or when asked. */
class SongPicks(
    private val scope: CoroutineScope,
    file: File,
    private val input: suspend () -> PickInput,
    /** What goes with a song; empty without a connection. */
    private val radio: suspend (SongEntity) -> List<SongEntity>,
    private val seen: (List<SongEntity>) -> Unit,
) {
    private val file = AtomicFile(file)
    private val _picks = MutableStateFlow(Picks())
    val picks: StateFlow<Picks> = _picks.asStateFlow()
    private val _busy = MutableStateFlow(true)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private var job: Job? = null
    private var loaded = false
    /** The songs shown are the phone's own (Offline mode or no connection): never saved, and made again once online. */
    private var own = false

    /** [online]: from the online source; otherwise from the songs on this phone. */
    fun refresh(online: Boolean, force: Boolean = false) {
        if (job?.isActive == true) return
        job = scope.launch {
            _busy.value = true
            try {
                if (!loaded) {
                    runCatching { withContext(Dispatchers.IO) { Picks.of(file.readFully().decodeToString()) } }.onSuccess { p -> seen(p.songs.map { it.song }); _picks.value = p }
                    loaded = true
                }
                val old = _picks.value
                val fresh = old.songs.isNotEmpty() && own != online && System.currentTimeMillis() - old.at in 0..KEEP_MS
                if (!force && fresh) return@launch
                make(old, online)
            } finally { _busy.value = false }
        }
    }

    private suspend fun make(old: Picks, online: Boolean) {
        val now = System.currentTimeMillis()
        val turn = old.turn + 1
        val made = withContext(Dispatchers.Default) {
            val i = input()
            val seeds = pickSeeds(i.plays, i.byId, i.liked, now, turn)
                .ifEmpty { i.library.shuffled(Random(turn)).distinctBy { firstArtist(it) }.take(4) }
            val heard = HashMap<String, Int>()
            for ((id, _) in i.plays) i.byId[id]?.let { heard.merge(normalize(firstArtist(it)), 1, Int::plus) }
            if (online) {
                val found = coroutineScope { seeds.map { s -> async { s to radio(s) } }.awaitAll() }.filter { it.second.isNotEmpty() }
                val known = i.byId.values.filter { !it.isOnline || it.id in i.mine || i.taste.plays.containsKey(it.id) }.mapTo(HashSet(), ::songKey)
                val list = choosePicks(found, known, heard, old).filter { it.song.id !in i.blocked }
                if (list.isNotEmpty()) return@withContext true to list
                // No connection: what is on screen stays.
                if (old.songs.isNotEmpty()) return@withContext null
            }
            val library = i.library.filter { it.id !in i.blocked }
            val found = seeds.map { s -> s to similarSongs(listOf(s), library, i.taste, 24, Random(turn), seeds.mapTo(HashSet()) { it.id }) }
            false to choosePicks(found, seeds.mapTo(HashSet(), ::songKey), heard, old)
        } ?: return
        own = !made.first
        // "Not for me" may have been tapped meanwhile: keep its latest list.
        val no = _picks.value.no
        _picks.value = Picks(now, turn, made.second.filter { p -> no.none { it.first == p.song.id } }, no)
        save()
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

    private companion object { const val KEEP_MS = 6 * 3600_000L }
}
