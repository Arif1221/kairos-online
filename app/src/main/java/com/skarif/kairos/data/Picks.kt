package com.skarif.kairos.data

import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.SongMatch
import com.skarif.kairos.online.isStream
import com.skarif.kairos.online.itemFromJson
import com.skarif.kairos.online.toJson
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow

/*
 * Songs picked for you: what goes with the songs you're into now, minus what you know, ranked by how well it
 * fits you. Began as the method of Kairos for Windows (native/src/picks.rs), and learns from skips and finished songs too; all the ranking happens on this phone.
 */

/** How many songs Explore shows at most, and Picked for you. */
internal const val MOST = 24
internal const val MOST_PICKED = 30
private const val DAY_MS = 86_400_000L

/** Longer is a mix, not a song. */
internal const val MAX_MS = 900_000L
/** How long a pick you kept passing over stays away. */
private const val REST_MS = 30 * DAY_MS
/** What is left of the score of a pick from a list of the last days: others get their turn. */
private const val LISTED = 0.4

/** A song for you, and the song of yours it goes with ([why], by [by], and its id, [from]). */
data class Pick(val song: SongEntity, val why: String, val by: String, val from: Long = 0)

/** A song that was picked, for the song [from]: how many [times] you had it in front of you, a list counting once, and in the list of when last ([at]). */
data class Shown(val id: Long, val from: Long, val times: Int, val at: Long)

/**
 * [at]: when they were made. [turn] counts the refreshes, so other songs of yours get their turn. [no]: "Not for me", the song and its artist.
 * [shown]: the last picks, to learn from what you did with them.
 */
data class Picks(
    val at: Long = 0, val turn: Int = 0, val songs: List<Pick> = emptyList(), val no: List<Pair<Long, String>> = emptyList(),
    val shown: List<Shown> = emptyList(),
) {
    fun json(): String = JSONObject().put("at", at).put("turn", turn)
        .put("songs", JSONArray().apply { songs.forEach { put(OnlineItem.Track(it.song).toJson().put("why", it.why).put("by", it.by).put("from", it.from)) } })
        .put("no", JSONArray().apply { no.forEach { put(JSONArray().put(it.first).put(it.second)) } })
        .put("shown", JSONArray().apply { shown.forEach { put(JSONArray().put(it.id).put(it.from).put(it.times).put(it.at)) } }).toString()

    /** [song] stands in front of you in this list. */
    fun looked(song: SongEntity, now: Long): Picks {
        val pick = songs.firstOrNull { it.song.id == song.id } ?: return this
        val x = shown.firstOrNull { it.id == song.id } ?: Shown(song.id, pick.from, 0, at)
        // Once per list, however often you come by: [Shown.at] says whether it was counted in this one.
        if (x.times > 0 && x.at >= at) return this
        return copy(shown = shown.filter { it.id != song.id } + x.copy(times = x.times + 1, at = now))
    }

    /** With this list's songs in the log, and what [before] knew of them. */
    fun logged(before: Picks?): Picks {
        val log = (before ?: this).shown
        val there = log.mapTo(HashSet()) { it.id }
        return copy(shown = (log + songs.filter { it.song.id !in there }.map { Shown(it.song.id, it.from, 0, at) }).takeLast(300))
    }

    companion object {
        fun of(text: String): Picks {
            val o = JSONObject(text)
            val songs = o.getJSONArray("songs")
            val no = o.getJSONArray("no")
            // Without it the list was chosen the old way, by the last days only: shown until a new one is made, which is at once.
            val shown = o.optJSONArray("shown")
            return Picks(
                if (shown == null) 0 else o.getLong("at"), o.getInt("turn"),
                (0 until songs.length()).mapNotNull { i ->
                    val s = songs.getJSONObject(i)
                    (itemFromJson(s) as? OnlineItem.Track)?.let { Pick(it.song, s.getString("why"), s.getString("by"), s.optLong("from")) }
                },
                (0 until no.length()).map { i -> no.getJSONArray(i).let { it.getLong(0) to it.getString(1) } },
                (0 until (shown?.length() ?: 0)).map { i -> shown!!.getJSONArray(i).let { Shown(it.getLong(0), it.getLong(1), it.getInt(2), it.getLong(3)) } },
            )
        }
    }
}

/** The first artist as shown, and the form to compare: "ARIJIT SINGH" is Arijit Singh. */
fun firstArtist(s: SongEntity): String = splitArtists(s.artist).firstOrNull() ?: s.artist
private fun artistKey(s: SongEntity) = normalize(firstArtist(s))

/** The same song under another id: "Song (Official Video)" is "Song". */
fun songKey(s: SongEntity): String = SongMatch.titleKey(s.title) + "\n" + artistKey(s)

/** A video's own upload: its picture is the video's, and its artist is often a label's channel. */
val SongEntity.isVideoUpload: Boolean get() = ContentFilter.isVideoSong(this) && artUrl?.contains("ytimg.com") == true

/** [found] when it is surely the song of the [video], with its own cover and its real artist; null when it could be another one. */
fun songOf(video: SongEntity, found: SongEntity?): SongEntity? = found?.takeIf {
    it.id != video.id && !it.isVideoUpload && SongMatch.titleKey(it.title) == SongMatch.titleKey(video.title) &&
        (it.durationMs <= 0 || video.durationMs <= 0 || it.durationMs in video.durationMs * 7 / 10..video.durationMs + 20_000) &&
        (ContentFilter.isExplicit(video) || !ContentFilter.isExplicit(it))
}

private class Candidate(val song: SongEntity) {
    /** What each of your songs adds, by its place in the list of them. */
    val parts = ArrayList<Pair<Int, Double>>(2)
    var score = 0.0
    var by = ""
    var isNew = false
    /** Of the songs that lead here about equally, the one you love most. */
    val from: Int by lazy(LazyThreadSafetyMode.NONE) { parts.maxOf { it.second }.let { best -> parts.filter { it.second >= best * 0.7 }.minOf { it.first } } }
}

/**
 * [found]: for each of your songs, the most loved first, the songs that go with it. High in many of those lists counts most.
 * [known]: the [songKey]s to leave out.
 */
fun choosePicks(found: List<Pair<SongEntity, List<SongEntity>>>, known: Set<String>, taste: Taste, old: Picks, most: Int = MOST): List<Pick> =
    rankPicks(found, known, taste, old, most).together(found)

/** [choosePicks], at most [most] of them and the best first. [weights]: how far to follow each of [found]. [artists]: see [Profile.artists]. */
fun rankPicks(
    found: List<Pair<SongEntity, List<SongEntity>>>, known: Set<String>, taste: Taste, old: Picks, most: Int = MOST,
    weights: List<Double> = found.indices.map { 1.0 / (1 + it * 0.25) }, artists: Map<String, Double> = emptyMap(), now: Long = System.currentTimeMillis(),
): List<Pick> {
    val all = LinkedHashMap<String, Candidate>()
    found.forEachIndexed { i, (_, list) ->
        list.forEachIndexed { rank, s -> all.getOrPut(songKey(s)) { Candidate(s) }.parts += i to weights[i] / (rank + 10) }
    }
    val no = old.no.mapTo(HashSet()) { it.first }
    val noBy = old.no.groupingBy { it.second }.eachCount()
    val before = old.songs.mapTo(HashSet()) { it.song.id }
    // Passed over, or in a list of the last days though you didn't get to it (0 times).
    val passed = old.shown.filter { now - it.at in 0..(if (it.times > 0) REST_MS else 7 * DAY_MS) }.associate { it.id to it.times }
    val real = all.values.filter { !it.song.isVideoUpload }.mapTo(HashSet(artists.keys)) { artistKey(it.song) }
    val left = ArrayList<Candidate>()
    for ((k, c) in all) {
        val s = c.song
        // Not what you know, turned down, skipped or keep passing over, and no jingles or hour-long mixes. No length (0) is fine.
        if (k in known || s.id in no || s.isStream || s.durationMs > 0 && s.durationMs !in 45_000..MAX_MS) continue
        val times = passed[s.id]
        if (times != null && times >= 3 || (taste.liking.songs[s.id] ?: 0.0) < -0.25) continue
        c.by = singerKey(s, real)
        // What a label's name says about you says nothing about this song.
        val fit = if (s.isVideoUpload && artistKey(s) !in real) 1.0 else taste.fit(s)
        if (fit < MIN_FIT) continue
        val love = splitArtists(s.artist).maxOf { artists[normalize(it)] ?: 0.0 }
        c.isNew = taste.isNew(s)
        c.score = c.parts.sumOf { it.second } * fit * (1 + 0.5 * love) * 0.5.pow(noBy[artistKey(s)] ?: 0) *
            (if (s.id in before) 0.25 else 1.0) * (if (times == null) 1.0 else if (times == 0) LISTED else 0.5.pow(times))
        left += c
    }
    return capped(varied(left, most * 2, { it.by }, { it.isNew }) { it.score }, most)
        .map { c -> found[c.from].first.let { Pick(c.song, it.title, firstArtist(it), it.id) } }
}

/** The first [most], but no artist with more than a sixth of them and no reason with more than a third, as long as there are others. */
private fun capped(songs: List<Candidate>, most: Int): List<Candidate> {
    var perArtist = (most / 6).coerceAtLeast(1)
    var perReason = (most / 3).coerceAtLeast(1)
    while (true) {
        val artists = HashMap<String, Int>()
        val reasons = HashMap<Int, Int>()
        val out = songs.filter { c ->
            val ok = (artists[c.by] ?: 0) < perArtist && (reasons[c.from] ?: 0) < perReason
            if (ok) { artists.merge(c.by, 1, Int::plus); reasons.merge(c.from, 1, Int::plus) }
            ok
        }
        if (out.size >= minOf(most, songs.size)) return out.take(most)
        if (perReason < most) perReason += 2 else perArtist++
    }
}

/** By nobody you have listened to, nor in [heard]: artists you have songs of ([normalize]d). */
fun byNewArtist(s: SongEntity, taste: Taste, heard: Set<String>): Boolean =
    taste.isNew(s) && splitArtists(s.artist).map(::normalize).none { it in heard || it == UNKNOWN_ARTIST_KEY }

/**
 * For Explore: [rankPicks] with new artists only, best first. A video stays in whatever its artist says: that is often
 * a label's channel, and who sings shows only once the song itself is found. More than are shown, since some drop out then.
 */
fun newArtistPool(
    found: List<Pair<SongEntity, List<SongEntity>>>, known: Set<String>, taste: Taste, old: Picks, heard: Set<String>,
    weights: List<Double> = found.indices.map { 1.0 / (1 + it * 0.25) }, now: Long = System.currentTimeMillis(),
): List<Pick> = rankPicks(found.map { (s, mix) -> s to mix.filter { it.isVideoUpload || byNewArtist(it, taste, heard) } }, known, taste, old, MOST * 2, weights, now = now)

/** The picks for one artist of yours side by side, and for one song within it, the most loved first; the best stay first within that. */
fun List<Pick>.together(found: List<Pair<SongEntity, List<SongEntity>>>): List<Pick> {
    val songs = found.map { (s, _) -> s.title to firstArtist(s) }
    val artists = songs.map { it.second }
    return sortedWith(compareBy({ artists.indexOf(it.by) }, { songs.indexOf(it.why to it.by) }))
}

/** [old] without the song at hand, and fewer like it from now on. */
fun Picks.without(song: SongEntity) = copy(songs = songs.filter { it.song.id != song.id }, no = (no + (song.id to artistKey(song))).takeLast(400))
