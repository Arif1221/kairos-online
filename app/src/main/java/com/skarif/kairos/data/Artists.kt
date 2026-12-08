package com.skarif.kairos.data

/**
 * Splits an artist tag into the individual artists, so "Akon feat. Eminem" counts for both.
 * Splits on , ; / & and the usual "feat." forms, also in brackets.
 */
private val SEPARATORS = Regex(
    """\s*(?:[,;/]|\s&\s|[\s(\[]+(?:feat\.?|ft\.?|featuring|with|x|vs\.?)\s+)\s*""",
    RegexOption.IGNORE_CASE,
)

/** shortcut: bands whose own name has a separator in it, only the best known; add one when it's missed. */
private val ONE_NAME = Regex(
    """\b(?:AC/DC|Tyler, The Creator|Earth, Wind & Fire|Simon & Garfunkel|Blood, Sweat & Tears|Emerson, Lake & Palmer|""" +
        """Crosby, Stills & Nash|Crosby, Stills, Nash & Young|Mumford & Sons|Hall & Oates|Daryl Hall & John Oates|""" +
        """Kool & The Gang|Bob Marley & The Wailers|Tom Petty & The Heartbreakers|Peter, Paul & Mary)\b""",
    RegexOption.IGNORE_CASE,
)

fun splitArtists(raw: String): List<String> {
    // Each such name is swapped for one character while the rest is split.
    val kept = if (raw.none { it in "/,&" }) emptyList() else ONE_NAME.findAll(raw).map { it.value }.toList()
    var n = 0
    val text = if (kept.isEmpty()) raw else ONE_NAME.replace(raw) { "${'\uE000' + n++}" }
    val parts = text.split(SEPARATORS).map { p ->
        // "(feat. B)" leaves a lone bracket behind; a name's own pair, as in "(G)I-DLE", stays.
        val t = p.trim()
        val name = if (t.count { it in "([" } == t.count { it in ")]" }) t else t.trim('(', ')', '[', ']').trim()
        kept.foldIndexed(name) { i, s, whole -> s.replace("${'\uE000' + i}", whole) }
    }.filter { it.isNotEmpty() }
    return parts.distinctBy { it.lowercase() }.ifEmpty { listOf(raw.trim()) }
}
