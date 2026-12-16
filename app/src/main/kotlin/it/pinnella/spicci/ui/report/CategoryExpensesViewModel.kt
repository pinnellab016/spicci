package it.pinnella.spicci.ui.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.domain.calc.CategoryShare
import it.pinnella.spicci.domain.calc.PaymentFilter
import it.pinnella.spicci.domain.calc.SubcategoryTotal
import it.pinnella.spicci.domain.calc.categoryBreakdown
import it.pinnella.spicci.domain.calc.subcategoryTotals
import it.pinnella.spicci.domain.calc.totalsByCategory
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.Subcategory
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class CategoryExpensesState(
    val month: YearMonth,
    /** Null until loaded (or if the category no longer exists). */
    val category: Category? = null,
    /** The category's total in the month: the same number as its row in Categorie (criterion 8). */
    val totalCents: Long = 0,
    /** Its share of the month, as shown in Categorie; null when the month has no expenses at all. */
    val share: CategoryShare? = null,
    /** Subcategories with expenses (archived included) by amount, "Senza sottocategoria" last. */
    val subcategories: List<SubcategoryTotal> = emptyList(),
    val subcategoryNames: Map<Long, Subcategory> = emptyMap(),
    /** The expenses of the category in the month, newest day first. */
    val expenses: List<Expense> = emptyList(),
    val paymentMethods: Map<Long, PaymentMethod> = emptyMap(),
    /** F26: the filter of the report this page was opened from. */
    val filter: ReportFilterState = ReportFilterState(),
    val loaded: Boolean = false,
)

/**
 * Spese di categoria (F12): subcategories with their totals and the expenses of one category in one
 * month. The total and the share come from the totals per (day, category) like every report; the
 * subcategory amounts and the list come from the expenses and add up to the same total. The filter (F26) is the one
 * of the report: every number here counts only the expenses it lets through.
 */
class CategoryExpensesViewModel(
    private val categoryId: Long,
    val month: YearMonth,
    expenses: ExpenseRepository,
    categories: CategoryRepository,
    paymentMethods: PaymentMethodRepository,
    filter: PaymentFilter = PaymentFilter.All,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val rows = paymentMethods.observeIdsFor(filter).flatMapLatest { ids ->
        combine(
            expenses.observeCategoryMonth(categoryId, month, ids),
            expenses.observeDayCategoryTotals(month, month, ids),
        ) { list, totals -> list to totals }
    }

    val uiState: StateFlow<CategoryExpensesState> = combine(
        rows,
        categories.observeAll(),
        categories.observeAllSubcategories(),
        paymentMethods.observeAll(),
    ) { (list, totals), allCategories, allSubcategories, allMethods ->
        val byCategory = totalsByCategory(totals)
        val positions = allCategories.associate { it.id to it.position }
        CategoryExpensesState(
            month = month,
            category = allCategories.firstOrNull { it.id == categoryId },
            totalCents = byCategory[categoryId] ?: 0L,
            share = categoryBreakdown(byCategory, positions).firstOrNull { it.categoryId == categoryId },
            subcategories = subcategoryTotals(list, allSubcategories.associate { it.id to it.position }),
            subcategoryNames = allSubcategories.associateBy { it.id },
            expenses = list,
            paymentMethods = allMethods.associateBy { it.id },
            filter = reportFilterState(filter, allMethods),
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryExpensesState(month))

    companion object {
        fun factory(container: AppContainer, categoryId: Long, month: YearMonth, filter: PaymentFilter): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    CategoryExpensesViewModel(
                        categoryId,
                        month,
                        container.expenseRepository,
                        container.categoryRepository,
                        container.paymentMethodRepository,
                        filter,
                    )
                }
            }
    }
}
