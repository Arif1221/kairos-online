package com.skarif.kairos.online

/** A link the "import a playlist" screen understands. Pure, so it is tested. */
sealed interface PlaylistLink {
    /** [kind] is "playlist" or "album". */
    data class Spotify(val kind: String, val id: String) : PlaylistLink
    data class Deezer(val kind: String, val id: String) : PlaylistLink
    data class Apple(val kind: String, val url: String) : PlaylistLink
    data class YouTube(val listId: String) : PlaylistLink
    /** link.deezer.com/s/…, deezer.page.link/… and spotify.link/…: they lead to a normal link. */
    data class Short(val url: String) : PlaylistLink

    /** "Spotify playlist", for the screen. */
    val label: String get() = when (this) {
        is Spotify -> "Spotify $kind"
        is Deezer -> "Deezer $kind"
        is Apple -> "Apple Music $kind"
        is YouTube -> if (listId.startsWith("OLAK5uy_")) "YouTube Music album" else "YouTube Music playlist"
        is Short -> if ("deezer" in url) "Deezer link" else "Spotify link"
    }
}

object PlaylistLinks {
    private val DEEZER = Regex("""deezer\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?(playlist|album)/(\d+)""", RegexOption.IGNORE_CASE)
    private val DEEZER_SHORT = Regex("""https?://(?:link\.deezer\.com/s/|deezer\.page\.link/)[A-Za-z0-9]+""", RegexOption.IGNORE_CASE)
    private val YOUTUBE = Regex("""(?:youtube\.com|youtu\.be)/\S*?[?&]list=([A-Za-z0-9_-]{10,})""", RegexOption.IGNORE_CASE)
    private val APPLE = Regex("""music\.apple\.com/([a-z]{2})/(playlist|album)/(?:[^/\s?#]+/)?(pl\.[\w-]+|\d+)""", RegexOption.IGNORE_CASE)

    /** The first link in [text] that is a playlist or album of a supported service, or null. */
    fun parse(text: String): PlaylistLink? {
        val t = text.trim()
        SpotifyImport.parseLink(t)?.let { (kind, id) -> return PlaylistLink.Spotify(kind, id) }
        DEEZER.find(t)?.let { return PlaylistLink.Deezer(it.groupValues[1].lowercase(), it.groupValues[2]) }
        APPLE.find(t)?.let { m ->
            val (cc, kind, id) = m.destructured
            return PlaylistLink.Apple(kind.lowercase(), "https://music.apple.com/${cc.lowercase()}/${kind.lowercase()}/$id")
        }
        YOUTUBE.find(t)?.let { return PlaylistLink.YouTube(it.groupValues[1]) }
        (DEEZER_SHORT.find(t) ?: MusicLinks.SHORT_SPOTIFY.find(t))?.let { return PlaylistLink.Short(it.value) }
        return null
    }
}
