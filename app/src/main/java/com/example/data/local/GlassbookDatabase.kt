package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorite_media")
data class FavoriteMediaEntity(
    @PrimaryKey val mediaKey: String,
    val mediaId: Long,
    val mediaType: String,
    val uriString: String,
    val addedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "hidden_media")
data class HiddenMediaEntity(
    @PrimaryKey val mediaKey: String,
    val hiddenAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface FavoritePhotoDao {
    @Query("SELECT mediaKey FROM favorite_media")
    fun observeFavoriteKeys(): Flow<List<String>>

    @Query("SELECT * FROM favorite_media")
    suspend fun getAllFavorites(): List<FavoriteMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoriteMediaEntity)

    @Query("DELETE FROM favorite_media WHERE mediaKey = :mediaKey")
    suspend fun removeFavorite(mediaKey: String)

    @Query("DELETE FROM favorite_media WHERE mediaKey IN (:mediaKeys)")
    suspend fun removeFavoritesByKeys(mediaKeys: List<String>)

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_media WHERE mediaKey = :mediaKey)")
    suspend fun isFavorite(mediaKey: String): Boolean

    @Query("SELECT mediaKey FROM hidden_media")
    fun observeHiddenKeys(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hideMedia(entity: HiddenMediaEntity)
}

@Database(
    entities = [FavoriteMediaEntity::class, HiddenMediaEntity::class],
    version = 2,
    exportSchema = false
)
abstract class GlassbookDatabase : RoomDatabase() {
    abstract fun favoritePhotoDao(): FavoritePhotoDao

    companion object {
        @Volatile
        private var INSTANCE: GlassbookDatabase? = null

        fun getInstance(context: Context): GlassbookDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    GlassbookDatabase::class.java,
                    "glassbook_local.db"
                ).fallbackToDestructiveMigration(true).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
