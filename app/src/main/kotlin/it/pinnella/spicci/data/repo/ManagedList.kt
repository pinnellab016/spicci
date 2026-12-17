package it.pinnella.spicci.data.repo

import it.pinnella.spicci.domain.calc.positionsFor
import it.pinnella.spicci.domain.validation.isNameAvailable

/** Outcome of a change to a category, subcategory or payment method (F7, F8, F18). */
enum class ItemChange {
    Done,

    /** Another active item of the same list already has this name (case and outer spaces ignored). */
    NameTaken,

    /** Delete refused: the item has expenses, or an expense waiting for "Annulla" uses it. */
    HasExpenses,

    /** The generic electronic payment method (F25) cannot be changed by the user. */
    Fixed,

    /** The item is no longer there. */
    NotFound,
}

/** One row of a managed list, as the shared rules see it. */
internal data class ListRow(val id: Long, val name: String, val position: Int, val archived: Boolean)

/**
 * The rules shared by the three lists the user manages: categories, the subcategories of one
 * category, payment methods. Every function must run inside the caller's write transaction, so the
 * name checks see the same data the write changes.
 *
 * Positions: the active items of a list are always numbered 0, 1, 2… in their order, with no gaps
 * and no repeats (after reorder, archive, restore and delete). Archived items keep the position they
 * had, which nothing reads.
 */
internal class ManagedList(
    /** The active items of this list, by position. */
    private val activeInOrder: suspend () -> List<ListRow>,
    private val setName: suspend (id: Long, name: String) -> Unit,
    private val setArchived: suspend (id: Long, archived: Boolean, position: Int) -> Unit,
    private val setPosition: suspend (id: Long, position: Int) -> Unit,
) {
    /** Position for an item added at the end of the active list (after the last one, even with gaps from old data). */
    suspend fun nextPosition(): Int = activeInOrder().maxOfOrNull { it.position + 1 } ?: 0

    /** True when [name] is free among the active items, [except] the one being renamed. */
    suspend fun isFree(name: String, except: Long? = null): Boolean =
        isNameAvailable(name, activeInOrder().filter { it.id != except }.map { it.name })

    /**
     * Stores [name] trimmed. An active item must not take the name of another active one; an
     * archived item may take any name (uniqueness is among the active ones only), but then cannot
     * be restored until renamed (docs/SPEC.md, "Nomi unici").
     */
    suspend fun rename(row: ListRow, name: String): ItemChange {
        require(name.isNotBlank()) { "Blank name" }
        if (!row.archived && !isFree(name, except = row.id)) return ItemChange.NameTaken
        setName(row.id, name.trim())
        return ItemChange.Done
    }

    /** Takes the item out of the active list; the others close the gap. Archiving twice is harmless. */
    suspend fun archive(row: ListRow): ItemChange {
        if (row.archived) return ItemChange.Done
        setArchived(row.id, true, row.position)
        renumber()
        return ItemChange.Done
    }

    /** Puts the item back at the end of the active list, unless an active item has its name. */
    suspend fun restore(row: ListRow): ItemChange {
        if (!row.archived) return ItemChange.Done
        if (!isFree(row.name)) return ItemChange.NameTaken
        setArchived(row.id, false, nextPosition())
        return ItemChange.Done
    }

    /** After a delete: the others close the gap. */
    suspend fun renumber() {
        val active = activeInOrder()
        write(active, active.map { it.id })
    }

    /**
     * Stores [orderedIds] as the new order of the active list. Returns false and changes nothing if
     * they are not exactly the active items (the list changed meanwhile).
     */
    suspend fun reorder(orderedIds: List<Long>): Boolean {
        val active = activeInOrder()
        if (orderedIds.size != active.size || orderedIds.toSet() != active.map { it.id }.toSet()) return false
        write(active, orderedIds)
        return true
    }

    private suspend fun write(active: List<ListRow>, orderedIds: List<Long>) {
        val current = active.associate { it.id to it.position }
        positionsFor(orderedIds).forEach { (id, position) ->
            if (current[id] != position) setPosition(id, position)
        }
    }
}
