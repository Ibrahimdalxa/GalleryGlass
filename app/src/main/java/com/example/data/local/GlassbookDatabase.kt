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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorites(entities: List<FavoriteMediaEntity>)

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

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey val vaultId: String,
    val originalMediaId: Long,
    val mediaType: String,
    val title: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val durationMs: Long,
    val dateTakenMillis: Long,
    val bucketName: String,
    val originalRelativePath: String,
    val storedFileName: String,
    val isEncrypted: Boolean = false,
    val lockedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY lockedAtMillis DESC")
    fun observeVaultItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE vaultId = :vaultId LIMIT 1")
    suspend fun getVaultItem(vaultId: String): VaultItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultItem(entity: VaultItemEntity)

    @Query("DELETE FROM vault_items WHERE vaultId = :vaultId")
    suspend fun deleteVaultItem(vaultId: String)
}

@Database(
    entities = [FavoriteMediaEntity::class, HiddenMediaEntity::class, VaultItemEntity::class],
    version = 3,
    exportSchema = false
)
abstract class GlassbookDatabase : RoomDatabase() {
    abstract fun favoritePhotoDao(): FavoritePhotoDao
    abstract fun vaultDao(): VaultDao

    companion object {
        @Volatile
        private var INSTANCE: GlassbookDatabase? = null

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vault_items` (
                        `vaultId` TEXT NOT NULL,
                        `originalMediaId` INTEGER NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `dateTakenMillis` INTEGER NOT NULL,
                        `bucketName` TEXT NOT NULL,
                        `originalRelativePath` TEXT NOT NULL,
                        `storedFileName` TEXT NOT NULL,
                        `isEncrypted` INTEGER NOT NULL,
                        `lockedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`vaultId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): GlassbookDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    GlassbookDatabase::class.java,
                    "glassbook_local.db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
