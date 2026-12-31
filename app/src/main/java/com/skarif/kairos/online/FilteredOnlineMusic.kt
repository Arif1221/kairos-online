package com.skarif.kairos.online

import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.ContentPrefs
import com.skarif.kairos.data.db.SongEntity
import java.util.concurrent.ConcurrentHashMap

/**
 * What the browsing screens see of an [OnlineMusic]: the same source with "Hide explicit / video songs /
 * non-musical" applied to what it returns. Everything else (streaming, downloads, matching a local song with
 * [findSong]) goes straight to [inner], so a setting can never stop a song that is already queued or an
 * imported playlist from matching.
 *
 * The same first page of a search asked for again within hours comes from memory. How quickly the rest are asked is up to [Pace].
 */
class FilteredOnlineMusic(
    private val inner: OnlineMusic,
    /** Told of every song that came, and the song whose radio it came in, if any. */
    private val sent: (seed: SongEntity?, songs: List<SongEntity>) -> Unit = { _, _ -> },
    private val prefs: () -> ContentPrefs,
) : OnlineMusic by inner {
    private val pages = ConcurrentHashMap<String, Pair<Long, OnlinePage>>()

    override suspend fun search(query: String, kind: OnlineKind, after: OnlinePage?): OnlinePage {
        val key = if (after == null) "$kind|${query.trim().lowercase()}" else null
        val page = key?.let { pages[it]?.takeIf { (at, _) -> System.currentTimeMillis() - at in 0..KEEP_MS }?.second }
            ?: inner.search(query, kind, after).also { if (key != null && it.items.isNotEmpty()) pages[key] = System.currentTimeMillis() to it; sent(null, it.items.filterIsInstance<OnlineItem.Track>().map { t -> t.song }) }
        val p = prefs()
        return if (p.any) page.withItems(ContentFilter.items(page.items, p, kind)) else page
    }

    override suspend fun collection(id: String): OnlineCollection = ContentFilter.collection(inner.collection(id).also { sent(null, it.songs) }, prefs())

    override suspend fun artist(id: String, name: String): OnlineArtist = ContentFilter.artist(inner.artist(id, name).also { sent(null, it.songs) }, prefs())

    override suspend fun radio(song: SongEntity): List<SongEntity> = ContentFilter.songs(inner.radio(song).also { sent(song, it) }, prefs())

    private companion object {
        const val KEEP_MS = 6 * 3600_000L
    }
}
