package com.skarif.kairos.online

/** What a shared or tapped music link points at. */
sealed interface MusicLink {
    /** One song. [id] is the service's own id; [country] matters only to Apple. */
    data class Song(val service: Service, val id: String, val country: String = "us") : MusicLink
    /** A playlist or album: YouTube's opens as a page, the others go through the importer. */
    data class Songs(val link: PlaylistLink) : MusicLink
    data class Artist(val url: String) : MusicLink
    data class Search(val query: String) : MusicLink
    /** A short share link: where it leads is known only after opening it. */
    data class Short(val url: String) : MusicLink

    enum class Service(val label: String) { YOUTUBE("YouTube"), SPOTIFY("Spotify"), DEEZER("Deezer"), APPLE("Apple Music") }
}

/** Pure, so it is tested. */
object MusicLinks {
    private const val I = """(?i)"""
    private val YT_SONG = Regex("""$I(?:youtu\.be/|youtube\.com/(?:shorts/|live/|embed/|watch\?(?:[^\s#]*&)?v=))([\w-]{11})(?![\w-])""")
    private val YT_ARTIST = Regex("""${I}https?://(?:www\.|m\.|music\.)?youtube\.com/(channel/UC[\w-]{22}|@[\w.-]+)""")
    private val YT_SEARCH = Regex("""${I}music\.youtube\.com/search\?(?:[^\s#]*&)?q=([^&\s#]+)""")
    private val SPOTIFY_SONG = Regex("""$I(?:open\.spotify\.com/(?:intl-[a-z]{2}(?:-[a-z]{2})?/)?(?:embed/)?track/|spotify:track:)([A-Za-z0-9]{22})""")
    private val SPOTIFY_SHORT = Regex("""${I}https?://(?:spotify\.link|spotify\.app\.link)/[\w-]+""")
    private val DEEZER_SONG = Regex("""${I}deezer\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?track/(\d+)""")
    private val APPLE_SONG = Regex("""${I}music\.apple\.com/([a-z]{2})/(?:album/[^\s?]*\?(?:[^\s#]*&)?i=(\d+)|song/(?:[^/\s?]+/)?(\d+))""")

    /** The first music link in [text], or null. A song inside a playlist link ("watch?v=…&list=…") is the song. */
    fun parse(text: String): MusicLink? {
        val t = text.trim()
        YT_SONG.find(t)?.let { return MusicLink.Song(MusicLink.Service.YOUTUBE, it.groupValues[1]) }
        SPOTIFY_SONG.find(t)?.let { return MusicLink.Song(MusicLink.Service.SPOTIFY, it.groupValues[1]) }
        DEEZER_SONG.find(t)?.let { return MusicLink.Song(MusicLink.Service.DEEZER, it.groupValues[1]) }
        APPLE_SONG.find(t)?.let { m -> return MusicLink.Song(MusicLink.Service.APPLE, m.groupValues[2].ifEmpty { m.groupValues[3] }, m.groupValues[1].lowercase()) }
        PlaylistLinks.parse(t)?.let { return if (it is PlaylistLink.Short) MusicLink.Short(it.url) else MusicLink.Songs(it) }
        YT_ARTIST.find(t)?.let { return MusicLink.Artist("https://www.youtube.com/" + it.groupValues[1]) }
        YT_SEARCH.find(t)?.let { return MusicLink.Search(java.net.URLDecoder.decode(it.groupValues[1], "UTF-8")) }
        return null
    }

    internal val SHORT_SPOTIFY get() = SPOTIFY_SHORT
}
