package com.skarif.kairos.data

import java.util.Locale
/** The tiles at the top of Library (online build). [id] is what is stored, so never rename one. */
enum class LibraryCard(val id: String, val label: String, val blurb: String) {
    FAVOURITES("favourites", "Favourites", "Songs you hearted"),
    PLAYLISTS("playlists", "Playlists", "Your playlists"),
    LIKED_ARTISTS("liked_artists", "Liked artists", "Artists you liked online"),
    LIKED_ALBUMS("liked_albums", "Liked albums", "Albums and playlists you liked online"),
    DOWNLOADS("downloads", "Downloads", "Songs saved for offline"),
    RECENT("recent", "Recently played", "What you played lately"),
    FOLDERS("folders", "Music folders", "Where Kairos looks for music, and adding a folder"),
}

object LibraryCards {
    /** Only ids that still exist: a backup from another version may name a tile this one lacks. */
    fun sanitize(ids: Collection<String>): Set<String> {
        val known = LibraryCard.entries.mapTo(HashSet()) { it.id }
        return ids.filterTo(HashSet()) { it in known }
    }

    fun isShown(hidden: Set<String>, card: LibraryCard) = card.id !in hidden

    fun withShown(hidden: Set<String>, card: LibraryCard, shown: Boolean): Set<String> =
        if (shown) hidden - card.id else hidden + card.id
}

/** Countries offered for "Default content country". An empty code means the phone's own region. */
object ContentCountries {
    val common: List<String> = listOf("IN", "US", "GB", "CA", "AU", "DE", "FR", "ES", "IT", "BR", "MX", "JP", "KR", "ID", "NG", "ZA", "AE", "PH")

    /** "IN" or "in" → "IN"; anything that is not two letters → "" (the phone's region). */
    fun normalise(code: String?): String = code?.trim()?.uppercase()?.takeIf { it.length == 2 && it.all { c -> c in 'A'..'Z' } } ?: ""

    fun name(code: String): String = if (code.isEmpty()) "Phone's region" else Locale("", code).getDisplayCountry(Locale.ENGLISH).ifBlank { code }
}
