package it.pinnella.spicci.ui.home

/**
 * Second line of a Home row (mockup home.html): subcategory and payment method, the ones the
 * expense has, in this order; the note only when it has neither. Empty: the row has one line.
 */
fun expenseDetailParts(subcategoryName: String?, paymentMethodName: String?, note: String?): List<String> =
    listOfNotNull(subcategoryName, paymentMethodName)
        .ifEmpty { listOfNotNull(note?.takeIf { it.isNotBlank() }) }
