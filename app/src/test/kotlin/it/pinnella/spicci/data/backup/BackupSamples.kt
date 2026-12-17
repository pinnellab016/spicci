package it.pinnella.spicci.data.backup

import it.pinnella.spicci.domain.model.PaymentMethodType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** Every valid file has exactly one (F25). */
val GenericMethod = BackupPaymentMethod(
    id = 3, name = "Pagamento elettronico", type = PaymentMethodType.ElectronicGeneric, position = 1, archived = false,
)

/**
 * A valid backup with everything the round trip must keep: archived category and method, an
 * archived category sharing a name with an active one, subcategories (one archived), notes,
 * expenses without method or subcategory, budgets over several months (one in the future),
 * an amount at the keypad limit, a future date, an unknown icon key, and milliseconds everywhere.
 */
fun sampleBackup(): BackupFile = BackupFile(
    exportedAt = Instant.parse("2026-11-29T10:15:30.789Z"),
    appVersion = "0.5.0",
    counts = BackupCounts(0, 0, 0, 0, 0),
    expensesTotalCents = 0,
    categories = listOf(
        BackupCategory(id = 1, name = "Alimentari", colorIndex = 4, iconKey = "cart", position = 0, archived = false),
        BackupCategory(id = 2, name = "Svago", colorIndex = 9, iconKey = "star", position = 1, archived = false),
        // Archived: may share the name of an active category.
        BackupCategory(id = 3, name = "Svago", colorIndex = 0, iconKey = "icona-sconosciuta", position = 2, archived = true),
        BackupCategory(id = 6, name = "Casa", colorIndex = 7, iconKey = "home", position = 3, archived = false),
    ),
    subcategories = listOf(
        BackupSubcategory(id = 1, categoryId = 1, name = "Supermercato", position = 0, archived = false),
        BackupSubcategory(id = 2, categoryId = 2, name = "Cinema", position = 0, archived = false),
        BackupSubcategory(id = 3, categoryId = 2, name = "Cena fuori", position = 1, archived = true),
        BackupSubcategory(id = 5, categoryId = 3, name = "Teatro", position = 0, archived = false),
    ),
    paymentMethods = listOf(
        BackupPaymentMethod(id = 1, name = "Contanti", type = PaymentMethodType.Cash, position = 0, archived = false),
        BackupPaymentMethod(id = 2, name = "Carta", type = PaymentMethodType.Electronic, position = 2, archived = false),
        GenericMethod,
        BackupPaymentMethod(id = 4, name = "Satispay", type = PaymentMethodType.Electronic, position = 2, archived = true),
    ),
    budgets = listOf(
        BackupBudget(validFrom = YearMonth.of(2026, 9), amountCents = 100_000),
        BackupBudget(validFrom = YearMonth.of(2026, 11), amountCents = 140_000),
        BackupBudget(validFrom = YearMonth.of(2027, 1), amountCents = 99_999_999),
    ),
    expenses = listOf(
        BackupExpense(1, 1_250, LocalDate.of(2026, 11, 16), 1, 1, 2, "Pane e latte", millis("2026-11-16T09:00:00.123Z")),
        BackupExpense(2, 900, LocalDate.of(2026, 11, 13), 2, 2, 1, null, millis("2026-11-13T20:31:07.456Z")),
        BackupExpense(3, 4_150, LocalDate.of(2026, 10, 29), 2, 3, null, null, millis("2026-10-29T21:00:00.001Z")),
        BackupExpense(7, 99_999_999, LocalDate.of(2026, 9, 1), 3, 5, 4, "Abbonamento · teatro", millis("2026-09-01T07:00:00.999Z")),
        BackupExpense(8, 1, LocalDate.of(2027, 3, 1), 6, null, null, "Data futura", millis("2026-11-20T12:00:00.010Z")),
        BackupExpense(9, 75_000, LocalDate.of(2026, 11, 1), 6, null, 2, null, millis("2026-11-01T08:00:00Z")),
    ),
).withCountsAndTotal()

/** Counts and total recomputed from the lists, so a test can change one table and stay consistent. */
fun BackupFile.withCountsAndTotal(): BackupFile = copy(
    counts = BackupCounts(
        categories = categories.size,
        subcategories = subcategories.size,
        paymentMethods = paymentMethods.size,
        budgets = budgets.size,
        expenses = expenses.size,
    ),
    expensesTotalCents = expenses.sumOf { it.amountCents },
)

fun millis(instant: String): Long = Instant.parse(instant).toEpochMilli()

/** The empty backup of a new install without data: valid. */
fun emptyBackup(): BackupFile = sampleBackup().copy(
    categories = emptyList(),
    subcategories = emptyList(),
    paymentMethods = listOf(GenericMethod),
    budgets = emptyList(),
    expenses = emptyList(),
).withCountsAndTotal()

/** [sampleBackup] as 1.1.1 wrote it: schema version 1, methods without type, neither the generic one nor PayPal. */
fun version1Json(): JsonObject {
    val file = sampleBackup().let { it.copy(paymentMethods = it.paymentMethods - GenericMethod) }.withCountsAndTotal()
    val json = Json.parseToJsonElement(encodeBackup(file).decodeToString()).jsonObject
    val methods = json.getValue("paymentMethods").jsonArray.map { JsonObject(it.jsonObject - "type") }
    return JsonObject(json + mapOf("schemaVersion" to JsonPrimitive(1), "paymentMethods" to JsonArray(methods)))
}
