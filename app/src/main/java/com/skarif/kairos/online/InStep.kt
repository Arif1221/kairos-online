package com.skarif.kairos.online

import com.skarif.kairos.data.db.SongEntity
import org.json.JSONArray
import org.json.JSONObject

/*
 * Playlists and likes, the same on this phone and your PC. Each has all of it and a note of when each thing last changed; when they
 * meet, the later change wins, song by song. No network and no database here, so it's tested. Kairos on Windows has the same in
 * src/lib/inStep.ts, and both are tested with instep.json: change them together. Songs go by their video id ([SongEntity.fileName]).
 */

/** An artist, album or online playlist you liked. [id]: what YouTube calls it, without what either app puts around it. */
data class Kept(val kind: String, val id: String, val title: String, val sub: String? = null, val art: String? = null)
/** A song in a list (or something you liked), when that last changed, and whether the change was taking it out. */
data class Marked<T>(val song: T, val at: Long, val off: Boolean)
typealias Mark = Marked<SongEntity>
data class SharedList(
    val id: String, val name: String, val nameAt: Long, val made: Long, val gone: Long, val order: List<String>, val orderAt: Long, val songs: Map<String, Mark>,
) {
    /** A list that was changed after it was deleted elsewhere stays. */
    val live: Boolean get() = maxOf(nameAt, orderAt, songs.values.maxOfOrNull { it.at } ?: 0) > gone

    /** The songs, in order. Ones the order doesn't know yet (added on the other side meanwhile) come last. */
    fun tracks(): List<SongEntity> {
        val known = order.toHashSet()
        val late = songs.filter { (id, m) -> !m.off && id !in known }.entries.sortedWith(compareBy({ it.value.at }, { it.key })).map { it.key }
        return (order + late).distinct().mapNotNull { id -> songs[id]?.takeIf { !it.off }?.song }
    }
}

/** A playlist as the library has it: only the songs that can play on both. */
data class MyList(val id: String, val name: String, val made: Long, val songs: List<SongEntity>)

data class LibraryDoc(val likes: Map<String, Mark> = emptyMap(), val lists: Map<String, SharedList> = emptyMap(), val kept: Map<String, Marked<Kept>> = emptyMap()) {
    private fun <T> newest(m: Map<String, Marked<T>>): List<T> = m.entries.filter { !it.value.off }.sortedWith(compareByDescending<Map.Entry<String, Marked<T>>> { it.value.at }.thenBy { it.key }).map { it.value.song }
    fun liked(): List<SongEntity> = newest(likes)
    fun keeps(): List<Kept> = newest(kept)

    /** What this becomes with the library as it is now: everything that differs changed just now. The first time, all of it is old. */
    fun notice(likes: List<SongEntity>, lists: List<MyList>, now: Long, keeps: List<Kept> = keeps()): LibraryDoc {
        val first = this.likes.isEmpty() && this.lists.isEmpty()
        fun <T> marksOf(old: Map<String, Marked<T>>, songs: List<T>, id: (T) -> String, at: (Int) -> Long): Map<String, Marked<T>> {
            val out = LinkedHashMap(old)
            val here = songs.mapTo(HashSet(), id)
            songs.forEachIndexed { i, s -> old[id(s)].let { if (it == null || it.off) out[id(s)] = Marked(s, at(i), false) } }
            for ((key, m) in old) if (!m.off && key !in here) out[key] = m.copy(at = now, off = true)
            return out
        }
        fun marks(old: Map<String, Mark>, songs: List<SongEntity>, at: (Int) -> Long) = marksOf(old, songs, { it.fileName }, at)
        val next = LinkedHashMap(this.lists)
        val here = lists.mapTo(HashSet()) { it.id }
        for (l in this.lists.values) if (l.live && l.id !in here) next[l.id] = l.copy(gone = now)
        for (l in lists) {
            val at = if (first) 1 else now
            val order = l.songs.map { it.fileName }.distinct()
            val old = this.lists[l.id]
            val it = if (old == null) SharedList(l.id, l.name, at, l.made, 0, order, at, marks(emptyMap(), l.songs) { at })
            else old.copy(name = l.name, nameAt = if (old.name != l.name) now else old.nameAt, songs = marks(old.songs, l.songs) { now })
            next[l.id] = if (it.tracks().map { s -> s.fileName } != order) it.copy(order = order, orderAt = now) else it
        }
        return LibraryDoc(marks(this.likes, likes) { i -> if (first) (likes.size - i).toLong() else now }, next, marksOf(kept, keeps, { it.id }) { i -> if (kept.isEmpty()) (keeps.size - i).toLong() else now })
    }

    /** Forgets what was taken out long ago. */
    fun prune(now: Long): LibraryDoc {
        fun <T> marks(m: Map<String, Marked<T>>) = m.filterValues { !it.off || now - it.at < KEEP_MARKS }
        return LibraryDoc(marks(likes), lists.mapValues { (_, l) -> l.copy(songs = if (l.live || now - l.gone < KEEP_DELETED) marks(l.songs) else emptyMap()) }, marks(kept))
    }

    /** The same text for the same library: what two sides compare to know that they are in step. */
    fun sign(): String {
        fun marks(m: Map<String, Marked<*>>) = m.map { (id, x) -> "$id:${x.at}:${if (x.off) 1 else 0}" }.sorted().joinToString(",")
        return (listOf(marks(likes), marks(kept)) + lists.values.map { l -> listOf(l.id, l.name, l.nameAt, l.made, l.gone, l.orderAt, l.order.joinToString(","), marks(l.songs)).joinToString("|") }.sorted()).joinToString("\n")
    }

    fun json(): String {
        fun marks(m: Map<String, Mark>) = JSONArray().apply { m.values.forEach { put(JSONArray().put(songJson(it.song)).put(it.at).put(if (it.off) 1 else 0)) } }
        return JSONObject().put("v", 1).put("likes", marks(likes)).put("kept", JSONArray().apply {
            kept.values.forEach { m -> m.song.let { k -> put(JSONArray().put(JSONObject().put("k", k.kind).put("id", k.id).put("t", k.title).apply { k.sub?.let { put("s", it) }; k.art?.let { put("a", it) } }).put(m.at).put(if (m.off) 1 else 0)) } }
        }).put("lists", JSONArray().apply {
            lists.values.forEach { l ->
                put(JSONObject().put("id", l.id).put("name", l.name).put("nameAt", l.nameAt).put("made", l.made).put("gone", l.gone).put("order", JSONArray(l.order)).put("orderAt", l.orderAt).put("songs", marks(l.songs)))
            }
        }).toString()
    }

    companion object {
        private const val DAY = 86_400_000L
        /** A deleted playlist can be brought back for this long. */
        const val KEEP_DELETED = 30 * DAY
        private const val KEEP_MARKS = 180 * DAY
        private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
        private val KINDS = setOf("artist", "album", "playlist")
        private val KEPT_ID = Regex("[A-Za-z0-9_-]{2,80}")
        private val LIST_ID = Regex("[A-Za-z0-9_-]{1,64}")

        /** Null when it isn't a library. A time from the future (a clock that is wrong) counts as now, or it would win for years. */
        fun parse(json: String, now: Long): LibraryDoc? = runCatching {
            val o = JSONObject(json)
            if (o.getInt("v") != 1) return null
            fun time(v: Long) = v.coerceIn(0, now + 300_000)
            fun marks(a: JSONArray?): Map<String, Mark> = LinkedHashMap<String, Mark>().apply {
                for (i in 0 until (a?.length() ?: 0)) runCatching {
                    val m = a!!.getJSONArray(i)
                    val s = songOf(m.getJSONObject(0))
                    if (VIDEO_ID.matches(s.fileName)) put(s.fileName, Mark(s, time(m.optLong(1)), m.optInt(2) == 1))
                }
            }
            val kept = LinkedHashMap<String, Marked<Kept>>()
            o.optJSONArray("kept")?.let { a ->
                for (i in 0 until a.length()) runCatching {
                    val m = a.getJSONArray(i); val k = m.getJSONObject(0)
                    val it = Kept(k.getString("k"), k.getString("id"), k.getString("t").take(300), k.optString("s").take(300).ifEmpty { null }, k.optString("a").takeIf { u -> u.startsWith("https://") })
                    if (it.kind in KINDS && KEPT_ID.matches(it.id)) kept[it.id] = Marked(it, time(m.optLong(1)), m.optInt(2) == 1)
                }
            }
            val lists = o.getJSONArray("lists")
            LibraryDoc(marks(o.getJSONArray("likes")), LinkedHashMap<String, SharedList>().apply {
                for (i in 0 until minOf(lists.length(), 2000)) {
                    val l = lists.optJSONObject(i) ?: continue
                    val id = l.optString("id").takeIf(LIST_ID::matches) ?: continue
                    val order = l.optJSONArray("order") ?: JSONArray()
                    put(id, SharedList(
                        id, l.optString("name").take(200).ifEmpty { "Playlist" }, time(l.optLong("nameAt")), time(l.optLong("made")), time(l.optLong("gone")),
                        (0 until order.length()).map { order.optString(it) }, time(l.optLong("orderAt")), marks(l.optJSONArray("songs")),
                    ))
                }
            }, kept)
        }.getOrNull()

        private fun <T> later(a: Marked<T>?, b: Marked<T>?): Marked<T> = when {
            a == null -> b!!
            b == null -> a
            a.at != b.at -> if (a.at > b.at) a else b
            else -> if (a.off) b else a
        }
        private fun <T> both(a: Map<String, Marked<T>>, b: Map<String, Marked<T>>): Map<String, Marked<T>> = (a.keys + b.keys).associateWith { later(a[it], b[it]) }
        private fun both(a: SharedList, b: SharedList): SharedList {
            val name = if (a.nameAt != b.nameAt) a.nameAt > b.nameAt else a.name >= b.name
            val order = if (a.orderAt != b.orderAt) a.orderAt > b.orderAt else a.order.joinToString(",") >= b.order.joinToString(",")
            return SharedList(
                a.id, (if (name) a else b).name, maxOf(a.nameAt, b.nameAt), minOf(a.made, b.made), maxOf(a.gone, b.gone),
                (if (order) a else b).order, maxOf(a.orderAt, b.orderAt), both(a.songs, b.songs),
            )
        }

        /** Lists of one name that each side made by itself are one list: they take the same id, whichever side asks. */
        private fun sameNames(a: LibraryDoc, b: LibraryDoc): Map<String, String> {
            fun alone(x: LibraryDoc, y: LibraryDoc) = x.lists.values.filter { it.live && it.id !in y.lists }.sortedBy { it.id }.groupBy({ it.name.trim().lowercase(java.util.Locale.ROOT) }, { it.id })
            val theirs = alone(b, a)
            val to = HashMap<String, String>()
            for ((name, ids) in alone(a, b)) ids.forEachIndexed { i, id ->
                theirs[name]?.getOrNull(i)?.let { other -> minOf(id, other).let { to[id] = it; to[other] = it } }
            }
            return to
        }

        /** Both libraries as one, the same whichever side does it; and the lists of [a] that go by another id now. */
        fun merge(a: LibraryDoc, b: LibraryDoc): Pair<LibraryDoc, Map<String, String>> {
            val to = sameNames(a, b)
            fun named(d: LibraryDoc) = d.lists.values.map { it.copy(id = to[it.id] ?: it.id) }.associateBy { it.id }
            val x = named(a); val y = named(b)
            val lists = (x.keys + y.keys).associateWith { id -> val p = x[id]; val q = y[id]; if (p != null && q != null) both(p, q) else (p ?: q)!! }
            return LibraryDoc(both(a.likes, b.likes), lists, both(a.kept, b.kept)) to to.filter { (from, id) -> from != id && from in a.lists }
        }
    }
}

/** [wanted] in place of the songs that are in step, with this phone's own files still after the song they came after. */
fun <T> weave(now: List<T>, wanted: List<T>, own: (T) -> Boolean): List<T> {
    val after = LinkedHashMap<T?, MutableList<T>>() // null is the top
    var last: T? = null
    for (t in now) if (own(t)) after.getOrPut(last) { ArrayList() } += t else last = t
    val out = ArrayList(after[null].orEmpty())
    val placed = hashSetOf<T?>(null)
    for (t in wanted) { out += t; if (placed.add(t)) out += after[t].orEmpty() }
    for ((k, v) in after) if (k !in placed) out += v
    return out
}

/** A piece of something long. */
data class Piece(val id: String, val i: Int, val of: Int, val d: String) {
    fun into(o: JSONObject): JSONObject = o.put("id", id).put("i", i).put("of", of).put("d", d)
    companion object {
        fun of(o: JSONObject): Piece? = if (o.has("d") && o.has("of")) Piece(o.getString("id").take(64), o.getInt("i"), o.getInt("of"), o.getString("d")) else null
    }
}
private const val PART = 50_000 // letters: sealed, and in any alphabet, that stays well under the half a megabyte a PC takes
fun inParts(text: String, id: String): List<Piece> = text.chunked(PART).ifEmpty { listOf("") }.let { l -> l.mapIndexed { i, d -> Piece(id, i, l.size, d) } }
/** Puts [Piece]s together again: the whole text with the last one. */
class Joiner {
    private var id = ""
    private val parts = ArrayList<String>()
    fun add(p: Piece): String? {
        if (p.i == 0) { id = p.id; parts.clear() }
        if (p.id != id || p.i != parts.size || p.of > 200) return null
        parts += p.d
        if (parts.size < p.of) return null
        return parts.joinToString("").also { parts.clear(); id = "" }
    }
}
