package it.pinnella.spicci.domain.calc

import org.junit.Assert.assertEquals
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
}
