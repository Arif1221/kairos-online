package com.skarif.kairos.ui

/** What the record shelf at the top of Home can show. */
enum class ShelfTab(val title: String) { PICKED("Picked for you"), LAST("Played last"), EXPLORE("Explore") }

/** The choices there are something for. Without picks Explore leads, under its own name; "Picked for you" only stands empty when nothing else is there. */
fun shelfTabs(picked: Boolean, finding: Boolean, last: Boolean, explore: Boolean): List<ShelfTab> =
    listOfNotNull(ShelfTab.PICKED.takeIf { picked || finding || !explore }, ShelfTab.LAST.takeIf { last }, ShelfTab.EXPLORE.takeIf { explore })

fun shownTab(want: ShelfTab, tabs: List<ShelfTab>): ShelfTab = want.takeIf { it in tabs } ?: tabs.firstOrNull { it != ShelfTab.LAST } ?: tabs.first()

/** Where the button beside the heading leads: to Explore, and from there back to the picks. Null when that list isn't there. */
fun besideTab(on: ShelfTab, tabs: List<ShelfTab>): ShelfTab? = (if (on == ShelfTab.EXPLORE) ShelfTab.PICKED else ShelfTab.EXPLORE).takeIf { it in tabs }

/**
 * Which record each list was left at, so going from one to another and back returns to it. A list made anew starts
 * at its first record. [kept]: when it was made and the place, for each [ShelfTab] (saved with the page as it is).
 */
class ShelfPlaces(private val kept: LongArray) {
    fun of(tab: ShelfTab, madeAt: Long): Int = if (kept[tab.ordinal * 2] == madeAt) kept[tab.ordinal * 2 + 1].toInt() else 0
    fun keep(tab: ShelfTab, madeAt: Long, at: Int) { kept[tab.ordinal * 2] = madeAt; kept[tab.ordinal * 2 + 1] = at.toLong() }
}
