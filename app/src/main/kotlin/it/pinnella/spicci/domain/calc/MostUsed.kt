package it.pinnella.spicci.domain.calc

import java.time.LocalDate

/** How many days "most used" looks back, today included (docs/SPEC.md, "Più usate"). */
const val MOST_USED_DAYS: Long = 90

/** First day of the "most used" window: with today, 90 days in all. */
fun mostUsedWindowStart(today: LocalDate): LocalDate = today.minusDays(MOST_USED_DAYS - 1)

/**
 * Use of one category or subcategory. [recentCount] counts its expenses dated from
 * [mostUsedWindowStart] on; [lastCreatedAt] is the creation moment of its most recently entered
 * expense, at any date (null if never used).
 */
data class Usage(val recentCount: Int, val lastCreatedAt: Long?)

/**
 * F9: most used first. Order: expenses of the last 90 days (more first); on a tie, the most
 * recent use (the expense entered last); then the position; then the id, so the order is total.
 * Items missing from [usage] count as never used.
 */
fun <T> orderByUse(
    items: List<T>,
    usage: Map<Long, Usage>,
    id: (T) -> Long,
    position: (T) -> Int,
): List<T> {
    val unused = Usage(recentCount = 0, lastCreatedAt = null)
    return items.sortedWith(
        compareByDescending<T> { (usage[id(it)] ?: unused).recentCount }
            .thenByDescending { (usage[id(it)] ?: unused).lastCreatedAt ?: Long.MIN_VALUE }
            .thenBy(position)
            .thenBy(id),
    )
}
