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
import it.pinnella.spicci.data.repo.CreateSubcategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.domain.calc.PaymentMethodGroups
import it.pinnella.spicci.domain.calc.Usage
import it.pinnella.spicci.domain.calc.defaultPaymentMethodId
import it.pinnella.spicci.domain.calc.orderByUse
import it.pinnella.spicci.domain.calc.paymentMethodGroups
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.Subcategory
import it.pinnella.spicci.domain.money.AmountInput
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.domain.validation.ExpenseError
import it.pinnella.spicci.domain.validation.normalizeNote
import it.pinnella.spicci.domain.validation.validateExpenseDraft
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The three jobs of the expense editor (docs/SPEC.md, "Nuova spesa ... Serve anche per modifica e duplicazione"). */
sealed interface EditorMode {
    data object New : EditorMode

    data class Edit(val expenseId: Long) : EditorMode

    /** F19: a copy of [sourceId] dated today, saved as a new expense. */
    data class Duplicate(val sourceId: Long) : EditorMode
}

/** The small dialog that adds a subcategory to the selected category. */
data class SubcategoryDialogState(
    val name: String = "",
    val nameTaken: Boolean = false,
    val failed: Boolean = false,
    val saving: Boolean = false,
)

data class ExpenseEditorUiState(
    val mode: EditorMode,
    val amount: AmountInput,
    val date: LocalDate,
    val today: LocalDate,
    /**
     * Active categories, most used first (F9). In Edit, an archived category of the expense
     * stays visible and selected, at the start of the row.
     */
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    /** Subcategories of the selected category, most used first; an archived one only if it is selected. */
    val subcategories: List<Subcategory> = emptyList(),
    val selectedSubcategoryId: Long? = null,
    /** "Aggiungi" is offered only for an active selected category. */
    val canAddSubcategory: Boolean = false,
    /** Active methods by position; an archived one only if it is selected. "Nessuno" is the null choice. */
    /** F25: the menu of the payment methods, by group. */
    val paymentMethods: PaymentMethodGroups = PaymentMethodGroups(),
    val selectedPaymentMethod: PaymentMethod? = null,
    val note: String = "",
    /** Changes only when the note is set from outside the field: the field then takes [note]. */
    val noteRevision: Int = 0,
    /** Duplicate of an expense whose category is archived: the user must pick an active one. */
    val archivedCategoryName: String? = null,
    val subcategoryDialog: SubcategoryDialogState? = null,
    /** Edit and Duplicate: the expense is still being read. */
    val loading: Boolean = false,
    /** Shown only after a save attempt, and cleared field by field as the user fixes them. */
    val errors: Set<ExpenseError> = emptySet(),
    val saving: Boolean = false,
    /** The database refused the expense: the draft stays, the user can retry. */
    val saveFailed: Boolean = false,
    val deleteFailed: Boolean = false,
    /**
     * Edit and Duplicate: the expense is no longer there (deleted meanwhile, for example from the
     * Home). Nothing can be saved onto it: the screen says so and only Close is left.
     */
    val expenseGone: Boolean = false,
    /** Saved or deleted: the screen closes. */
    val done: Boolean = false,
)

/**
 * State of the expense editor: New expense, Edit expense and the copy made by Duplicate.
 * The draft lives in [SavedStateHandle], so it survives the trip to New category (this entry stays
 * on the back stack) and the process being killed.
 *
 * Date rule (F1): the date is today unless the user picked one. Only a picked date is stored;
 * otherwise "today" is read again on resume and at save time, so a draft left open across
 * midnight or a time zone change is saved with the real today. Edit starts with the expense's
 * own date as picked; Duplicate starts with today (F19).
 *
 * Payment method (F18): until the user chooses, New expense proposes the last used method.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseEditorViewModel(
    private val mode: EditorMode,
    private val expenses: ExpenseRepository,
    private val categories: CategoryRepository,
    paymentMethods: PaymentMethodRepository,
    private val recentlyDeleted: RecentlyDeleted,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /** What the user has entered, plus the progress flags. Draft fields are mirrored in [savedState]. */
    private data class Form(
        val amount: AmountInput = AmountInput(),
        /** True from the Edit/Duplicate prefill until the first key: see [onKey]. */
        val replaceAmountOnType: Boolean = false,
        val chosenDate: LocalDate? = null,
        val categoryId: Long? = null,
        val subcategoryId: Long? = null,
        /** False until the user (or Edit/Duplicate) sets a method: then [methodId] wins over the last used one. */
        val methodChosen: Boolean = false,
        val methodId: Long? = null,
        val note: String = "",
        val archivedCategoryId: Long? = null,
        /** Edit: the expense's own category, subcategory and method stay offered even if archived. */
        val keptCategoryId: Long? = null,
        val keptSubcategoryId: Long? = null,
        val keptMethodId: Long? = null,
        /** Bumped when the note changes from outside the field (Edit/Duplicate prefill). */
        val noteRevision: Int = 0,
        val loading: Boolean = false,
        val dialog: SubcategoryDialogState? = null,
        val errors: Set<ExpenseError> = emptySet(),
        val saving: Boolean = false,
        val saveFailed: Boolean = false,
        val deleteFailed: Boolean = false,
        val expenseGone: Boolean = false,
        val done: Boolean = false,
    )

    /** Everything read from the database that the editor offers. */
    private data class Catalog(
        val categories: List<Category>,
        val subcategories: List<Subcategory>,
        val methods: List<PaymentMethod>,
        val categoryUsage: Map<Long, Usage>,
        val subcategoryUsage: Map<Long, Usage>,
    )

    private val today = MutableStateFlow(LocalDate.now(clock))
    private val form = MutableStateFlow(restoreForm())

    private val catalog: StateFlow<Catalog?> = today
        .flatMapLatest { day ->
            combine(
                categories.observeAll(),
                categories.observeAllSubcategories(),
                paymentMethods.observeAll(),
                combine(expenses.observeCategoryUsage(day), expenses.observeSubcategoryUsage(day), ::Pair),
            ) { allCategories, allSubcategories, methods, usage ->
                Catalog(allCategories, allSubcategories, methods, usage.first, usage.second)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val uiState: StateFlow<ExpenseEditorUiState> = combine(form, today, catalog, ::buildState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, buildState(form.value, today.value, null))

    init {
        if (mode != EditorMode.New && savedState.get<Boolean>(KEY_PREFILLED) != true) prefill()
    }

    /**
     * After Edit or Duplicate has filled in the amount, the first digit or comma starts a new amount
     * (typing "5" on "18,30" gives "5"); the backspace instead corrects the amount shown. Either way,
     * from the second key on the keypad works as usual.
     */
    fun onKey(key: KeypadKey) = input { f ->
        val start = if (f.replaceAmountOnType && key != KeypadKey.Backspace) AmountInput() else f.amount
        val amount = start.press(key)
        val positive = (amount.toCents() ?: 0) > 0
        f.copy(
            amount = amount,
            replaceAmountOnType = false,
            errors = if (positive) f.errors - ExpenseError.AmountNotPositive else f.errors,
        )
    }

    /** Choosing another category clears the subcategory, which belongs to the old one. */
    fun selectCategory(id: Long) = input { f ->
        val errors = f.errors - ExpenseError.CategoryMissing - ExpenseError.SubcategoryNotInCategory
        if (f.categoryId == id) {
            f.copy(errors = errors)
        } else {
            f.copy(categoryId = id, subcategoryId = null, archivedCategoryId = null, errors = errors)
        }
    }

    /** Called with the id of the category just created from this screen. */
    fun onCategoryCreated(id: Long) = selectCategory(id)

    /** Tapping the selected subcategory again clears it: the field is optional. */
    fun selectSubcategory(id: Long) = input { f ->
        f.copy(
            subcategoryId = if (f.subcategoryId == id) null else id,
            errors = f.errors - ExpenseError.SubcategoryNotInCategory,
        )
    }

    /** [id] null is "Nessuno". */
    fun selectPaymentMethod(id: Long?) = input { it.copy(methodChosen = true, methodId = id) }

    fun onNoteChange(text: String) = input { it.copy(note = text.replace('\n', ' ').replace('\r', ' ')) }

    fun selectDate(date: LocalDate) {
        val now = LocalDate.now(clock)
        today.value = now
        if (date.isAfter(now)) return
        input { it.copy(chosenDate = date, errors = it.errors - ExpenseError.DateInFuture) }
    }

    /** Refreshes "today": the screen may stay open across midnight. An unpicked date follows it. */
    fun refreshToday() {
        today.value = LocalDate.now(clock)
    }

    fun openSubcategoryDialog() {
        if (uiState.value.canAddSubcategory) form.update { it.copy(dialog = SubcategoryDialogState()) }
    }

    fun onSubcategoryNameChange(name: String) = form.update { f ->
        f.copy(dialog = f.dialog?.copy(name = name, nameTaken = false, failed = false))
    }

    fun dismissSubcategoryDialog() = form.update { it.copy(dialog = null) }

    /** Creates the subcategory at once (it stays even if the expense is not saved) and selects it. */
    fun confirmSubcategory() {
        val f = form.value
        val dialog = f.dialog ?: return
        val categoryId = f.categoryId ?: return
        if (dialog.name.isBlank() || dialog.saving) return
        form.update { it.copy(dialog = dialog.copy(saving = true, failed = false)) }
        viewModelScope.launch {
            val result = try {
                categories.createSubcategory(categoryId, dialog.name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            when (result) {
                is CreateSubcategoryResult.Created -> edit { current ->
                    current.copy(
                        dialog = null,
                        subcategoryId = if (current.categoryId == categoryId) result.id else current.subcategoryId,
                        errors = current.errors - ExpenseError.SubcategoryNotInCategory,
                    )
                }
                CreateSubcategoryResult.NameTaken ->
                    form.update { it.copy(dialog = it.dialog?.copy(saving = false, nameTaken = true)) }
                null -> form.update { it.copy(dialog = it.dialog?.copy(saving = false, failed = true)) }
            }
        }
    }

    fun save() {
        val f = form.value
        if (f.saving || f.done || f.loading || f.expenseGone) return
        refreshToday()
        val day = today.value
        val known = catalog.value
        val draft = ExpenseDraft(
            amountCents = f.amount.toCents(),
            date = f.chosenDate ?: day,
            categoryId = f.categoryId,
            subcategoryId = f.subcategoryId,
            paymentMethodId = effectiveMethodId(f, known),
            note = normalizeNote(f.note),
        )
        // Before the first read (just after a process restore) the repository checks the owner on its own.
        val owner = if (known == null) f.categoryId else f.subcategoryId?.let { id -> known.subcategories.find { it.id == id }?.categoryId }
        val errors = validateExpenseDraft(draft, day, subcategoryOwnerId = owner)
        if (errors.isNotEmpty()) {
            form.update { it.copy(errors = errors) }
            return
        }
        form.update { it.copy(saving = true, saveFailed = false, errors = emptySet()) }
        viewModelScope.launch {
            try {
                // Not cancellable: leaving the screen while saving must not drop a write half way.
                val saved = withContext(NonCancellable) {
                    when (mode) {
                        EditorMode.New, is EditorMode.Duplicate -> {
                            expenses.add(draft, day, createdAtMillis = clock.millis())
                            true
                        }
                        // false: the expense was deleted meanwhile. update() checks it in its own
                        // transaction, so nothing is written and the expense is not created again.
                        is EditorMode.Edit -> expenses.update(mode.expenseId, draft, day)
                    }
                }
                form.update { if (saved) it.copy(saving = false, done = true) else it.copy(saving = false, expenseGone = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                form.update { it.copy(saving = false, saveFailed = true) }
            }
        }
    }

    /**
     * Edit only: deletes at once and leaves the expense to [recentlyDeleted] for "Annulla" (F3), with
     * the same code as the long press on the Home ([deleteExpenseWithUndo]).
     */
    fun delete() {
        val edit = mode as? EditorMode.Edit ?: return
        val f = form.value
        if (f.saving || f.done || f.loading || f.expenseGone) return
        form.update { it.copy(saving = true, deleteFailed = false) }
        viewModelScope.launch {
            try {
                val deleted = deleteExpenseWithUndo(edit.expenseId, expenses, recentlyDeleted, clock)
                form.update { if (deleted) it.copy(saving = false, done = true) else it.copy(saving = false, expenseGone = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                form.update { it.copy(saving = false, deleteFailed = true) }
            }
        }
    }

    /** Edit and Duplicate start from the stored expense, once; afterwards [savedState] holds the draft. */
    private fun prefill() {
        form.update { it.copy(loading = true) }
        viewModelScope.launch {
            val sourceId = when (mode) {
                is EditorMode.Edit -> mode.expenseId
                is EditorMode.Duplicate -> mode.sourceId
                EditorMode.New -> return@launch
            }
            val source = expenses.get(sourceId)
            if (source == null) {
                form.update { it.copy(loading = false, expenseGone = true) }
                return@launch
            }
            val known = catalog.filterNotNull().first()
            val start = when (mode) {
                is EditorMode.Edit -> Form(
                    chosenDate = source.date,
                    categoryId = source.categoryId,
                    subcategoryId = source.subcategoryId,
                    methodChosen = true,
                    methodId = source.paymentMethodId,
                    keptCategoryId = source.categoryId,
                    keptSubcategoryId = source.subcategoryId,
                    keptMethodId = source.paymentMethodId,
                )
                else -> {
                    val categoryActive = known.categories.any { it.id == source.categoryId && !it.archived }
                    val subcategoryActive = known.subcategories.any { it.id == source.subcategoryId && !it.archived }
                    val methodActive = known.methods.any { it.id == source.paymentMethodId && !it.archived }
                    Form(
                        // F19: the copy takes today's date (not picked, so it follows the real today).
                        chosenDate = null,
                        categoryId = source.categoryId.takeIf { categoryActive },
                        subcategoryId = source.subcategoryId.takeIf { categoryActive && subcategoryActive },
                        // An archived method is not copied: the last used one is proposed instead.
                        methodChosen = methodActive || source.paymentMethodId == null,
                        methodId = source.paymentMethodId.takeIf { methodActive },
                        archivedCategoryId = source.categoryId.takeIf { !categoryActive },
                    )
                }
            }
            savedState[KEY_PREFILLED] = true
            edit {
                start.copy(
                    amount = AmountInput.fromCents(source.amountCents) ?: AmountInput(),
                    note = source.note.orEmpty(),
                    noteRevision = form.value.noteRevision + 1,
                    replaceAmountOnType = true,
                )
            }
        }
    }

    private fun buildState(f: Form, day: LocalDate, known: Catalog?): ExpenseEditorUiState {
        val base = ExpenseEditorUiState(
            mode = mode,
            amount = f.amount,
            date = f.chosenDate ?: day,
            today = day,
            selectedCategoryId = f.categoryId,
            selectedSubcategoryId = f.subcategoryId,
            note = f.note,
            noteRevision = f.noteRevision,
            subcategoryDialog = f.dialog,
            loading = f.loading,
            errors = f.errors,
            saving = f.saving,
            saveFailed = f.saveFailed,
            deleteFailed = f.deleteFailed,
            expenseGone = f.expenseGone,
            done = f.done,
        )
        if (known == null) return base

        val selectedCategory = known.categories.find { it.id == f.categoryId }
        // Archived items stay offered only if selected, or (Edit) if they are the expense's own.
        val shownCategories = setOfNotNull(f.categoryId, f.keptCategoryId)
        val shownSubcategories = setOfNotNull(f.subcategoryId, f.keptSubcategoryId)
        val activeCategories = orderByUse(
            known.categories.filter { !it.archived }, known.categoryUsage, Category::id, Category::position,
        )
        val ofCategory = known.subcategories.filter { it.categoryId == f.categoryId }
        val activeSubcategories = orderByUse(
            ofCategory.filter { !it.archived }, known.subcategoryUsage, Subcategory::id, Subcategory::position,
        )
        val methodId = effectiveMethodId(f, known)
        val selectedMethod = known.methods.find { it.id == methodId }
        val activeMethods = known.methods.filter { !it.archived }
        val shownMethods = setOfNotNull(methodId, f.keptMethodId)

        return base.copy(
            categories = known.categories.archivedAmong(shownCategories, Category::id, Category::archived) + activeCategories,
            subcategories = ofCategory.archivedAmong(shownSubcategories, Subcategory::id, Subcategory::archived) +
                activeSubcategories,
            canAddSubcategory = selectedCategory != null && !selectedCategory.archived,
            paymentMethods = paymentMethodGroups(
                known.methods.archivedAmong(shownMethods, PaymentMethod::id, PaymentMethod::archived) + activeMethods,
            ),
            selectedPaymentMethod = selectedMethod,
            archivedCategoryName = f.archivedCategoryId
                ?.takeIf { f.categoryId == null }
                ?.let { id -> known.categories.find { it.id == id }?.name },
        )
    }

    private fun effectiveMethodId(f: Form, known: Catalog?): Long? =
        if (f.methodChosen) f.methodId else known?.methods?.let(::defaultPaymentMethodId)

    private inline fun edit(transform: (Form) -> Form) {
        val f = form.updateAndGet(transform)
        savedState[KEY_AMOUNT] = f.amount.text
        savedState[KEY_REPLACE_AMOUNT] = f.replaceAmountOnType
        savedState[KEY_DATE] = f.chosenDate?.toEpochDay()
        savedState[KEY_CATEGORY] = f.categoryId
        savedState[KEY_SUBCATEGORY] = f.subcategoryId
        savedState[KEY_METHOD_CHOSEN] = f.methodChosen
        savedState[KEY_METHOD] = f.methodId
        savedState[KEY_NOTE] = f.note
        savedState[KEY_ARCHIVED_CATEGORY] = f.archivedCategoryId
        savedState[KEY_KEPT_CATEGORY] = f.keptCategoryId
        savedState[KEY_KEPT_SUBCATEGORY] = f.keptSubcategoryId
        savedState[KEY_KEPT_METHOD] = f.keptMethodId
    }

    /** User input: ignored while Edit/Duplicate is still reading the expense, which would overwrite it. */
    private inline fun input(transform: (Form) -> Form) {
        if (form.value.loading) return
        edit(transform)
    }

    private fun restoreForm(): Form = Form(
        amount = AmountInput(savedState.get<String>(KEY_AMOUNT).orEmpty()),
        replaceAmountOnType = savedState.get<Boolean>(KEY_REPLACE_AMOUNT) ?: false,
        chosenDate = savedState.get<Long>(KEY_DATE)?.let(LocalDate::ofEpochDay),
        categoryId = savedState.get<Long>(KEY_CATEGORY),
        subcategoryId = savedState.get<Long>(KEY_SUBCATEGORY),
        methodChosen = savedState.get<Boolean>(KEY_METHOD_CHOSEN) ?: false,
        methodId = savedState.get<Long>(KEY_METHOD),
        note = savedState.get<String>(KEY_NOTE).orEmpty(),
        archivedCategoryId = savedState.get<Long>(KEY_ARCHIVED_CATEGORY),
        keptCategoryId = savedState.get<Long>(KEY_KEPT_CATEGORY),
        keptSubcategoryId = savedState.get<Long>(KEY_KEPT_SUBCATEGORY),
        keptMethodId = savedState.get<Long>(KEY_KEPT_METHOD),
    )

    companion object {
        private const val KEY_AMOUNT = "amount"
        private const val KEY_REPLACE_AMOUNT = "replaceAmountOnType"
        private const val KEY_DATE = "dateEpochDay"
        private const val KEY_CATEGORY = "categoryId"
        private const val KEY_SUBCATEGORY = "subcategoryId"
        private const val KEY_METHOD_CHOSEN = "paymentMethodChosen"
        private const val KEY_METHOD = "paymentMethodId"
        private const val KEY_NOTE = "note"
        private const val KEY_ARCHIVED_CATEGORY = "archivedCategoryId"
        private const val KEY_PREFILLED = "prefilled"
        private const val KEY_KEPT_CATEGORY = "keptCategoryId"
        private const val KEY_KEPT_SUBCATEGORY = "keptSubcategoryId"
        private const val KEY_KEPT_METHOD = "keptPaymentMethodId"

        fun factory(container: AppContainer, mode: EditorMode): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ExpenseEditorViewModel(
                    mode = mode,
                    expenses = container.expenseRepository,
                    categories = container.categoryRepository,
                    paymentMethods = container.paymentMethodRepository,
                    recentlyDeleted = container.recentlyDeleted,
                    clock = container.clock,
                    savedState = createSavedStateHandle(),
                )
            }
        }
    }
}

/** The archived items whose id is in [ids], in list order: shown before the active ones. */
private inline fun <T> List<T>.archivedAmong(ids: Set<Long>, id: (T) -> Long, archived: (T) -> Boolean): List<T> =
    filter { archived(it) && id(it) in ids }
