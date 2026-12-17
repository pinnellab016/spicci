package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** F25: the groups every page shows, and the icon of a method inside its group. */
class PaymentMethodGroupsTest {
    private fun method(id: Long, name: String, type: PaymentMethodType) =
        PaymentMethod(id = id, name = name, type = type, position = id.toInt(), archived = false)

    private val card = method(1, "Carta", PaymentMethodType.Electronic)
    private val cash = method(2, "Contanti", PaymentMethodType.Cash)
    private val generic = method(3, "Pagamento elettronico", PaymentMethodType.ElectronicGeneric)
    private val jar = method(4, "Barattolo", PaymentMethodType.Cash)
    private val payPal = method(5, "PayPal", PaymentMethodType.Electronic)

    @Test
    fun eachGroupKeepsItsOrderAndTheGenericStandsAlone() {
        val groups = paymentMethodGroups(listOf(card, cash, generic, jar, payPal))
        assertEquals(listOf(cash, jar), groups.cash)
        assertEquals(generic, groups.generic)
        assertEquals(listOf(card, payPal), groups.electronic)
        assertEquals(listOf(cash, jar, generic, card, payPal), groups.inOrder)
    }

    @Test
    fun withoutMethodsEverythingIsEmpty() {
        val groups = paymentMethodGroups(emptyList())
        assertNull(groups.generic)
        assertEquals(emptyList<PaymentMethod>(), groups.inOrder)
    }

    @Test
    fun theIconFollowsTheNameUnlessTheGroupSaysMore() {
        assertEquals(PaymentMethodKind.Cash, paymentMethodKind(jar))
        assertEquals(PaymentMethodKind.App, paymentMethodKind(generic))
        assertEquals(PaymentMethodKind.Card, paymentMethodKind(card))
        assertEquals(PaymentMethodKind.Other, paymentMethodKind(method(6, "Barattolo", PaymentMethodType.Electronic)))
        // The name still wins when it says something, even in the other group.
        assertEquals(PaymentMethodKind.Card, paymentMethodKind(method(7, "Carta", PaymentMethodType.Cash)))
    }
}
