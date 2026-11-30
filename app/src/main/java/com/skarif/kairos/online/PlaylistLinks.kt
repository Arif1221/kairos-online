package com.skarif.kairos.online

/** A link the "import a playlist" screen understands. Pure, so it is tested. */
sealed interface PlaylistLink {
    /** [kind] is "playlist" or "album". */
    data class Spotify(val kind: String, val id: String) : PlaylistLink
    data class Deezer(val kind: String, val id: String) : PlaylistLink
    /** link.deezer.com/s/… and deezer.page.link/…: they redirect to a normal Deezer link. */
    data class DeezerShort(val url: String) : PlaylistLink
    data class YouTube(val listId: String) : PlaylistLink
    /** Recognised so the screen can say so, but not supported yet. */
    data object AppleMusic : PlaylistLink
}

object PlaylistLinks {
    private val DEEZER = Regex("""deezer\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?(playlist|album)/(\d+)""", RegexOption.IGNORE_CASE)
    private val DEEZER_SHORT = Regex("""https?://(?:link\.deezer\.com/s/|deezer\.page\.link/)[A-Za-z0-9]+""", RegexOption.IGNORE_CASE)
    private val YOUTUBE = Regex("""(?:youtube\.com|youtu\.be)/\S*?[?&]list=([A-Za-z0-9_-]{10,})""", RegexOption.IGNORE_CASE)
    private val APPLE = Regex("""music\.apple\.com/""", RegexOption.IGNORE_CASE)

    /** The first link in [text] that is a playlist or album of a supported service, or null. */
    fun parse(text: String): PlaylistLink? {
        val t = text.trim()
        SpotifyImport.parseLink(t)?.let { (kind, id) -> return PlaylistLink.Spotify(kind, id) }
        DEEZER.find(t)?.let { return PlaylistLink.Deezer(it.groupValues[1].lowercase(), it.groupValues[2]) }
        DEEZER_SHORT.find(t)?.let { return PlaylistLink.DeezerShort(it.value) }
        YOUTUBE.find(t)?.let { return PlaylistLink.YouTube(it.groupValues[1]) }
        if (APPLE.containsMatchIn(t)) return PlaylistLink.AppleMusic
        return null
    }
}
