package com.satisebika.hardware.core.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/*
 * Things the customer made on this phone that haven't reached the shop yet. Unlike the
 * catalogue cache this is NOT disposable: a schema change here needs a real Room migration,
 * never a destructive one, or a waiting enquiry would be lost.
 */

@Entity(tableName = "pending_enquiries")
data class PendingEnquiryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String,
    val productId: String?,
    val productName: String?,
    val quantity: String?,
    val message: String?,
    val callbackTime: String,
    val language: String,
    val createdAtMillis: Long,
    val attempts: Int = 0,
)

@Dao
abstract class OutboxDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(enquiry: PendingEnquiryEntity)

    @Query("SELECT * FROM pending_enquiries ORDER BY createdAtMillis")
    abstract suspend fun pending(): List<PendingEnquiryEntity>

    @Query("SELECT * FROM pending_enquiries WHERE id = :id")
    abstract suspend fun find(id: String): PendingEnquiryEntity?

    @Query("SELECT COUNT(*) FROM pending_enquiries")
    abstract fun observeCount(): Flow<Int>

    @Query("DELETE FROM pending_enquiries WHERE id = :id")
    abstract suspend fun delete(id: String)

    @Query("UPDATE pending_enquiries SET attempts = attempts + 1 WHERE id = :id")
    abstract suspend fun countAttempt(id: String)
}

@Database(entities = [PendingEnquiryEntity::class], version = 1, exportSchema = false)
abstract class OutboxDatabase : RoomDatabase() {
    abstract fun outboxDao(): OutboxDao
}
