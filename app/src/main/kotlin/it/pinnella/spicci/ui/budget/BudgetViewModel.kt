package it.pinnella.spicci.ui.budget

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.BudgetRepository
import it.pinnella.spicci.domain.calc.budgetFor
import it.pinnella.spicci.domain.calc.millisUntilNextDay
import it.pinnella.spicci.domain.money.AmountInput
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.domain.validation.isValidBudgetAmount
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BudgetError {
    /** Nothing typed, or zero. */
    AmountNotPositive,
    SaveFailed,
}

data class BudgetUiState(
    val amount: AmountInput = AmountInput(),
    /** The month the new value starts from, for the note "La modifica vale da …". */
    val month: YearMonth,
    val error: BudgetError? = null,
    /** True while the current budget is read, the first time the page opens. */
    val loading: Boolean = true,
    val saving: Boolean = false,
    /** Saved: the page closes. */
    val done: Boolean = false,
)

/**
 * Monthly budget (F10): the keypad of New expense, prefilled with the budget in force this month.
 * As in Edit expense, after the prefill the first digit or comma starts a new amount and the
 * backspace corrects the amount shown. Saving writes the current month only: past months keep theirs.
 */
class BudgetViewModel(
    private val budgets: BudgetRepository,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val state = MutableStateFlow(
        BudgetUiState(
            amount = AmountInput(savedState.get<String>(KEY_AMOUNT).orEmpty()),
            month = YearMonth.now(clock),
            loading = savedState.get<Boolean>(KEY_PREFILLED) != true,
        ),
    )
    val uiState: StateFlow<BudgetUiState> = state.asStateFlow()

    private var replaceOnType: Boolean = savedState.get<Boolean>(KEY_REPLACE) ?: false

    init {
        if (state.value.loading) prefill()
    }

    private fun prefill() {
        viewModelScope.launch {
            val current = runCatching { budgetFor(YearMonth.now(clock), budgets.observeAll().first()) }.getOrNull()
            val amount = current?.let(AmountInput::fromCents)
            replaceOnType = amount != null
            savedState[KEY_PREFILLED] = true
            savedState[KEY_REPLACE] = replaceOnType
            savedState[KEY_AMOUNT] = amount?.text.orEmpty()
            state.update { it.copy(amount = amount ?: AmountInput(), loading = false) }
        }
    }

    fun onKey(key: KeypadKey) {
        if (state.value.loading || state.value.saving) return
        val start = if (replaceOnType && key != KeypadKey.Backspace) AmountInput() else state.value.amount
        val amount = start.press(key)
        replaceOnType = false
        savedState[KEY_REPLACE] = false
        savedState[KEY_AMOUNT] = amount.text
        // The "write an amount" message goes away as soon as the amount is valid.
        val fixed = isValidBudgetAmount(amount.toCents())
        state.update { s -> s.copy(amount = amount, error = s.error.takeUnless { it == BudgetError.AmountNotPositive && fixed }) }
    }

    fun save() {
        val current = state.value
        if (current.loading || current.saving || current.done) return
        val cents = current.amount.toCents()
        if (cents == null || !isValidBudgetAmount(cents)) {
            state.update { it.copy(error = BudgetError.AmountNotPositive) }
            return
        }
        state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val saved = withContext(NonCancellable) {
                // "Today" at the moment of saving: a page left open across midnight saves into the new month.
                runCatching { budgets.setFromCurrentMonth(cents, LocalDate.now(clock)) }.isSuccess
            }
            state.update {
                if (saved) it.copy(saving = false, done = true) else it.copy(saving = false, error = BudgetError.SaveFailed)
            }
        }
    }

    /** Back to the foreground, and at midnight: the month of the note may have changed. */
    fun refreshToday() {
        state.update { it.copy(month = YearMonth.now(clock)) }
    }

    /** How long until the next day starts, so the note follows a new month while the page stays open. */
    fun millisUntilTomorrow(): Long = millisUntilNextDay(clock.instant(), clock.zone)

    companion object {
        private const val KEY_AMOUNT = "amount"
        private const val KEY_REPLACE = "replaceAmountOnType"
        private const val KEY_PREFILLED = "prefilled"

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { BudgetViewModel(container.budgetRepository, container.clock, createSavedStateHandle()) }
        }
    }
}
