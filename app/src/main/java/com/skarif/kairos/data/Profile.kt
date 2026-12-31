package com.skarif.kairos.data

import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.isStream
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tanh

/*
 * What you love, from all the listening Kairos has kept since it was installed, and the songs of yours that new ones
 * are looked for with. Worked out on this phone, from what is stored already.
 */

private const val DAY_MS = 86_400_000.0
private const val TOP = 12
private const val TURNS = 4

/** A song of yours, and how much you love it. */
class Loved(val song: SongEntity, val weight: Double)

/** [songs]: the most loved first, none you'd rather skip. [artists] ([normalize]d): from 1, loved, to below 0. */
class Profile(val songs: List<Loved>, val artists: Map<String, Double>) {

    /**
     * The songs to start from: the ones you love most (a further song of an artist counts half each time), a few more
     * that take turns, and one you often play at this hour. The first ones matter most.
     */
    fun seeds(plays: List<Listen>, now: Long, turn: Int, zone: ZoneId = ZoneId.systemDefault()): List<Loved> {
        class Open(val it: Loved) { val by = singerKey(it.song, artists.keys) }
        val left = songs.distinctBy { songKey(it.song) }.take(200).mapTo(ArrayList(), ::Open)
        val times = HashMap<String, Int>()
        val order = ArrayList<Loved>()
        while (order.size < TOP + TURNS * 6 && left.isNotEmpty()) {
            val x = left.maxBy { it.it.weight * 0.5.pow(times[it.by] ?: 0) }
            left.remove(x)
            times.merge(x.by, 1, Int::plus)
            order += x.it
        }
        val top = order.take(TOP)
        val others = order.drop(TOP)
        // Four refreshes a day, so the others change every day.
        val turns = if (others.size <= TURNS) others else List(TURNS) { others[(turn / 4 * TURNS + it) % others.size] }

        fun hour(t: Long) = Instant.ofEpochMilli(t).atZone(zone).hour
        val hourNow = hour(now)
        val then = HashMap<Long, Int>()
        for ((id, at, much) in plays) if (much > 0 && abs(hour(at) - hourNow).let { minOf(it, 24 - it) } <= 1) then.merge(id, 1, Int::plus)
        val early = top.take(5)
        val usual = songs.filter { x -> x.song.id in then && early.none { it.song.id == x.song.id } }.maxByOrNull { then.getValue(it.song.id) }
        return (early + listOfNotNull(usual) + top.drop(5) + turns).distinctBy { it.song.id }
    }
}

/** Whose song it is, to tell singers apart: a label's uploads are by many, so each stands for itself. [real]: names known to be artists. */
internal fun singerKey(s: SongEntity, real: Set<String>): String =
    normalize(firstArtist(s)).let { if (s.isVideoUpload && it !in real) "video\n" + songKey(s) else it }

/**
 * What you play now (a listen halves in weight every five days) and what you have ever played (every half year; the
 * hundredth play adds far less than the first), likes ([liked]), songs you keep ([saved]: playlists, downloads) and
 * artists you like, minus skips.
 */
fun profile(
    plays: List<Listen>, byId: Map<Long, SongEntity>, liked: Set<Long>, saved: Set<Long>, likedArtists: Set<String>, now: Long,
): Profile {
    class Sum { var lately = 0.0; var ever = 0.0; var skips = 0.0 }
    val sums = HashMap<Long, Sum>()
    for ((id, at, much) in plays) {
        val days = (now - at).coerceAtLeast(0) / DAY_MS
        val x = sums.getOrPut(id, ::Sum)
        if (much < 0) x.skips += 0.5.pow(days / 21) else { x.lately += much * 0.5.pow(days / 5); x.ever += much * 0.5.pow(days / 180) }
    }
    val real = byId.values.filter { !it.isVideoUpload }.flatMapTo(HashSet()) { splitArtists(it.artist).map(::normalize) }
    val artists = HashMap<String, Double>()
    val songs = ArrayList<Loved>()
    for (id in sums.keys + liked + saved) {
        val song = byId[id] ?: continue
        if (song.isStream || song.durationMs > MAX_MS) continue
        val x = sums[id] ?: Sum()
        val w = 1.2 * tanh(x.lately / 3) + 0.6 * ln(1 + x.ever) + (if (id in liked) 0.8 else 0.0) + (if (id in saved) 0.3 else 0.0) - 0.6 * x.skips
        if (w > 0) songs += Loved(song, w)
        for (a in splitArtists(song.artist)) normalize(a).let { if (it != UNKNOWN_ARTIST_KEY && it in real) artists.merge(it, w, Double::plus) }
    }
    for (a in likedArtists) artists.merge(a, 2.0, Double::plus)
    return Profile(songs.sortedByDescending { it.weight }, artists.mapValues { tanh(it.value / 4) })
}

/**
 * How far to follow each song of yours (its id), judged by what became of the picks that went with it: up to 2 when you
 * finish or like them, down to 0.5 when you skip or keep passing over them.
 */
fun trust(shown: List<Shown>, plays: List<Listen>, liked: Set<Long>): Map<Long, Double> {
    val best = HashMap<Long, Double>()
    for (l in plays) best.merge(l.id, l.much, ::maxOf)
    val good = HashMap<Long, Double>()
    val bad = HashMap<Long, Double>()
    for (x in shown) {
        val much = best[x.id]
        when {
            x.id in liked || much != null && much >= 0.5 -> good.merge(x.from, 1.0, Double::plus)
            much != null && much < 0 -> bad.merge(x.from, 1.0, Double::plus)
            much == null && x.times >= 2 -> bad.merge(x.from, 0.34, Double::plus)
        }
    }
    return (good.keys + bad.keys).associateWith { ((3 + (good[it] ?: 0.0)) / (3 + (bad[it] ?: 0.0))).coerceIn(0.5, 2.0) }
}
