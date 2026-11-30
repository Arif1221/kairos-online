package com.skarif.kairos.data

/**
 * The rules and the wording of a scrobble (a "listen" sent to ListenBrainz). No Android, no network,
 * so it is tested. See [Scrobbler] for the sending.
 */
object ScrobbleRule {
    /** Shorter songs are never sent: the service asks for at least 30 s. */
    const val MIN_SONG_MS = 30_000L
    /** Half the song, or four minutes, whichever comes first (the usual rule, and what the service documents). */
    const val MAX_NEEDED_MS = 4 * 60_000L
    /** "Now playing" waits this long, so skipping through songs does not announce every one. */
    const val NOW_PLAYING_AFTER_MS = 5_000L

    /** True once [listenedMs] is enough to count [durationMs] as listened. */
    fun due(listenedMs: Long, durationMs: Long): Boolean {
        if (durationMs < MIN_SONG_MS) return false
        return listenedMs >= minOf(durationMs / 2, MAX_NEEDED_MS)
    }

    fun nowPlayingDue(listenedMs: Long, durationMs: Long): Boolean =
        durationMs >= MIN_SONG_MS && listenedMs >= NOW_PLAYING_AFTER_MS
}

object ScrobbleJson {
    /** Streamed songs carry the channel name: "Daft Punk - Topic" is the artist Daft Punk. */
    fun cleanArtist(artist: String): String = artist.trim().removeSuffix("- Topic").trim().ifEmpty { artist.trim() }

    /** Online songs with no real album are filed under "YouTube"; that is not a release. */
    fun cleanAlbum(album: String): String = album.trim().let { if (it.equals("YouTube", true) || it.equals("<unknown>", true)) "" else it }

    /** One listen, as ListenBrainz wants it. [startedAtSec] null means a "now playing" entry, which has no time. */
    fun listen(startedAtSec: Long?, artist: String, title: String, album: String, durationMs: Long, version: String): String {
        val a = cleanArtist(artist)
        val r = cleanAlbum(album)
        val sb = StringBuilder("{")
        if (startedAtSec != null) sb.append("\"listened_at\":").append(startedAtSec).append(',')
        sb.append("\"track_metadata\":{")
            .append("\"artist_name\":").append(quote(a)).append(',')
            .append("\"track_name\":").append(quote(title.trim()))
        if (r.isNotEmpty()) sb.append(",\"release_name\":").append(quote(r))
        sb.append(",\"additional_info\":{\"media_player\":\"Kairos\",\"submission_client\":\"Kairos\",")
            .append("\"submission_client_version\":").append(quote(version))
        if (durationMs > 0) sb.append(",\"duration_ms\":").append(durationMs)
        sb.append("}}}")
        return sb.toString()
    }

    /** [type] is "single", "playing_now" or "import" (a batch of older listens). */
    fun payload(type: String, listens: List<String>): String =
        "{\"listen_type\":${quote(type)},\"payload\":[${listens.joinToString(",")}]}"

    fun quote(s: String): String {
        val sb = StringBuilder("\"")
        for (ch in s) when {
            ch == '"' -> sb.append("\\\"")
            ch == '\\' -> sb.append("\\\\")
            ch == '\n' -> sb.append("\\n")
            ch == '\r' -> sb.append("\\r")
            ch == '\t' -> sb.append("\\t")
            ch < ' ' -> sb.append("\\u%04x".format(ch.code))
            else -> sb.append(ch)
        }
        return sb.append('"').toString()
    }
}
