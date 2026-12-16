package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentMethodKindTest {
    private fun assertKind(kind: PaymentMethodKind, vararg names: String) =
        names.forEach { assertEquals(it, kind, paymentMethodKind(it)) }

    @Test
    fun theThreeDefaultMethods() {
        assertKind(PaymentMethodKind.Cash, "Contanti")
        assertKind(PaymentMethodKind.Card, "Carta")
        assertKind(PaymentMethodKind.Transfer, "Bonifico")
    }

    @Test
    fun caseSpacesAndOtherWordsAreIgnored() {
        assertKind(PaymentMethodKind.Cash, "  CONTANTI ", "contante", "Monete", "Cash")
        assertKind(PaymentMethodKind.Card, "Carta di credito", "Bancomat", "Visa", "Postepay", "Carta prepagata")
        assertKind(PaymentMethodKind.Transfer, "Bonifico istantaneo", "bonifici", "SEPA")
    }

    @Test
    fun paymentAppsGetTheirOwnIcon() {
        assertKind(PaymentMethodKind.App, "Satispay", "PayPal", "Apple Pay", "Google Pay")
    }

    @Test
    fun anythingElseIsOther() {
        assertKind(PaymentMethodKind.Other, "Buoni pasto", "Assegno", "", "Payback?")
    }

    @Test
    fun cashCountsOnlyAsAWholeWord() {
        assertKind(PaymentMethodKind.Card, "Carta cashback")
        assertKind(PaymentMethodKind.Other, "Cashback")
        assertKind(PaymentMethodKind.Cash, "Cash euro", "in cash", "Fondo (cash)", "Casa: cash!", "cash_casa")
    }

    private fun method(id: Long, name: String, position: Int, archived: Boolean = false, type: PaymentMethodType = PaymentMethodType.Cash) =
        PaymentMethod(id, name, type, position, archived)

    @Test
    fun defaultIsTheFirstActiveCashMethodByPosition() {
        val methods = listOf(
            method(1, "Carta", 0, type = PaymentMethodType.Electronic), method(2, "Contanti", 2), method(3, "Cash", 1),
            method(4, "Pagamento elettronico", 3, type = PaymentMethodType.ElectronicGeneric),
        )
        assertEquals(3L, defaultPaymentMethodId(methods))
    }

    @Test
    fun defaultFollowsTheGroupAndNotTheName() {
        assertEquals(2L, defaultPaymentMethodId(listOf(method(1, "Contanti", 0, type = PaymentMethodType.Electronic), method(2, "Salvadanaio", 1))))
    }

    @Test
    fun defaultSkipsAnArchivedCashMethodAndIsNullWithoutOne() {
        assertEquals(5L, defaultPaymentMethodId(listOf(method(1, "Contanti", 0, archived = true), method(5, "Monete", 1))))
        assertNull(defaultPaymentMethodId(listOf(method(1, "Contanti", 0, archived = true), method(2, "Carta", 1, type = PaymentMethodType.Electronic))))
        assertNull(defaultPaymentMethodId(emptyList()))
    }
}
