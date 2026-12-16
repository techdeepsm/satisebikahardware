package com.satisebika.hardware.core.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/*
 * The on-device copy of the shop's data, so the app opens instantly and works offline.
 * It is only a cache: the server is the source of truth, so a schema change simply
 * rebuilds it (fallbackToDestructiveMigration) and the next refresh fills it again.
 */

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val nameBn: String,
    val nameEn: String,
    val iconUrl: String?,
    val sortOrder: Int,
    val hidden: Boolean,
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val nameBn: String,
    val nameEn: String,
    val descriptionBn: String,
    val descriptionEn: String,
    val brand: String?,
    val unitBn: String,
    val unitEn: String,
    val price: Double?,
    val showPrice: Boolean,
    val stock: String,
    val featured: Boolean,
    val sortOrder: Int,
    val status: String,
    val updatedAt: String?,
    /** JSON array of image URLs. */
    val imageUrlsJson: String,
    /** JSON object of attributes, as stored on the server. */
    val attributesJson: String,
    /** JSON array of this product's variants. */
    val variantsJson: String,
)

/** Small whole documents (settings, flags, home layout, banners, notices) kept as JSON. */
@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val docKey: String,
    val json: String,
)

object DocumentKeys {
    const val SETTINGS = "settings"
    const val FLAGS = "flags"
    const val SECTIONS = "sections"
    const val BANNERS = "banners"
    const val NOTICES = "notices"

    /** Written after the first successful download; until then the app shows its built-in data. */
    const val SYNCED_AT = "synced_at"
}

@Dao
abstract class CacheDao {
    @Query("SELECT * FROM categories")
    abstract fun categories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM products")
    abstract fun products(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id")
    abstract fun product(id: String): Flow<ProductEntity?>

    @Query("SELECT json FROM documents WHERE docKey = :key")
    abstract fun document(key: String): Flow<String?>

    @Query("SELECT json FROM documents WHERE docKey = :key")
    abstract suspend fun documentNow(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertCategories(rows: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertProducts(rows: List<ProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertDocuments(rows: List<DocumentEntity>)

    @Query("DELETE FROM categories")
    abstract suspend fun clearCategories()

    @Query("DELETE FROM products")
    abstract suspend fun clearProducts()

    /** Swaps in a whole new snapshot at once, so screens never see half of an update. */
    @Transaction
    open suspend fun replaceAll(
        categories: List<CategoryEntity>,
        products: List<ProductEntity>,
        documents: List<DocumentEntity>,
    ) {
        clearCategories()
        clearProducts()
        insertCategories(categories)
        insertProducts(products)
        insertDocuments(documents)
    }
}

@Database(
    entities = [CategoryEntity::class, ProductEntity::class, DocumentEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class CacheDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
}
