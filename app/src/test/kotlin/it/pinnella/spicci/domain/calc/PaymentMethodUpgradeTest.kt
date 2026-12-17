package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType.Cash
import it.pinnella.spicci.domain.model.PaymentMethodType.Electronic
import it.pinnella.spicci.domain.model.PaymentMethodType.ElectronicGeneric
import org.junit.Assert.assertEquals
import org.junit.Test

/** F25: the methods written up to 1.1.1 get a type, and no expense loses its method. */
class PaymentMethodUpgradeTest {
    private val generic = "Pagamento elettronico"
    private val payPal = "PayPal"

    private fun old(id: Long, name: String, position: Int, archived: Boolean = false) =
        UntypedPaymentMethod(id, name, position, archived)

    private fun upgrade(vararg old: UntypedPaymentMethod) = upgradePaymentMethods(old.toList(), generic, payPal)

    @Test
    fun theThreeDefaultMethodsBecomeFive() {
        assertEquals(
            listOf(
                PaymentMethod(1, "Contanti", Cash, 0, false),
                PaymentMethod(4, generic, ElectronicGeneric, 1, false),
                PaymentMethod(2, "Carta", Electronic, 2, false),
                PaymentMethod(3, "Bonifico", Electronic, 3, false),
                PaymentMethod(5, payPal, Electronic, 4, false),
            ),
            upgrade(old(1, "Contanti", 0), old(2, "Carta", 1), old(3, "Bonifico", 2)),
        )
    }

    @Test
    fun noMethodsAtAllStillGetTheTwoFixedOnes() {
        assertEquals(
            listOf(PaymentMethod(1, generic, ElectronicGeneric, 0, false), PaymentMethod(2, payPal, Electronic, 1, false)),
            upgrade(),
        )
    }

    @Test
    fun unusualNamesAreElectronicUnlessTheySayCash() {
        val types = upgrade(
            old(1, "Monete", 0), old(2, "Buoni pasto", 1), old(3, "Carta cashback", 2), old(4, "  CASH ", 3), old(5, "Portafoglio", 4),
        ).associate { it.name to it.type }
        assertEquals(Cash, types["Monete"])
        assertEquals(Cash, types["  CASH "])
        assertEquals(Electronic, types["Buoni pasto"])
        assertEquals(Electronic, types["Carta cashback"])
        assertEquals(Electronic, types["Portafoglio"])
    }

    @Test
    fun payPalIsNotAddedTwiceEvenIfArchivedOrRenamed() {
        for (method in listOf(old(7, "paypal", 1), old(7, "PayPal", 1, archived = true), old(7, "Conto PayPal", 1))) {
            val result = upgrade(old(1, "Contanti", 0), method)
            assertEquals(method.name, listOf(7L), result.filter { it.name.contains(payPal, ignoreCase = true) }.map { it.id })
            assertEquals(method.archived, result.first { it.id == 7L }.archived)
        }
    }

    @Test
    fun anActiveMethodAlreadyCalledLikeTheGenericBecomesIt() {
        val result = upgrade(old(1, "Contanti", 0), old(2, " pagamento ELETTRONICO ", 1), old(3, "PayPal", 2))
        assertEquals(PaymentMethod(2, generic, ElectronicGeneric, 1, false), result.single { it.type == ElectronicGeneric })
        assertEquals(3, result.size)
    }

    @Test
    fun anArchivedMethodCalledLikeTheGenericStaysArchivedAndTheGenericIsNew() {
        val result = upgrade(old(1, "Contanti", 0), old(2, generic, 1, archived = true), old(3, "PayPal", 1))
        assertEquals(PaymentMethod(2, generic, Electronic, 1, true), result.single { it.id == 2L })
        assertEquals(PaymentMethod(4, generic, ElectronicGeneric, 1, false), result.single { it.type == ElectronicGeneric })
    }

    @Test
    fun oldIdsStayAndNewOnesTakeTheFreeOnes() {
        val result = upgrade(old(2, "Contanti", 0), old(9, "Carta", 1), old(3, "Bonifico", 5, archived = true))
        assertEquals(mapOf(2L to "Contanti", 9L to "Carta", 3L to "Bonifico", 1L to generic, 4L to payPal), result.associate { it.id to it.name })
    }

    @Test
    fun activePositionsAreRenumberedByGroupInTheOldOrder() {
        val result = upgrade(
            old(1, "Satispay", 0), old(2, "Contanti", 1), old(3, "Carta", 2), old(4, "Monete", 3), old(5, "Vecchia", 1, archived = true),
        )
        val active = result.filter { !it.archived }
        assertEquals(listOf("Contanti", "Monete", generic, "Satispay", "Carta", payPal), active.map { it.name })
        assertEquals(active.indices.toList(), active.map { it.position })
        assertEquals(1, result.single { it.archived }.position)
    }
}
