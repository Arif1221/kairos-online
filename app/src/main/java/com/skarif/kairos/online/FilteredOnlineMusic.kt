package com.skarif.kairos.online

import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.ContentPrefs
import com.skarif.kairos.data.db.SongEntity

/**
 * What the browsing screens see of an [OnlineMusic]: the same source with "Hide explicit / video songs /
 * non-musical" applied to what it returns. Everything else (streaming, downloads, matching a local song with
 * [findSong]) goes straight to [inner], so a setting can never stop a song that is already queued or an
 * imported playlist from matching.
 */
class FilteredOnlineMusic(private val inner: OnlineMusic, private val prefs: () -> ContentPrefs) : OnlineMusic by inner {
    override suspend fun search(query: String, kind: OnlineKind, after: OnlinePage?): OnlinePage {
        val page = inner.search(query, kind, after)
        val p = prefs()
        return if (p.any) page.withItems(ContentFilter.items(page.items, p, kind)) else page
    }

    override suspend fun collection(id: String): OnlineCollection = ContentFilter.collection(inner.collection(id), prefs())

    override suspend fun artist(id: String, name: String): OnlineArtist = ContentFilter.artist(inner.artist(id, name), prefs())

    override suspend fun radio(song: SongEntity): List<SongEntity> = ContentFilter.songs(inner.radio(song), prefs())
}
