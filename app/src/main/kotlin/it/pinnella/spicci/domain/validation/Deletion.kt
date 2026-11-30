package it.pinnella.spicci.domain.validation

import it.pinnella.spicci.domain.model.Expense

/** An item of the lists the user manages: what F8 and F18 allow to delete. */
sealed interface ListItem {
    val id: Long

    data class Category(override val id: Long) : ListItem

    data class Subcategory(override val id: Long) : ListItem

    data class PaymentMethod(override val id: Long) : ListItem
}

/**
 * True when [this] expense refers to [item]. An expense of a subcategory is also an expense of its
 * category, so a category is used by the expenses of its subcategories too.
 */
fun Expense.uses(item: ListItem): Boolean = when (item) {
    is ListItem.Category -> categoryId == item.id
    is ListItem.Subcategory -> subcategoryId == item.id
    is ListItem.PaymentMethod -> paymentMethodId == item.id
}

/**
 * F8, F18 (docs/SPEC.md, "Gestione di categorie e metodi"): an item can be deleted only when it has
 * no expenses. [storedExpenses] counts the expenses in the database; [waitingForUndo] is the
 * expense just deleted while its "Annulla" is still offered, which counts as an expense: deleting
 * the item would make the undo fail. Null when no undo is waiting.
 */
fun canDeleteItem(item: ListItem, storedExpenses: Int, waitingForUndo: Expense?): Boolean =
    storedExpenses == 0 && waitingForUndo?.uses(item) != true
