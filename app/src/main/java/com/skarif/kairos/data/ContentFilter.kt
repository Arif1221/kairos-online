package com.skarif.kairos.data

import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.online.OnlineArtist
import com.skarif.kairos.online.OnlineCollection
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.OnlineKind

/** What to leave out of online results. Songs on this phone are never filtered. */
data class ContentPrefs(
    val hideExplicit: Boolean = false,
    val hideVideoSongs: Boolean = false,
    val hideNonMusical: Boolean = false,
) {
    val any: Boolean get() = hideExplicit || hideVideoSongs || hideNonMusical
}

/**
 * Pure rules for [ContentPrefs]; applied after results are fetched (and after the caches), so changing
 * a setting takes effect at once and the caches never hold a filtered copy.
 *
 * These are heuristics on what a search result carries (title, album, length). YouTube's own
 * explicit flag and category are not on a list item, so each rule is best effort and the settings
 * say so.
 */
object ContentFilter {
    /** Album given to plain YouTube videos; official "Topic" songs carry the source's name instead. */
    const val VIDEO_ALBUM = "YouTube"

    private val EXPLICIT = Regex("""(?i)[(\[]\s*(explicit|dirty)\s*[)\]]|\s-\s*explicit\b""")
    private val NON_MUSICAL = Regex(
        """(?i)\b(podcast|full episode|episode\s*\d+|ep\.?\s*\d+|interview|reaction|reacts?\s+to|vlog|trailer|teaser|""" +
            // Not "how to" or "news" alone: "How to Save a Life" and "Bad News" are songs.
            """audiobook|full movie|tutorial|how to (?:play|sing|make|draw|use|get|fix|learn)|unboxing|gameplay|live ?stream|lecture|sermon|""" +
            """(?:breaking|latest|today'?s) news|news (?:today|live|update)|asmr)\b""",
    )
    /** Nothing sung runs this long as one "song"; it is a stream, a talk or a loop. */
    const val MAX_SONG_MS = 3L * 60 * 60 * 1000

    fun isVideoSong(s: SongEntity) = s.isOnline && s.album == VIDEO_ALBUM
    fun isExplicit(s: SongEntity) = s.isOnline && EXPLICIT.containsMatchIn(s.title)
    fun isNonMusical(s: SongEntity) = s.isOnline && (s.durationMs > MAX_SONG_MS || NON_MUSICAL.containsMatchIn(s.title))

    fun keep(s: SongEntity, p: ContentPrefs, hideVideoSongs: Boolean = p.hideVideoSongs): Boolean {
        if (!s.isOnline) return true
        if (p.hideExplicit && isExplicit(s)) return false
        if (hideVideoSongs && isVideoSong(s)) return false
        if (p.hideNonMusical && isNonMusical(s)) return false
        return true
    }

    fun songs(list: List<SongEntity>, p: ContentPrefs): List<SongEntity> = if (!p.any) list else list.filter { keep(it, p) }

    /**
     * Search items. "Hide video songs" does not apply to the Videos tab: that tab is only videos, so
     * the setting would empty it.
     */
    fun items(list: List<OnlineItem>, p: ContentPrefs, kind: OnlineKind): List<OnlineItem> {
        if (!p.any) return list
        val videos = p.hideVideoSongs && kind != OnlineKind.VIDEOS
        return list.filter { it !is OnlineItem.Track || keep(it.song, p, videos) }
    }

    fun collection(c: OnlineCollection, p: ContentPrefs): OnlineCollection =
        if (!p.any) c else OnlineCollection(c.title, c.owner, c.art, c.isAlbum, songs(c.songs, p))

    fun artist(a: OnlineArtist, p: ContentPrefs): OnlineArtist =
        if (!p.any) a else OnlineArtist(a.name, a.art, songs(a.songs, p), a.collections)
}
