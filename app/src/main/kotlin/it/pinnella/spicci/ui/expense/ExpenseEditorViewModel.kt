package it.pinnella.spicci.ui.expense

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.money.AmountInput
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.domain.validation.ExpenseError
import it.pinnella.spicci.domain.validation.validateExpenseDraft
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewExpenseUiState(
    val amount: AmountInput,
    val date: LocalDate,
    val today: LocalDate,
    /** Active categories in the order of their position (M2 orders them by use). */
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    /** Shown only after a save attempt, and cleared field by field as the user fixes them. */
    val errors: Set<ExpenseError> = emptySet(),
    val saving: Boolean = false,
    /** The database refused the expense: the draft stays, the user can retry. */
    val saveFailed: Boolean = false,
    /** True once the expense is stored: the screen closes. */
    val saved: Boolean = false,
)

/**
 * State of New expense. The draft lives in [SavedStateHandle], so it survives the trip to
 * New category (this entry stays on the back stack) and the process being killed.
 *
 * Date rule (F1): the date is today unless the user picked one. Only a picked date is stored;
 * otherwise "today" is read again on resume and at save time, so a draft left open across
 * midnight or a time zone change is saved with the real today.
 */
class NewExpenseViewModel(
    private val expenses: ExpenseRepository,
    categories: CategoryRepository,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NewExpenseUiState(
            amount = AmountInput(savedState.get<String>(KEY_AMOUNT).orEmpty()),
            date = chosenDate() ?: today(),
            today = today(),
            selectedCategoryId = savedState.get<Long>(KEY_CATEGORY),
        ),
    )
    val uiState: StateFlow<NewExpenseUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            categories.observeActive().collect { list -> _uiState.update { it.copy(categories = list) } }
        }
    }

    fun onKey(key: KeypadKey) {
        _uiState.update { state ->
            val amount = state.amount.press(key)
            savedState[KEY_AMOUNT] = amount.text
            val positive = (amount.toCents() ?: 0) > 0
            state.copy(amount = amount, errors = if (positive) state.errors - ExpenseError.AmountNotPositive else state.errors)
        }
    }

    fun selectCategory(id: Long) {
        savedState[KEY_CATEGORY] = id
        _uiState.update { it.copy(selectedCategoryId = id, errors = it.errors - ExpenseError.CategoryMissing) }
    }

    /** Called with the id of the category just created from this screen. */
    fun onCategoryCreated(id: Long) = selectCategory(id)

    fun selectDate(date: LocalDate) {
        val today = today()
        if (date.isAfter(today)) return
        savedState[KEY_DATE] = date.toEpochDay()
        _uiState.update { it.copy(date = date, today = today, errors = it.errors - ExpenseError.DateInFuture) }
    }

    /** Refreshes "today" (the screen may stay open across midnight) and, if not picked, the date. */
    fun refreshToday() {
        val today = today()
        _uiState.update { it.copy(today = today, date = chosenDate() ?: today) }
    }

    fun save() {
        if (_uiState.value.saving || _uiState.value.saved) return
        refreshToday()
        val state = _uiState.value
        val today = state.today
        val draft = ExpenseDraft(
            amountCents = state.amount.toCents(),
            date = state.date,
            categoryId = state.selectedCategoryId,
        )
        val errors = validateExpenseDraft(draft, today)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = errors, today = today) }
            return
        }
        _uiState.update { it.copy(saving = true, saveFailed = false, errors = emptySet()) }
        viewModelScope.launch {
            try {
                expenses.add(draft, today, createdAtMillis = clock.millis())
                _uiState.update { it.copy(saving = false, saved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(saving = false, saveFailed = true) }
            }
        }
    }

    private fun today(): LocalDate = LocalDate.now(clock)

    private fun chosenDate(): LocalDate? = savedState.get<Long>(KEY_DATE)?.let(LocalDate::ofEpochDay)

    companion object {
        private const val KEY_AMOUNT = "amount"
        private const val KEY_DATE = "dateEpochDay"
        private const val KEY_CATEGORY = "categoryId"

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                NewExpenseViewModel(
                    expenses = container.expenseRepository,
                    categories = container.categoryRepository,
                    clock = container.clock,
                    savedState = createSavedStateHandle(),
                )
            }
        }
    }
}
