package it.pinnella.spicci.debug

import it.pinnella.spicci.data.backup.BackupBudget
import it.pinnella.spicci.data.backup.BackupCategory
import it.pinnella.spicci.data.backup.BackupCounts
import it.pinnella.spicci.data.backup.BackupExpense
import it.pinnella.spicci.data.backup.BackupFile
import it.pinnella.spicci.data.backup.BackupPaymentMethod
import it.pinnella.spicci.data.backup.BackupSubcategory
import it.pinnella.spicci.data.backup.expensesTotal
import it.pinnella.spicci.domain.model.PaymentMethodType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

/**
 * Deterministic sample data for criterion 11 (5.000 expenses over 24 months) and the debug-only
 * "Dati di prova" action. Debug source set only: it is not part of the release APK.
 * The same [today] always gives the same file (fixed seed), already valid for the backup import.
 */
object SampleData {
    const val EXPENSE_COUNT = 5_000
    const val MONTHS = 24
    private const val SEED = 5_000

    private class Cat(val name: String, val color: Int, val icon: String, val subs: List<String>, val weight: Int, val archived: Boolean = false)

    private val categories = listOf(
        Cat("Alimentari", 4, "cart", listOf("Supermercato", "Mercato", "Panetteria"), 30),
        Cat("Ristoranti", 2, "restaurant", listOf("Pranzo", "Cena", "Aperitivo"), 12),
        Cat("Caffè", 1, "coffee", emptyList(), 14),
        Cat("Casa", 8, "home", listOf("Affitto", "Manutenzione"), 5),
        Cat("Bollette", 3, "bolt", listOf("Luce", "Gas", "Acqua", "Internet"), 6),
        Cat("Trasporti", 6, "bus", listOf("Benzina", "Abbonamento", "Taxi"), 10),
        Cat("Salute", 0, "heart", listOf("Farmacia", "Visite"), 4),
        Cat("Svago", 9, "movie", listOf("Cinema", "Libri"), 6),
        Cat("Vestiti", 7, "clothes", emptyList(), 3),
        Cat("Regali", 5, "gift", emptyList(), 2),
        Cat("Vecchi abbonamenti", 8, "card", listOf("Palestra"), 1, archived = true),
    )

    private val methods = listOf("Contanti", "Pagamento elettronico", "Carta", "Bonifico", "Buoni pasto")
    private val methodTypes = listOf(
        PaymentMethodType.Cash, PaymentMethodType.ElectronicGeneric, PaymentMethodType.Electronic,
        PaymentMethodType.Electronic, PaymentMethodType.Electronic,
    )
    private val archivedMethods = setOf("Buoni pasto")
    private val notes = listOf(null, null, null, "Spesa settimanale", "Offerta", "Con Anna", "Rimborsabile", "Regalo")

    /** 24 months up to the month of [today], [EXPENSE_COUNT] expenses, none after [today]. */
    fun backup(today: LocalDate, exportedAt: Instant, appVersion: String = "sample"): BackupFile {
        val random = Random(SEED)

        var subId = 0L
        val backupCategories = categories.mapIndexed { i, c ->
            BackupCategory(i + 1L, c.name, c.color, c.icon, i, c.archived)
        }
        val subs = categories.flatMapIndexed { i, c ->
            c.subs.mapIndexed { j, name ->
                // The last subcategory of "Alimentari" is archived after use, as a user could do.
                BackupSubcategory(++subId, i + 1L, name, j, archived = i == 0 && j == c.subs.lastIndex)
            }
        }
        val subsByCategory = subs.groupBy { it.categoryId }
        val backupMethods = methods.mapIndexed { i, name -> BackupPaymentMethod(i + 1L, name, methodTypes[i], i, name in archivedMethods) }

        val first = YearMonth.from(today).minusMonths(MONTHS - 1L).atDay(1).toEpochDay()
        val days = today.toEpochDay() - first + 1
        // Weighted category pick: spread by `weight`, archived category included.
        val pool = categories.flatMapIndexed { i, c -> List(c.weight) { i } }

        val dates = LongArray(EXPENSE_COUNT) { first + random.nextLong(days) }.sorted()
        val expenses = dates.mapIndexed { index, day ->
            val c = pool[random.nextInt(pool.size)]
            val sub = subsByCategory[c + 1L]?.takeIf { random.nextInt(3) > 0 }?.random(random)?.id
            // Mostly small amounts (0,50 € to 80 €), now and then a big one (up to 1.200 €).
            val cents = if (random.nextInt(50) == 0) 20_000L + random.nextLong(100_000) else 50L + random.nextLong(7_950)
            BackupExpense(
                id = index + 1L,
                amountCents = cents,
                date = LocalDate.ofEpochDay(day),
                categoryId = c + 1L,
                subcategoryId = sub,
                paymentMethodId = if (random.nextInt(10) == 0) null else random.nextInt(methods.size) + 1L,
                note = notes[random.nextInt(notes.size)],
                // Noon of the day plus the order: unique and increasing with the date.
                createdAtMillis = day * 86_400_000L + 43_200_000L + index,
            )
        }
        val budgets = listOf(
            BackupBudget(YearMonth.from(today).minusMonths(MONTHS - 1L), 90_000),
            BackupBudget(YearMonth.from(today).minusMonths(10), 110_000),
            BackupBudget(YearMonth.from(today).minusMonths(3), 120_000),
        )
        return BackupFile(
            exportedAt = exportedAt,
            appVersion = appVersion,
            counts = BackupCounts(backupCategories.size, subs.size, backupMethods.size, budgets.size, expenses.size),
            expensesTotalCents = checkNotNull(expensesTotal(expenses)),
            categories = backupCategories,
            subcategories = subs,
            paymentMethods = backupMethods,
            budgets = budgets,
            expenses = expenses,
        )
    }
}
