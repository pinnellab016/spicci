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
    fun aGroupWithoutMethodsLetsNothingThrough() {
        assertEquals(emptySet<Long>(), methodIdsFor(PaymentFilter.Group(PaymentGroup.Cash), methods.drop(2)))
    }
}
