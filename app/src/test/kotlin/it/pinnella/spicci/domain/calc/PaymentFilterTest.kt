package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentFilterTest {
    private val methods = listOf(
        PaymentMethod(1, "Contanti", PaymentMethodType.Cash, 0, archived = false),
        PaymentMethod(2, "Monete", PaymentMethodType.Cash, 0, archived = true),
        PaymentMethod(3, "Pagamento elettronico", PaymentMethodType.ElectronicGeneric, 1, archived = false),
        PaymentMethod(4, "Carta", PaymentMethodType.Electronic, 2, archived = false),
        PaymentMethod(5, "Buoni pasto", PaymentMethodType.Electronic, 2, archived = true),
    )

    @Test
    fun allMeansNoFilter() = assertNull(methodIdsFor(PaymentFilter.All, methods))

    @Test
    fun aGroupIncludesItsArchivedMethodsAndTheGenericOne() {
        assertEquals(setOf(1L, 2L), methodIdsFor(PaymentFilter.Group(PaymentGroup.Cash), methods))
        assertEquals(setOf(3L, 4L, 5L), methodIdsFor(PaymentFilter.Group(PaymentGroup.Electronic), methods))
    }

    @Test
    fun aMethodIsOnlyItself() {
        assertEquals(setOf(3L), methodIdsFor(PaymentFilter.Method(3), methods))
    }

    @Test
    fun theKeyBringsEveryFilterBack() {
        val filters = PaymentGroup.entries.map { PaymentFilter.Group(it) } + PaymentFilter.Method(42) + PaymentFilter.All
        filters.forEach { assertEquals(it, PaymentFilter.fromKey(PaymentFilter.toKey(it))) }
        assertNull(PaymentFilter.toKey(PaymentFilter.All))
        listOf("", "method:", "method:x", "42", "Altro").forEach { assertEquals(it, PaymentFilter.All, PaymentFilter.fromKey(it)) }
    }

    @Test
    fun aMethodBelongsToItsGroupAndAMissingOneToNone() {
        assertNull(filterGroup(PaymentFilter.All, methods))
        assertEquals(PaymentGroup.Cash, filterGroup(PaymentFilter.Group(PaymentGroup.Cash), methods))
        assertEquals(PaymentGroup.Electronic, filterGroup(PaymentFilter.Method(5), methods))
        assertNull(filterGroup(PaymentFilter.Method(99), methods))
    }

    @Test
    fun theChoicesPutArchivedMethodsAfterTheActiveOnesAndTheGenericLast() {
        assertEquals(listOf(4L, 5L, 3L), filterChoices(PaymentGroup.Electronic, methods).map { it.id })
        assertEquals(listOf(1L, 2L), filterChoices(PaymentGroup.Cash, methods).map { it.id })
    }

    @Test
    fun aGroupWithOneMethodHasNothingToNarrow() {
        assertEquals(emptyList<PaymentMethod>(), filterChoices(PaymentGroup.Cash, methods.drop(1)))
        assertEquals(emptyList<PaymentMethod>(), filterChoices(PaymentGroup.Cash, emptyList()))
    }

    @Test
    fun aGroupWithoutMethodsLetsNothingThrough() {
        assertEquals(emptySet<Long>(), methodIdsFor(PaymentFilter.Group(PaymentGroup.Cash), methods.drop(2)))
    }
}
