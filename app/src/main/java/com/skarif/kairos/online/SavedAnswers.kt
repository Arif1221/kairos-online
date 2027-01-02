package com.skarif.kairos.online

import com.skarif.kairos.data.db.SongEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * [real], with its answers kept on the phone: what was asked before isn't asked again after the app was closed, and while the source
 * refuses the network (or there is none) the last answer is shown, however old. Radios and songs' addresses aren't kept.
 */
class SavedAnswers(
    private val real: OnlineMusic, private val folder: File, private val now: () -> Long = System::currentTimeMillis,
    /** An old answer is shown to you, as a new one couldn't be had: when it is from. */
    private val onOld: (Long) -> Unit = {},
) : OnlineMusic by real {
    private var country = ""
    override fun setContentCountry(code: String) { country = code; real.setContentCountry(code) }

    /** In place of the source's own way to the next page, which doesn't outlive the app. */
    private class More(val query: String, val kind: OnlineKind, val had: Set<String>)

    override suspend fun search(query: String, kind: OnlineKind, after: OnlinePage?): OnlinePage {
        val more = after?.cursor as? More
        if (more != null) {
            val page = real.search(more.query, more.kind)
            val fresh = page.items.filter { it.key !in more.had }
            return if (fresh.isEmpty() && page.hasMore) real.search(more.query, more.kind, page) else page.withItems(fresh)
        }
        if (after != null) return real.search(query, kind, after)
        return answer("s $kind ${query.trim().lowercase()}", DAY_MS, {
            put("items", JSONArray(it.items.map { i -> i.toJson() })).put("more", it.hasMore)
        }, {
            val items = getJSONArray("items").let { a -> (0 until a.length()).mapNotNull { i -> itemFromJson(a.getJSONObject(i)) } }
            OnlinePage(items, if (optBoolean("more")) More(query, kind, items.mapTo(HashSet()) { it.key }) else null)
        }, { it.items.isNotEmpty() }) { real.search(query, kind) }
    }

    override suspend fun collection(id: String): OnlineCollection = answer("c $id", WEEK_MS, {
        put("title", it.title).put("owner", it.owner).put("art", it.art).put("album", it.isAlbum).put("songs", songs(it.songs))
    }, { OnlineCollection(getString("title"), text("owner"), text("art"), optBoolean("album"), songs(getJSONArray("songs"))) }, { it.songs.isNotEmpty() }) { real.collection(id) }

    override suspend fun artist(id: String, name: String): OnlineArtist = answer("a $id $name", WEEK_MS, {
        put("name", it.name).put("art", it.art).put("songs", songs(it.songs)).put("lists", JSONArray(it.collections.map { c -> c.toJson() }))
    }, {
        val lists = getJSONArray("lists").let { a -> (0 until a.length()).mapNotNull { i -> itemFromJson(a.getJSONObject(i)) as? OnlineItem.Collection } }
        OnlineArtist(getString("name"), text("art"), songs(getJSONArray("songs")), lists)
    }, { it.songs.isNotEmpty() }) { real.artist(id, name) }

    private fun songs(l: List<SongEntity>) = JSONArray(l.map { OnlineItem.Track(it).toJson() })
    private fun songs(a: JSONArray) = (0 until a.length()).mapNotNull { (itemFromJson(a.getJSONObject(it)) as? OnlineItem.Track)?.song }
    private fun JSONObject.text(k: String) = optString(k).takeIf { it.isNotEmpty() && it != "null" }

    private suspend fun <T : Any> answer(key: String, ttl: Long, write: JSONObject.(T) -> JSONObject, read: JSONObject.() -> T, worth: (T) -> Boolean, ask: suspend () -> T): T = withContext(Dispatchers.IO) {
        val file = File(folder, sha("$country $key"))
        // A damaged file is as good as none.
        val kept = runCatching { JSONObject(file.readText()).let { o -> o.getLong("at") to o.getJSONObject("v").read() } }.getOrNull()
        if (kept != null && now() - kept.first in 0 until ttl) return@withContext kept.second
        try {
            ask().also { if (worth(it)) keep(file, JSONObject().put("at", now()).put("v", JSONObject().write(it))) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (youtubePace.current.let { it == null || it.asked || it.urgency == Urgency.NOW }) kept?.let { onOld(it.first) }
            kept?.second ?: throw e
        }
    }

    private fun keep(file: File, o: JSONObject) {
        runCatching {
            folder.mkdirs()
            val part = File(folder, "${file.name}.part").apply { writeText(o.toString()) }
            if (!part.renameTo(file)) part.delete()
            val all = folder.listFiles().orEmpty()
            if (all.size > MOST) all.sortedBy { it.lastModified() }.take(all.size - MOST + 50).forEach { it.delete() }
        }
    }
    private fun sha(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val DAY_MS = 24 * 3600_000L
        const val WEEK_MS = 7 * DAY_MS
        const val MOST = 400 // files, about 10 KB each
    }
}
