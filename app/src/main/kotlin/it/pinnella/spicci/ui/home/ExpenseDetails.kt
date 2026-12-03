package it.pinnella.spicci.ui.home

/**
 * Second line of a Home row (mockup home.html): subcategory and payment method, the ones the
 * expense has, in this order. Empty: the row has no second line. The note has its own third line
 * ([expenseNote], F20), whatever the expense has besides it.
 */
fun expenseDetailParts(subcategoryName: String?, paymentMethodName: String?): List<String> =
    listOfNotNull(subcategoryName, paymentMethodName)

/** The note of an expense as shown on a row: null when it is missing or blank. */
fun expenseNote(note: String?): String? = note?.trim()?.takeIf { it.isNotEmpty() }
