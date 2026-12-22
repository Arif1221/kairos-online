package com.skarif.kairos.online

/**
 * Song lists that aren't links: a CSV from an export site (Exportify, TuneMyMusic, Soundiiz and the
 * like), an .m3u playlist, or plain text with one "Artist - Title" on each line.
 */
object ListImport {
    fun parse(text: String): List<SpotifyImport.Track> {
        val t = text.removePrefix("\uFEFF")
        val lines = t.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        if (lines.first().startsWith("#EXTM3U", true) || lines.any { it.startsWith("#EXTINF", true) }) return m3u(lines)
        return csv(t) ?: lines.mapNotNull(::line)
    }

    /** True when pasted text looks like a list of songs rather than a link or a stray word. */
    fun looksLikeList(text: String): Boolean = text.trim().lines().count { it.isNotBlank() } >= 2 && parse(text).size >= 2

    private val DASH = Regex("""\s+[-\u2013\u2014]\s+""")
    private val NUMBER = Regex("""^\d{1,4}[.)]\s+""")

    /** "3. Ed Sheeran - Perfect". Without a dash the whole line is the title. */
    private fun line(raw: String): SpotifyImport.Track? {
        val s = raw.replace(NUMBER, "").trim()
        if (s.isEmpty() || s.startsWith("#") || s.startsWith("http", true)) return null
        val parts = s.split(DASH, limit = 2)
        return if (parts.size == 2) SpotifyImport.Track(parts[1].trim(), parts[0].trim(), 0) else SpotifyImport.Track(s, "", 0)
    }

    private fun m3u(lines: List<String>): List<SpotifyImport.Track> {
        val out = ArrayList<SpotifyImport.Track>()
        var info: SpotifyImport.Track? = null
        for (l in lines) {
            if (l.startsWith("#EXTINF", true)) {
                val seconds = l.substringAfter(':').substringBefore(',').trim().substringBefore(' ').toDoubleOrNull() ?: 0.0
                info = line(l.substringAfter(',', ""))?.copy(durationMs = (seconds.coerceAtLeast(0.0) * 1000).toLong())
            } else if (!l.startsWith("#")) {
                (info ?: line(l.replace('\\', '/').substringAfterLast('/').substringBeforeLast('.')))?.let { out += it }
                info = null
            }
        }
        return out
    }

    private val TITLE = listOf("track name", "track title", "song name", "song title", "title", "track", "song", "name")
    private val ARTIST = listOf("artist name(s)", "artist name", "artist names", "artists", "artist", "track artist", "performer")
    private val LENGTH = listOf("track duration (ms)", "duration (ms)", "duration_ms", "duration ms")

    /** Null when the first row names no title column: then it isn't a CSV this knows. */
    private fun csv(text: String): List<SpotifyImport.Track>? {
        val first = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return null
        val sep = charArrayOf(',', ';', '\t').maxByOrNull { c -> first.count { it == c } }!!
        if (first.none { it == sep }) return null
        val rows = rows(text, sep)
        val head = rows.firstOrNull()?.map { it.trim().lowercase() } ?: return null
        fun column(names: List<String>) = names.firstNotNullOfOrNull { n -> head.indexOf(n).takeIf { it >= 0 } }
        val title = column(TITLE) ?: return null
        val artist = column(ARTIST) ?: return null
        val length = column(LENGTH)
        return rows.drop(1).mapNotNull { r ->
            val name = r.getOrNull(title)?.trim().orEmpty()
            if (name.isEmpty()) null
            else SpotifyImport.Track(name, r.getOrNull(artist)?.trim().orEmpty().replace(";", ", "), length?.let { r.getOrNull(it)?.trim()?.toLongOrNull() } ?: 0)
        }
    }

    /** Rows of a CSV: quoted cells may hold the separator, line breaks and "" for a quote. */
    private fun rows(text: String, sep: Char): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        fun endCell() { row.add(cell.toString()); cell.setLength(0) }
        fun endRow() { endCell(); if (row.any { it.isNotBlank() }) rows.add(row); row = ArrayList() }
        while (i < text.length) {
            val ch = text[i]
            when {
                quoted && ch == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                ch == '"' && (quoted || cell.isBlank()) -> quoted = !quoted
                !quoted && ch == sep -> endCell()
                !quoted && ch == '\n' -> endRow()
                !quoted && ch == '\r' -> {}
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}
