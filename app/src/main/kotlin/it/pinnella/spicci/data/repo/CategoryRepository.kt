package it.pinnella.spicci.data.repo

import androidx.room3.withWriteTransaction
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.CategoryEntity
import it.pinnella.spicci.data.db.SubcategoryEntity
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.model.Subcategory
import it.pinnella.spicci.domain.validation.areNamesDistinct
import it.pinnella.spicci.domain.validation.isNameAvailable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface CreateCategoryResult {
    data class Created(val id: Long) : CreateCategoryResult

    /** Another active category already has this name (case and outer spaces ignored). */
    data object NameTaken : CreateCategoryResult
}

sealed interface CreateSubcategoryResult {
    data class Created(val id: Long) : CreateSubcategoryResult

    /** Another active subcategory of the same category already has this name. */
    data object NameTaken : CreateSubcategoryResult
}

class CategoryRepository(private val db: AppDatabase) {
    private val dao = db.categoryDao()

    /** Every category, archived included, ordered by position. */
    fun observeAll(): Flow<List<Category>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    /** The categories offered when entering an expense, ordered by position. */
    fun observeActive(): Flow<List<Category>> = dao.observeActive().map { list -> list.map { it.toDomain() } }

    /** Every subcategory, archived included, by category and position. */
    fun observeAllSubcategories(): Flow<List<Subcategory>> =
        dao.observeAllSubcategories().map { list -> list.map { it.toDomain() } }

    suspend fun count(): Int = dao.count()

    /**
     * Creates a category at the end of the list, with its optional subcategories in the order given.
     * Name checks and inserts run in one write transaction, so two creations cannot both take the
     * same name and a failure leaves nothing behind.
     */
    suspend fun create(
        name: String,
        colorIndex: Int,
        iconKey: String,
        subcategoryNames: List<String> = emptyList(),
    ): CreateCategoryResult {
        require(name.isNotBlank()) { "Category name is blank" }
        require(colorIndex in 0..9) { "Colour index out of range: $colorIndex" }
        require(subcategoryNames.none { it.isBlank() }) { "Subcategory name is blank" }
        require(areNamesDistinct(subcategoryNames)) { "Subcategory names repeat: $subcategoryNames" }
        return db.withWriteTransaction {
            if (!isNameAvailable(name, dao.activeNames())) {
                CreateCategoryResult.NameTaken
            } else {
                val position = (dao.maxPosition() ?: -1) + 1
                val id = dao.insert(
                    CategoryEntity(name = name.trim(), colorIndex = colorIndex, iconKey = iconKey, position = position),
                )
                subcategoryNames.forEachIndexed { index, subName ->
                    dao.insertSubcategory(SubcategoryEntity(categoryId = id, name = subName.trim(), position = index))
                }
                CreateCategoryResult.Created(id)
            }
        }
    }

    /** Adds a subcategory at the end of [categoryId]'s list. The name is unique among its active ones. */
    suspend fun createSubcategory(categoryId: Long, name: String): CreateSubcategoryResult {
        require(name.isNotBlank()) { "Subcategory name is blank" }
        return db.withWriteTransaction {
            if (!isNameAvailable(name, dao.activeSubcategoryNames(categoryId))) {
                CreateSubcategoryResult.NameTaken
            } else {
                val position = (dao.maxSubcategoryPosition(categoryId) ?: -1) + 1
                val id = dao.insertSubcategory(
                    SubcategoryEntity(categoryId = categoryId, name = name.trim(), position = position),
                )
                CreateSubcategoryResult.Created(id)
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

private fun SubcategoryEntity.toDomain() = Subcategory(
    id = id,
    categoryId = categoryId,
    name = name,
    position = position,
    archived = archived,
)
