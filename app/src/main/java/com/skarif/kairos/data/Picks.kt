package com.skarif.kairos.data

import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.SongMatch
import com.skarif.kairos.online.isStream
import com.skarif.kairos.online.itemFromJson
import com.skarif.kairos.online.toJson
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.pow

/*
 * Songs picked for you: what goes with the songs you're into now, minus what you know, ranked by how well it
 * fits you. The same method as Kairos for Windows (native/src/picks.rs); all the ranking happens on this phone.
 */

private const val MOST = 24
private const val DAY_MS = 86_400_000L

/** A song for you, and the song of yours it goes with best ([why], by [by]). */
data class Pick(val song: SongEntity, val why: String, val by: String)

/** [at]: when they were made. [turn] counts the refreshes, so other songs of yours get their turn. [no]: "Not for me", the song and its artist. */
data class Picks(val at: Long = 0, val turn: Int = 0, val songs: List<Pick> = emptyList(), val no: List<Pair<Long, String>> = emptyList()) {
    fun json(): String = JSONObject().put("at", at).put("turn", turn)
        .put("songs", JSONArray().apply { songs.forEach { put(OnlineItem.Track(it.song).toJson().put("why", it.why).put("by", it.by)) } })
        .put("no", JSONArray().apply { no.forEach { put(JSONArray().put(it.first).put(it.second)) } }).toString()

    companion object {
        fun of(text: String): Picks {
            val o = JSONObject(text)
            val songs = o.getJSONArray("songs")
            val no = o.getJSONArray("no")
            return Picks(
                o.getLong("at"), o.getInt("turn"),
                (0 until songs.length()).mapNotNull { i ->
                    val s = songs.getJSONObject(i)
                    (itemFromJson(s) as? OnlineItem.Track)?.let { Pick(it.song, s.getString("why"), s.getString("by")) }
                },
                (0 until no.length()).map { i -> no.getJSONArray(i).let { it.getLong(0) to it.getString(1) } },
            )
        }
    }
}

/** The first artist as shown, and the form to compare: "ARIJIT SINGH" is Arijit Singh. */
fun firstArtist(s: SongEntity): String = splitArtists(s.artist).firstOrNull() ?: s.artist
private fun artistKey(s: SongEntity) = normalize(firstArtist(s))

/** The same song under another id: "Song (Official Video)" is "Song". */
fun songKey(s: SongEntity): String = SongMatch.titleKey(s.title) + "\n" + artistKey(s)

/**
 * The songs to start from, one per artist: the three you're most into now (a listen halves in weight every two
 * days, likes fill in), two more that take turns, and what you usually play at this hour. [plays]: song id and time.
 */
fun pickSeeds(
    plays: List<Pair<Long, Long>>, byId: Map<Long, SongEntity>, liked: Collection<Long>, now: Long, turn: Int,
    zone: ZoneId = ZoneId.systemDefault(),
): List<SongEntity> {
    fun List<Map.Entry<Long, Double>>.songs() = sortedByDescending { it.value }.mapNotNull { byId[it.key] }.filter { !it.isStream }
    val weight = HashMap<Long, Double>()
    for ((id, at) in plays) weight.merge(id, 0.5.pow((now - at) / (2.0 * DAY_MS)), Double::plus)
    liked.take(30).forEachIndexed { i, id -> weight.merge(id, 0.3 / (i + 1), Double::plus) }
    val into = weight.entries.toList().songs().distinctBy(::artistKey)
    val others = into.drop(3).take(18)
    val seeds = into.take(3) + List(minOf(2, others.size)) { others[(turn * 2 + it) % others.size] }

    fun hour(t: Long) = Instant.ofEpochMilli(t).atZone(zone).hour
    val hourNow = hour(now)
    val byHour = HashMap<Long, Double>()
    for ((id, at) in plays) if (abs(hour(at) - hourNow).let { minOf(it, 24 - it) } <= 1) byHour.merge(id, 1.0, Double::plus)
    val there = seeds.mapTo(HashSet(), ::artistKey)
    return seeds + listOfNotNull(byHour.entries.toList().songs().firstOrNull { artistKey(it) !in there })
}

private class Candidate(val song: SongEntity, var score: Double, var seed: Int, var best: Double)

/**
 * [found]: for each seed, the most loved first, the songs that go with it. High in many of those lists counts most.
 * [known]: the [songKey]s to leave out. [heard]: how often each artist ([normalize]d) was played.
 */
fun choosePicks(found: List<Pair<SongEntity, List<SongEntity>>>, known: Set<String>, heard: Map<String, Int>, old: Picks): List<Pick> {
    val all = LinkedHashMap<String, Candidate>()
    found.forEachIndexed { seed, (_, list) ->
        list.forEachIndexed { rank, s ->
            val x = 1.0 / (1 + seed * 0.25) / (rank + 10)
            val c = all.getOrPut(songKey(s)) { Candidate(s, 0.0, seed, 0.0) }
            c.score += x
            if (x > c.best) { c.seed = seed; c.best = x }
        }
    }
    val no = old.no.mapTo(HashSet()) { it.first }
    val before = old.songs.mapTo(HashSet()) { it.song.id }
    val most = maxOf(1, heard.values.maxOrNull() ?: 1)
    // Not what you know or turned down, and no jingles or hour-long mixes. No length (0) is fine.
    val left = all.filter { (k, c) -> k !in known && c.song.id !in no && !c.song.isStream && (c.song.durationMs <= 0 || c.song.durationMs in 45_000..900_000) }
        .values.toMutableList()
    for (c in left) {
        val artist = artistKey(c.song)
        c.score *= (1 + 0.4 * (heard[artist] ?: 0) / most) * 0.5.pow(old.no.count { it.second == artist }) * (if (c.song.id in before) 0.25 else 1.0)
    }
    // One by one, so an artist who is already there has to be better each time.
    val there = HashMap<String, Int>()
    val out = ArrayList<Candidate>()
    while (out.size < MOST) {
        val c = left.maxByOrNull { it.score * 0.5.pow(there[artistKey(it.song)] ?: 0) } ?: break
        left.remove(c)
        there.merge(artistKey(c.song), 1, Int::plus)
        out += c
    }
    // Together with the others that go with the same song; the best stay first within it.
    return out.sortedBy { it.seed }.map { c -> found[c.seed].first.let { Pick(c.song, it.title, firstArtist(it)) } }
}

/** [old] without the song at hand, and fewer like it from now on. */
fun Picks.without(song: SongEntity) = copy(songs = songs.filter { it.song.id != song.id }, no = (no + (song.id to artistKey(song))).takeLast(400))
