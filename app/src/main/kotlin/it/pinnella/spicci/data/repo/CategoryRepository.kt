package it.pinnella.spicci.data.repo

import androidx.room3.withWriteTransaction
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.CategoryEntity
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.validation.isNameAvailable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface CreateCategoryResult {
    data class Created(val id: Long) : CreateCategoryResult

    /** Another active category already has this name (case and outer spaces ignored). */
    data object NameTaken : CreateCategoryResult
}

class CategoryRepository(private val db: AppDatabase) {
    private val dao = db.categoryDao()

    /** Every category, archived included, ordered by position. */
    fun observeAll(): Flow<List<Category>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    /** The categories offered when entering an expense, ordered by position. */
    fun observeActive(): Flow<List<Category>> = dao.observeActive().map { list -> list.map { it.toDomain() } }

    suspend fun count(): Int = dao.count()

    /**
     * Creates a category at the end of the list. Name check and insert run in one write
     * transaction, so two creations cannot both take the same name.
     */
    suspend fun create(name: String, colorIndex: Int, iconKey: String): CreateCategoryResult {
        require(name.isNotBlank()) { "Category name is blank" }
        require(colorIndex in 0..9) { "Colour index out of range: $colorIndex" }
        return db.withWriteTransaction {
            if (!isNameAvailable(name, dao.activeNames())) {
                CreateCategoryResult.NameTaken
            } else {
                val position = (dao.maxPosition() ?: -1) + 1
                val id = dao.insert(
                    CategoryEntity(name = name.trim(), colorIndex = colorIndex, iconKey = iconKey, position = position),
                )
                CreateCategoryResult.Created(id)
            }
        }
    }
}

private fun CategoryEntity.toDomain() = Category(
    id = id,
    name = name,
    colorIndex = colorIndex,
    iconKey = iconKey,
    position = position,
    archived = archived,
)
