package com.skarif.kairos.online

import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.ContentPrefs
import com.skarif.kairos.data.db.SongEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What the browsing screens see of an [OnlineMusic]: the same source with "Hide explicit / video songs /
 * non-musical" applied to what it returns. Everything else (streaming, downloads, matching a local song with
 * [findSong]) goes straight to [inner], so a setting can never stop a song that is already queued or an
 * imported playlist from matching.
 *
 * Searches also pass one gate here: the same first page asked again within hours comes from memory, and
 * lookups start with a small gap between them, never as a burst — bursts are what get a network
 * rate-limited by the service.
 */
class FilteredOnlineMusic(private val inner: OnlineMusic, private val prefs: () -> ContentPrefs) : OnlineMusic by inner {
    private val gate = Mutex()
    private var lastStart = 0L
    private val pages = HashMap<String, Pair<Long, OnlinePage>>()

    /** Start [block] at least [GAP_MS] after the previous lookup started; they may then run together. */
    private suspend fun <T> gated(block: suspend () -> T): T {
        gate.withLock {
            val wait = lastStart + GAP_MS - System.currentTimeMillis()
            if (wait > 0) delay(wait)
            lastStart = System.currentTimeMillis()
        }
        return block()
    }

    override suspend fun search(query: String, kind: OnlineKind, after: OnlinePage?): OnlinePage {
        val key = if (after == null) "$kind|${query.trim().lowercase()}" else null
        val page = key?.let { pages[it]?.takeIf { (at, _) -> System.currentTimeMillis() - at in 0..KEEP_MS }?.second }
            ?: gated { inner.search(query, kind, after) }.also { if (key != null && it.items.isNotEmpty()) pages[key] = System.currentTimeMillis() to it }
        val p = prefs()
        return if (p.any) page.withItems(ContentFilter.items(page.items, p, kind)) else page
    }

    override suspend fun collection(id: String): OnlineCollection = ContentFilter.collection(inner.collection(id), prefs())

    override suspend fun artist(id: String, name: String): OnlineArtist = ContentFilter.artist(inner.artist(id, name), prefs())

    override suspend fun radio(song: SongEntity): List<SongEntity> = ContentFilter.songs(gated { inner.radio(song) }, prefs())

    private companion object {
        const val GAP_MS = 300L
        const val KEEP_MS = 6 * 3600_000L
    }
}
