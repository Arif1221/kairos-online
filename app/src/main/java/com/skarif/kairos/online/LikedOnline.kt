package com.skarif.kairos.online

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/** The artists, albums and online playlists you liked, newest first. Kept as JSON on the phone, so the Library shows them offline. */
class LikedOnline(app: Context, name: String = "liked_online") {
    private val prefs = app.getSharedPreferences(name, Context.MODE_PRIVATE)
    private fun load(key: String): List<OnlineItem> = runCatching {
        val arr = JSONArray(prefs.getString(key, "[]"))
        (0 until arr.length()).mapNotNull { itemFromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private val _artists = MutableStateFlow(load("artists").filterIsInstance<OnlineItem.Artist>())
    val artists: StateFlow<List<OnlineItem.Artist>> = _artists.asStateFlow()
    private val _collections = MutableStateFlow(load("collections").filterIsInstance<OnlineItem.Collection>())
    val collections: StateFlow<List<OnlineItem.Collection>> = _collections.asStateFlow()

    fun setArtists(l: List<OnlineItem.Artist>) { if (l != _artists.value) { _artists.value = l; save("artists", l) } }
    fun setCollections(l: List<OnlineItem.Collection>) { if (l != _collections.value) { _collections.value = l; save("collections", l) } }
    private fun save(key: String, l: List<OnlineItem>) = prefs.edit().putString(key, JSONArray().apply { l.forEach { put(it.toJson()) } }.toString()).apply()

    /** All of it as the PC knows it too. What has no name of its own on YouTube (an artist found only by name) stays here. */
    fun keeps(): List<Kept> = (_artists.value.mapNotNull { a -> keyOf(a.id)?.let { Kept("artist", it, a.name, null, a.art) } } +
        _collections.value.mapNotNull { c -> keyOf(c.id)?.let { Kept(if (c.isAlbum) "album" else "playlist", it, c.title, c.owner, c.art) } }).distinctBy { it.id }

    /** Makes it what [wanted] says; gives how many are new here. */
    fun take(wanted: List<Kept>): Int {
        val art = _artists.value.associateBy { keyOf(it.id) }; val col = _collections.value.associateBy { keyOf(it.id) }
        setArtists(weave(_artists.value, wanted.filter { it.kind == "artist" }.map { art[it.id] ?: OnlineItem.Artist("https://www.youtube.com/channel/${it.id}", it.title, it.art, null) }) { keyOf(it.id) == null })
        setCollections(weave(_collections.value, wanted.filter { it.kind != "artist" }.map { col[it.id] ?: OnlineItem.Collection("https://www.youtube.com/playlist?list=${it.id}", it.title, it.sub, it.art, it.kind == "album", 0) }) { keyOf(it.id) == null })
        return wanted.count { it.id !in art && it.id !in col }
    }

    companion object {
        private val CHANNEL = Regex("/channel/(UC[A-Za-z0-9_-]{10,60})")
        private val LIST = Regex("[?&]list=([A-Za-z0-9_-]{2,80})")
        /** What YouTube calls the artist or list behind an address, whichever of its sites that is on. */
        fun keyOf(url: String): String? = (CHANNEL.find(url) ?: LIST.find(url))?.groupValues?.get(1)
        fun same(a: String, b: String): Boolean = a == b || keyOf(a).let { it != null && it == keyOf(b) }
    }
}
