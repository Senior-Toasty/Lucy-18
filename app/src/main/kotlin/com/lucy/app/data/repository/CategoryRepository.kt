package com.lucy.app.data.repository

import androidx.room.withTransaction
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.core.time.SystemClockProvider
import com.lucy.app.data.cloud.NoOpSyncOutboxRecorder
import com.lucy.app.data.cloud.SyncOutboxRecorder
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.CategoryDao
import com.lucy.app.data.local.CategoryEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepository @Inject constructor(
    private val db: AppDatabase,
    private val categoryDao: CategoryDao,
    private val syncOutboxRecorder: SyncOutboxRecorder = NoOpSyncOutboxRecorder,
    private val clockProvider: ClockProvider = SystemClockProvider(),
) {
    fun observeCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    suspend fun createCategory(
        name: String,
        icon: String,
        colorHex: String,
    ): AppResult<CategoryEntity> {
        val cleanName = name.trim()
        val cleanIcon = icon.trim()
        val cleanColor = normalizeHexColor(colorHex)
            ?: return AppResult.Failure(AppError.Validation("Choose a valid category color."))

        if (cleanName.isEmpty()) {
            return AppResult.Failure(AppError.Validation("Category name cannot be empty."))
        }
        if (cleanName.length > MAX_CATEGORY_NAME_LEN) {
            return AppResult.Failure(
                AppError.Validation("Category name must be at most $MAX_CATEGORY_NAME_LEN characters."),
            )
        }
        if (cleanIcon.isEmpty()) {
            return AppResult.Failure(AppError.Validation("Pick an icon for the category."))
        }

        return try {
            val duplicate = categoryDao.findByNameIgnoreCase(cleanName)
            if (duplicate != null) {
                return AppResult.Failure(
                    AppError.Validation("A category named \"$cleanName\" already exists."),
                )
            }
            val nextOrder = categoryDao.getMaxSortOrder() + 1
            val nowMs = clockProvider.nowEpochMs()
            val entity = CategoryEntity(
                id = "cat_${UUID.randomUUID()}",
                name = cleanName,
                icon = cleanIcon,
                color = cleanColor,
                isDefault = false,
                sortOrder = nextOrder,
            )
            db.withTransaction {
                categoryDao.insert(entity)
                syncOutboxRecorder.recordCategoryUpsertInTx(entity, nowMs)
            }
            syncOutboxRecorder.notifyMutationCommitted()
            AppResult.Success(entity)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to create category."))
        }
    }

    suspend fun updateCategory(
        id: String,
        name: String,
        icon: String,
        colorHex: String,
    ): AppResult<CategoryEntity> {
        val cleanName = name.trim()
        val cleanIcon = icon.trim()
        val cleanColor = normalizeHexColor(colorHex)
            ?: return AppResult.Failure(AppError.Validation("Choose a valid category color."))

        if (cleanName.isEmpty()) {
            return AppResult.Failure(AppError.Validation("Category name cannot be empty."))
        }
        if (cleanName.length > MAX_CATEGORY_NAME_LEN) {
            return AppResult.Failure(
                AppError.Validation("Category name must be at most $MAX_CATEGORY_NAME_LEN characters."),
            )
        }
        if (cleanIcon.isEmpty()) {
            return AppResult.Failure(AppError.Validation("Pick an icon for the category."))
        }

        return try {
            val existing = categoryDao.getById(id)
                ?: return AppResult.Failure(AppError.Persistence("Category not found."))
            val duplicate = categoryDao.findByNameIgnoreCase(cleanName)
            if (duplicate != null && duplicate.id != id) {
                return AppResult.Failure(
                    AppError.Validation("A category named \"$cleanName\" already exists."),
                )
            }
            val nowMs = clockProvider.nowEpochMs()
            val updated = existing.copy(
                name = cleanName,
                icon = cleanIcon,
                color = cleanColor,
            )
            db.withTransaction {
                categoryDao.update(updated)
                syncOutboxRecorder.recordCategoryUpsertInTx(updated, nowMs)
            }
            syncOutboxRecorder.notifyMutationCommitted()
            AppResult.Success(updated)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to update category."))
        }
    }

    suspend fun deleteCategory(id: String): AppResult<Unit> {
        return try {
            val existing = categoryDao.getById(id)
                ?: return AppResult.Failure(AppError.Persistence("Category not found."))
            if (existing.isDefault) {
                return AppResult.Failure(
                    AppError.Validation("Default categories cannot be deleted."),
                )
            }
            val nowMs = clockProvider.nowEpochMs()
            db.withTransaction {
                categoryDao.deleteById(id)
                syncOutboxRecorder.recordCategoryDeleteInTx(id, existing.name, nowMs)
            }
            syncOutboxRecorder.notifyMutationCommitted()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to delete category."))
        }
    }

    private fun normalizeHexColor(raw: String): String? {
        val trimmed = raw.trim()
        return if (HEX_COLOR_REGEX.matches(trimmed)) trimmed.lowercase() else null
    }

    private companion object {
        const val MAX_CATEGORY_NAME_LEN = 40
        val HEX_COLOR_REGEX = Regex("""^#[0-9a-fA-F]{6}$""")
    }
}
