package it.pinnella.spicci.domain.calc

/**
 * F7, F18: the list after moving the item at [from] to [to]; the others close the gap. Out of range
 * or same index: the list unchanged. Used by the drag handle and by "Sposta su" / "Sposta giù".
 */
fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from == to || from !in indices || to !in indices) return this
    val result = toMutableList()
    result.add(to, result.removeAt(from))
    return result
}

/**
 * The positions to store for an active list in its new order: 0, 1, 2… with no gaps and no
 * repeats. Archived items are not in [orderedIds] and keep their old position.
 */
fun positionsFor(orderedIds: List<Long>): Map<Long, Int> {
    require(orderedIds.toSet().size == orderedIds.size) { "Repeated id in $orderedIds" }
    return orderedIds.withIndex().associate { (index, id) -> id to index }
}
