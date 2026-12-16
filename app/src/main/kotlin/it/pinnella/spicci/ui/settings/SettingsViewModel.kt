package it.pinnella.spicci.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.prefs.LastExportStore
import it.pinnella.spicci.data.repo.BudgetRepository
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.domain.calc.BackupStatus
import it.pinnella.spicci.domain.calc.backupStatus
import it.pinnella.spicci.domain.calc.budgetFor
import it.pinnella.spicci.domain.calc.paymentMethodGroups
import java.time.Clock
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SettingsUiState(
    /** The budget in force this month, or null when none is set ("Non impostato"). */
    val budgetCents: Long? = null,
    /** F17: last export and the 30-day warning. */
    val backup: BackupStatus = BackupStatus(lastExport = null, daysSinceExport = null, overdue = false),
    /** Active categories, and active subcategories of active categories ("5 categorie, 9 sottocategorie"). */
    val activeCategories: Int = 0,
    val activeSubcategories: Int = 0,
    /** Names of the active payment methods, in the order of New expense: cash, generic, electronic (F25). */
    val paymentMethodNames: List<String> = emptyList(),
    /** versionName, for "Informazioni". */
    val appVersion: String = "",
    val loaded: Boolean = false,
)

/** Impostazioni (impostazioni.html): budget, categories, payment methods, backup, information. */
class SettingsViewModel(
    budgets: BudgetRepository,
    expenses: ExpenseRepository,
    lastExport: LastExportStore,
    categories: CategoryRepository,
    paymentMethods: PaymentMethodRepository,
    private val clock: Clock,
    private val appVersion: String,
) : ViewModel() {
    private val now = MutableStateFlow(clock.instant())

    private val lists = combine(
        categories.observeAll(),
        categories.observeAllSubcategories(),
        paymentMethods.observeAll(),
    ) { allCategories, allSubcategories, allMethods ->
        val activeIds = allCategories.filter { !it.archived }.map { it.id }.toSet()
        Lists(
            categories = activeIds.size,
            subcategories = allSubcategories.count { !it.archived && it.categoryId in activeIds },
            methodNames = paymentMethodGroups(allMethods.filter { !it.archived }).inOrder.map { it.name },
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        now,
        budgets.observeAll(),
        expenses.observeFirstCreatedAt(),
        lastExport.lastExportMillis,
        lists,
    ) { instant, all, firstCreatedAt, lastExportAt, counts ->
        SettingsUiState(
            budgetCents = budgetFor(YearMonth.from(instant.atZone(clock.zone)), all),
            backup = backupStatus(firstCreatedAt, lastExportAt, instant, clock.zone),
            activeCategories = counts.categories,
            activeSubcategories = counts.subcategories,
            paymentMethodNames = counts.methodNames,
            appVersion = appVersion,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private data class Lists(val categories: Int, val subcategories: Int, val methodNames: List<String>)

    /** Back to the foreground: a new day or month may have started. */
    fun refreshToday() {
        now.value = clock.instant()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    budgets = container.budgetRepository,
                    expenses = container.expenseRepository,
                    lastExport = container.lastExportStore,
                    categories = container.categoryRepository,
                    paymentMethods = container.paymentMethodRepository,
                    clock = container.clock,
                    appVersion = container.appVersion,
                )
            }
        }
    }
}
