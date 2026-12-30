package com.skarif.kairos.data

/** An online lyrics service. The order the user keeps them in is the order they are asked. */
enum class LyricsProviderId(val label: String, val host: String, val note: String) {
    LRCLIB("LRCLIB", "lrclib.net", "Free and open. Synced and plain lyrics, timed by line"),
    NETEASE("NetEase Cloud Music", "music.163.com", "Many songs timed word by word. Best for Asian and popular songs"),
    KUGOU("Kugou", "lyrics.kugou.com", "Many songs timed word by word"),
    LYRICS_OVH("lyrics.ovh", "api.lyrics.ovh", "Plain text only. Needs an artist tag"),
    LRCRED("lrc.red", "lrc.red", "Free and open. Timed lyrics from the lrc.red catalogue"),
    YOUTUBE_MUSIC("YouTube Music", "music.youtube.com", "Plain text, licensed. Covers many songs the free services miss");

    companion object {
        /**
         * LRCLIB first, then the word-by-word sources, plain text last. All are on; each is asked
         * only until one has word timing, if that is wanted (see OnlineLyrics.ask).
         */
        val DEFAULT = listOf(LRCLIB, NETEASE, KUGOU, LRCRED, LYRICS_OVH, YOUTUBE_MUSIC)

        /** LRCLIB at the top, the others in the order they had. Where it is switched off it stays off. */
        fun lrclibFirst(list: List<LyricsProviderId>): List<LyricsProviderId> = list.sortedBy { it != LRCLIB }

        /** "NETEASE,LRCLIB" back to a list; unknown names are dropped, repeats are kept once, nothing stored is the default. */
        fun decode(stored: String?): List<LyricsProviderId> {
            if (stored == null) return DEFAULT
            return stored.split(',').mapNotNull { n -> entries.firstOrNull { it.name == n.trim() } }.distinct().ifEmpty { DEFAULT }
        }

        fun encode(list: List<LyricsProviderId>): String = list.distinct().joinToString(",") { it.name }
    }
}

/** How long a song with no online lyrics is left alone before it is looked up again. */
enum class MissRetry(val label: String, val ms: Long) {
    DAY("1 day", 24L * 60 * 60 * 1000),
    WEEK("1 week", 7L * 24 * 60 * 60 * 1000),
    MONTH("1 month", 30L * 24 * 60 * 60 * 1000),
    NEVER("Never", Long.MAX_VALUE),
}
