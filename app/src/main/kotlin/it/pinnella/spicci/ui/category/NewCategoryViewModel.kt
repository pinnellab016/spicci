package it.pinnella.spicci.ui.category

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.ui.components.CategoryIcon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewCategoryUiState(
    val name: String = "",
    val colorIndex: Int = 0,
    val iconKey: String = CategoryIcon.Default.key,
    /** The name clashes with an active category: shown under the field until the name changes. */
    val nameTaken: Boolean = false,
    val saving: Boolean = false,
    /** The database refused the category: the form stays, the user can retry. */
    val createFailed: Boolean = false,
    /** Set once the category is stored: the screen closes and hands the id back. */
    val createdId: Long? = null,
) {
    val canCreate: Boolean get() = name.isNotBlank() && !saving && createdId == null
}

class NewCategoryViewModel(
    private val categories: CategoryRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NewCategoryUiState(
            name = savedState.get<String>(KEY_NAME).orEmpty(),
            colorIndex = savedState.get<Int>(KEY_COLOR) ?: 0,
            iconKey = savedState.get<String>(KEY_ICON) ?: CategoryIcon.Default.key,
        ),
    )
    val uiState: StateFlow<NewCategoryUiState> = _uiState.asStateFlow()

    init {
        // A different colour for each new category, until the user picks one.
        if (!savedState.contains(KEY_COLOR)) {
            viewModelScope.launch {
                val suggested = categories.count() % 10
                if (!savedState.contains(KEY_COLOR)) _uiState.update { it.copy(colorIndex = suggested) }
            }
        }
    }

    fun onNameChange(name: String) {
        savedState[KEY_NAME] = name
        _uiState.update { it.copy(name = name, nameTaken = false, createFailed = false) }
    }

    fun selectColor(index: Int) {
        require(index in 0..9)
        savedState[KEY_COLOR] = index
        _uiState.update { it.copy(colorIndex = index) }
    }

    fun selectIcon(key: String) {
        savedState[KEY_ICON] = key
        _uiState.update { it.copy(iconKey = key) }
    }

    fun create() {
        val state = _uiState.value
        if (!state.canCreate) return
        _uiState.update { it.copy(saving = true, createFailed = false) }
        viewModelScope.launch {
            val result = try {
                categories.create(state.name, state.colorIndex, state.iconKey)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            when (result) {
                is CreateCategoryResult.Created -> _uiState.update { it.copy(saving = false, createdId = result.id) }
                CreateCategoryResult.NameTaken -> _uiState.update { it.copy(saving = false, nameTaken = true) }
                null -> _uiState.update { it.copy(saving = false, createFailed = true) }
            }
        }
    }

    companion object {
        private const val KEY_NAME = "name"
        private const val KEY_COLOR = "colorIndex"
        private const val KEY_ICON = "iconKey"

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                NewCategoryViewModel(container.categoryRepository, createSavedStateHandle())
            }
        }
    }
}
