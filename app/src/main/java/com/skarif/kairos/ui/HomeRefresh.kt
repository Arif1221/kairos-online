package com.skarif.kairos.ui

/*
 * What a refresh of Home may change. Every shelf is a lookup of its own, and on a weak connection some of them fail:
 * those shelves stay as they were until the next refresh.
 */

/** A shelf's place on Home. "More from" one artist takes the place of "More from" another, whose key differs. */
private fun place(key: String) = key.substringBefore(':')

private val PLACES = listOf("picks", "more", "artists", "lists", "new", "charts")

/** Home after a refresh that [got] these shelves and couldn't get the ones in [missing] (their places): of those, the [old] stay. */
internal fun keepShelves(old: List<Shelf>, got: List<Shelf>, missing: Set<String>): List<Shelf> =
    PLACES.flatMap { p -> got.filter { place(it.key) == p }.ifEmpty { if (p in missing) old.filter { place(it.key) == p } else emptyList() } }

internal const val HOME_HOUR_MS = 3600_000L

/** Is it time to build Home again? [at]: the last try, [newPart]: another part of the day began since. */
internal fun homeIsDue(now: Long, at: Long, newPart: Boolean): Boolean = now - at !in 0..HOME_HOUR_MS || newPart
