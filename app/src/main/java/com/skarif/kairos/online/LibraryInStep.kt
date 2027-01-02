package com.skarif.kairos.online

import androidx.room.withTransaction
import com.skarif.kairos.data.db.FavoriteEntity
import com.skarif.kairos.data.db.PlayerDatabase
import com.skarif.kairos.data.db.PlaylistEntity
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * This phone's side of [LibraryDoc]. What changed is found by comparing the library with the note made the last time, so nothing else
 * in the app has to know about it. [Remote] carries it over your Wi-Fi. Files of this phone stay here, in their place in a playlist.
 */
class LibraryInStep(private val folder: File, private val db: PlayerDatabase, private val liked: LikedOnline, private val now: () -> Long = System::currentTimeMillis) {
    /** What came with a library: how many [lists] and [likes] are new here, and what to send back when the PC doesn't have all of it yet. */
    class Taken(val lists: Int, val likes: Int, val sign: String, val answer: String?)

    private val file = File(folder, "instep.json")
    private val one = Mutex()
    private var doc: LibraryDoc? = null
    /** The id both devices know a playlist by, and its id here. */
    private val ids = HashMap<String, Long>()

    private val _deleted = MutableStateFlow<List<SharedList>>(emptyList())
    /** Playlists deleted here or on the PC, for as long as they can come back. */
    val deleted: StateFlow<List<SharedList>> = _deleted.asStateFlow()

    /** A moment after the playlists or likes changed. */
    @OptIn(FlowPreview::class)
    val changes: Flow<Unit> = combine(db.playlists().observeAll(), db.playlists().observeAllItems(), db.favorites().observeIds(), liked.artists, liked.collections) { _, _, _, _, _ -> }.drop(1).debounce(3_000)

    private fun shared(s: SongEntity) = s.isOnline && !s.isStream && s.fileName.length == 11

    private suspend fun look(): LibraryDoc {
        val was = doc ?: runCatching {
            val o = JSONObject(file.readText())
            o.getJSONObject("ids").let { i -> i.keys().forEach { ids[it] = i.getLong(it) } }
            LibraryDoc.parse(o.getString("doc"), now())
        }.getOrNull() ?: LibraryDoc()
        val songs = db.songs().observeAll().first().associateBy { it.id }
        val items = db.playlists().allItems().groupBy { it.playlistId }
        val names = ids.entries.associate { it.value to it.key }
        val lists = db.playlists().allLists().mapNotNull { p ->
            val tracks = items[p.id].orEmpty().sortedBy { it.position }.mapNotNull { songs[it.songId] }
            // A list with only files of this phone would be an empty one on the PC.
            if (p.id !in names && tracks.isNotEmpty() && tracks.none(::shared)) return@mapNotNull null
            val id = names[p.id] ?: "a${UUID.randomUUID().toString().filter { it != '-' }.take(15)}".also { ids[it] = p.id }
            MyList(id, p.name, p.createdAt, tracks.filter(::shared))
        }
        val likes = db.favorites().all().sortedByDescending { it.addedAt }.mapNotNull { songs[it.songId]?.takeIf(::shared) }
        return was.notice(likes, lists, now(), liked.keeps()).also { doc = it }
    }

    private fun keep(d: LibraryDoc) {
        doc = d
        _deleted.value = d.lists.values.filter { !it.live && now() - it.gone < LibraryDoc.KEEP_DELETED && it.tracks().isNotEmpty() }.sortedByDescending { it.gone }
        val text = JSONObject().put("doc", d.json()).put("ids", JSONObject(ids.toMap() as Map<*, *>)).toString()
        // All of it or the old one: half a note would read as everything deleted.
        val part = File(folder, "instep.part").apply { writeText(text) }
        if (!part.renameTo(file)) { file.delete(); part.renameTo(file) }
    }

    /** Makes the library what [d] says. */
    private suspend fun apply(d: LibraryDoc, renamed: Map<String, String>): Pair<Int, Int> = db.withTransaction {
        renamed.forEach { (from, to) -> ids.remove(from)?.let { ids[to] = it } }
        val have = db.songs().observeAll().first().associateBy { it.id }
        val wanted = d.likes.values.filter { !it.off }.map { it.song } + d.lists.values.filter { it.live }.flatMap { it.tracks() }
        wanted.distinctBy { it.id }.filter { it.id !in have }.let { if (it.isNotEmpty()) db.songs().upsertAll(it) }
        val liked = db.favorites().all().mapTo(HashSet()) { it.songId }
        var likes = 0
        for (m in d.likes.values) when {
            !m.off && m.song.id !in liked -> { db.favorites().add(FavoriteEntity(m.song.id, m.at)); likes++ }
            m.off && m.song.id in liked -> db.favorites().remove(m.song.id)
        }
        val here = db.playlists().allLists().associateBy { it.id }
        val files = have.values.filterNot(::shared).mapTo(HashSet()) { it.id }
        var lists = 0
        for (l in d.lists.values.sortedBy { it.made }) {
            val mine = ids[l.id]?.let { here[it] }
            val songs = l.tracks().map { it.id }
            when {
                !l.live -> if (mine != null) { db.playlists().delete(mine.id); ids.remove(l.id) }
                mine == null -> {
                    val id = db.playlists().insert(PlaylistEntity(name = l.name, createdAt = l.made.takeIf { it > 0 } ?: now()))
                    db.playlists().replaceSongs(id, songs)
                    ids[l.id] = id; lists++
                }
                else -> {
                    if (mine.name != l.name) db.playlists().rename(mine.id, l.name)
                    val old = db.playlists().songIds(mine.id)
                    // The same songs in the same order, also when one is in it twice here, stay as they are.
                    if (old.filter { it !in files }.distinct() != songs) db.playlists().replaceSongs(mine.id, weave(old, songs) { it in files })
                }
            }
        }
        lists to likes
    }

    /** This phone's library as text, and a sign to tell it from others. */
    suspend fun text(): Pair<String, String> = alone { look().prune(now()).let { keep(it); it.json() to it.sign() } }

    /** The PC's library arrived; null when it isn't one. */
    suspend fun take(text: String): Taken? = alone {
        val theirs = LibraryDoc.parse(text, now()) ?: return@alone null
        val (both, renamed) = LibraryDoc.merge(look(), theirs)
        val (lists, songs) = apply(both, renamed)
        val likes = songs + liked.take(both.keeps())
        keep(both)
        val sign = both.sign()
        Taken(lists, likes, sign, if (sign == theirs.sign()) null else both.json())
    }

    /** Brings a deleted playlist back, here and on the PC. */
    suspend fun restore(id: String) = alone {
        val d = look()
        val l = d.lists[id]?.takeIf { !it.live } ?: return@alone
        d.copy(lists = d.lists + (id to l.copy(nameAt = now() + 1))).let { apply(it, emptyMap()); keep(it) }
    }

    /** A playlist that came over by itself. */
    suspend fun add(name: String, songs: List<SongEntity>) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val have = db.songs().observeAll().first().mapTo(HashSet()) { it.id }
            db.songs().upsertAll(songs.filter { it.id !in have })
            db.playlists().create(name, songs.map { it.id })
        }
        Unit
    }

    private suspend fun <T> alone(f: suspend () -> T): T = one.withLock { withContext(Dispatchers.IO) { f() } }
}
