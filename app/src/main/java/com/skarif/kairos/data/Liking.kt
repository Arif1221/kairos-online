package com.skarif.kairos.data

import com.skarif.kairos.data.db.PlayEventEntity
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.SongMatch
import com.skarif.kairos.online.isStream
import kotlin.math.pow

/*
 * What you like, learned from how you listen: songs you finish count for themselves and their artist, songs you
 * skip count against them, and both fade. All of it happens on this phone.
 */

private const val DAY_MS = 86_400_000L
/** Shorter listens are kept only to learn from: they don't show as plays. */
const val PLAY_SHOWN_MS = 5_000L

/** One listen: [much] is the share of the song you heard (1 = all of it), or -1 for a skip. */
data class Listen(val id: Long, val at: Long, val much: Double = 1.0)

/** Long enough to count as played: 30 s, or half of a short song. */
fun PlayEventEntity.isListen(song: SongEntity?): Boolean =
    listenedMs >= minOf(30_000L, song?.durationMs?.takeIf { it > 0 }?.div(2) ?: 30_000L)

/**
 * The listens and skips in [events]. A song left early is a skip only when another one starts within a minute:
 * otherwise you just stopped listening.
 */
fun listens(events: List<PlayEventEntity>, byId: Map<Long, SongEntity>): List<Listen> {
    val sorted = events.sortedBy { it.startedAt }
    return sorted.mapIndexedNotNull { i, e ->
        val song = byId[e.songId]
        if (e.isListen(song)) {
            val length = song?.durationMs?.takeIf { it > 0 } ?: 200_000L
            Listen(e.songId, e.startedAt, if (e.completed) 1.0 else (e.listenedMs.toDouble() / length).coerceIn(0.1, 1.0))
        } else {
            val next = sorted.getOrNull(i + 1) ?: return@mapIndexedNotNull null
            if (next.songId != e.songId && next.startedAt - e.startedAt - e.listenedMs < 60_000L) Listen(e.songId, e.startedAt, -1.0) else null
        }
    }
}

/** How much you like each song and each artist ([normalize]d): above 0 yes, below 0 no. */
class Liking(val songs: Map<Long, Double> = emptyMap(), val artists: Map<String, Double> = emptyMap())

/** A listen halves in weight every 30 days, a skip every 14. A skip counts for a third against the artist. */
fun liking(listens: List<Listen>, byId: Map<Long, SongEntity>, now: Long): Liking {
    val songs = HashMap<Long, Double>()
    val artists = HashMap<String, Double>()
    // A song is usually played many times: split its artists once.
    val names = HashMap<Long, List<String>>()
    for (l in listens) {
        val skip = l.much < 0
        val x = l.much * 0.5.pow((now - l.at).coerceAtLeast(0) / ((if (skip) 14.0 else 30.0) * DAY_MS))
        songs.merge(l.id, x, Double::plus)
        val by = names.getOrPut(l.id) { byId[l.id]?.let { splitArtists(it.artist).map(::normalize) }.orEmpty() }
        for (a in by) if (a != UNKNOWN_ARTIST_KEY) artists.merge(a, if (skip) x / 3 else x, Double::plus)
    }
    return Liking(songs, artists)
}

/** Below this [Taste.fit] a song isn't suggested: you skipped it twice lately, or so. */
internal const val MIN_FIT = 0.35

/**
 * Takes [n] of [songs], best [score] first, but an artist who is already there has to be better each time, and more
 * so right after their own song. At least one in five is by someone new to you, as long as there is one.
 */
fun <T> varied(songs: List<T>, n: Int, artist: (T) -> String, isNew: (T) -> Boolean, score: (T) -> Double): List<T> {
    val left = songs.toMutableList()
    val times = HashMap<String, Int>()
    val out = ArrayList<T>(minOf(n, songs.size))
    while (out.size < n && left.isNotEmpty()) {
        val before = out.lastOrNull()?.let(artist)
        fun now(x: T) = artist(x).let { a -> score(x) * 0.5.pow(times[a] ?: 0) * if (a == before) 0.3 else 1.0 }
        val due = out.size % 5 == 4 && out.takeLast(4).none(isNew)
        val x = (if (due) left.filter(isNew).maxByOrNull(::now) else null) ?: left.maxBy(::now)
        left.remove(x)
        times.merge(artist(x), 1, Int::plus)
        out += x
    }
    return out
}

/**
 * What to play next from [mixes], YouTube's lists for the last songs of this session, the newest first: high in
 * several of them counts most, then what you like, and what you heard in the last days steps back.
 * [titles]: the [SongMatch.titleKey]s already in the queue. [blocked]: hidden and snoozed songs.
 */
fun rankMixes(mixes: List<List<SongEntity>>, taste: Taste, n: Int, titles: Set<String>, blocked: Set<Long>, now: Long = System.currentTimeMillis()): List<SongEntity> {
    val score = LinkedHashMap<String, Pair<SongEntity, Double>>()
    mixes.forEachIndexed { i, mix ->
        mix.forEachIndexed { rank, s ->
            val x = 1.0 / (1 + i * 0.5) / (rank + 10)
            score.merge(songKey(s), s to x) { a, b -> a.first to a.second + b.second }
        }
    }
    val open = score.values.filter { (s, _) -> s.id !in blocked && !s.isStream && SongMatch.titleKey(s.title) !in titles && taste.fit(s) >= MIN_FIT }
        .map { (s, x) -> s to x * taste.fit(s) * taste.freshness(s, now) }
    return varied(open, n, { normalize(firstArtist(it.first)) }, { taste.isNew(it.first) }) { it.second }.map { it.first }
}
