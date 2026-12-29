package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_records", primaryKeys = ["collection", "id"])
data class LocalRecordEntity(
    val collection: String,
    val id: String,
    val payloadJson: String,
    val updatedAtMs: Long
)

@Dao
interface LocalRecordDao {
    @Query("SELECT * FROM local_records WHERE collection = :collection ORDER BY updatedAtMs DESC")
    fun observeCollection(collection: String): Flow<List<LocalRecordEntity>>

    @Query("SELECT * FROM local_records WHERE collection = :collection AND id = :id LIMIT 1")
    fun observeById(collection: String, id: String): Flow<LocalRecordEntity?>

    @Query("SELECT * FROM local_records WHERE collection = :collection AND id = :id LIMIT 1")
    suspend fun getById(collection: String, id: String): LocalRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalRecordEntity)

    @Query("DELETE FROM local_records WHERE collection = :collection AND id = :id")
    suspend fun delete(collection: String, id: String)
}

@Database(entities = [LocalRecordEntity::class], version = 1, exportSchema = false)
abstract class LocalGetroDatabase : RoomDatabase() {
    abstract fun recordDao(): LocalRecordDao

    companion object {
        @Volatile
        private var INSTANCE: LocalGetroDatabase? = null

        fun getInstance(context: Context): LocalGetroDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalGetroDatabase::class.java,
                    "getro_local.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
    }
}
