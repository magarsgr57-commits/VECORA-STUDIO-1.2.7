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

@Entity(tableName = "local_projects")
data class LocalProjectEntity(
  @PrimaryKey val id: String,
  val title: String,
  val aspectRatio: String,
  val durationMs: Long,
  val clipCount: Int,
  val thumbnailUri: String?,
  val projectJson: String,
  val updatedAtMillis: Long
)

@Entity(tableName = "local_favorites")
data class LocalFavoriteEntity(
  @PrimaryKey val id: String,
  val itemType: String,
  val itemId: String,
  val itemName: String,
  val configJson: String?,
  val createdAtMillis: Long
)

@Entity(tableName = "local_exports")
data class LocalExportEntity(
  @PrimaryKey val id: String,
  val projectTitle: String,
  val resolution: String,
  val fps: Int,
  val format: String,
  val codec: String,
  val fileSizeBytes: Long,
  val durationMs: Long,
  val outputUri: String,
  val status: String,
  val createdAtMillis: Long
)

@Entity(tableName = "custom_presets")
data class CustomPresetEntity(
  @PrimaryKey val id: String,
  val presetType: String, // LUT, FILTER, TEXT
  val name: String,
  val payloadJson: String,
  val createdAtMillis: Long
)

@Dao
interface VexoraDao {
  @Query("SELECT * FROM local_projects ORDER BY updatedAtMillis DESC")
  fun observeProjects(): Flow<List<LocalProjectEntity>>

  @Query("SELECT * FROM local_projects WHERE id = :id LIMIT 1")
  suspend fun getProjectById(id: String): LocalProjectEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProject(project: LocalProjectEntity)

  @Query("DELETE FROM local_projects WHERE id = :id")
  suspend fun deleteProjectById(id: String)

  @Query("SELECT * FROM local_favorites ORDER BY createdAtMillis DESC")
  fun observeFavorites(): Flow<List<LocalFavoriteEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFavorite(favorite: LocalFavoriteEntity)

  @Query("DELETE FROM local_favorites WHERE id = :id")
  suspend fun deleteFavoriteById(id: String)

  @Query("SELECT * FROM local_exports ORDER BY createdAtMillis DESC")
  fun observeExports(): Flow<List<LocalExportEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertExport(export: LocalExportEntity)

  @Query("SELECT * FROM custom_presets ORDER BY createdAtMillis DESC")
  fun observeCustomPresets(): Flow<List<CustomPresetEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCustomPreset(preset: CustomPresetEntity)

  @Query("DELETE FROM custom_presets WHERE id = :id")
  suspend fun deleteCustomPreset(id: String)
}

@Database(
  entities = [
    LocalProjectEntity::class,
    LocalFavoriteEntity::class,
    LocalExportEntity::class,
    CustomPresetEntity::class
  ],
  version = 1,
  exportSchema = false
)
abstract class VexoraDatabase : RoomDatabase() {
  abstract fun vexoraDao(): VexoraDao

  companion object {
    @Volatile
    private var INSTANCE: VexoraDatabase? = null

    fun getInstance(context: Context): VexoraDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          VexoraDatabase::class.java,
          "vexora_studio_local.db"
        ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
      }
    }
  }
}
