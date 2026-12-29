package com.example.data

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

@Entity(tableName = "keymap_schemes")
data class SchemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val gameGenre: String,
    val description: String,
    val backdrop: String,
    val customBackdropUri: String?,
    val aspect: String,
    val overlayOpacity: Float,
    val showOverlayControls: Boolean,
    val isActive: Boolean,
    val updatedAt: Long,
    val controlsJson: String
)

@Entity(tableName = "macros")
data class MacroEntity(
    @PrimaryKey val id: String,
    val name: String,
    val triggerKey: String,
    val repeatCount: Int,
    val infiniteLoop: Boolean,
    val speedMultiplier: Float,
    val intervalMs: Long,
    val stopOnLoop: Boolean,
    val stepsJson: String,
    val createdAt: Long
)

@Entity(tableName = "game_apps")
data class GameAppEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val linkedSchemeId: String?,
    val lastLaunchedAt: Long,
    val addedAt: Long
)

@Dao
interface KeymapDao {
    @Query("SELECT * FROM keymap_schemes ORDER BY isActive DESC, updatedAt DESC")
    fun observeSchemes(): Flow<List<SchemeEntity>>

    @Query("SELECT * FROM keymap_schemes WHERE id = :id LIMIT 1")
    suspend fun getSchemeById(id: String): SchemeEntity?

    @Query("SELECT COUNT(*) FROM keymap_schemes")
    suspend fun countSchemes(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheme(entity: SchemeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchemes(entities: List<SchemeEntity>)

    @Query("UPDATE keymap_schemes SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END")
    suspend fun setActiveScheme(activeId: String)

    @Query("DELETE FROM keymap_schemes WHERE id = :id")
    suspend fun deleteSchemeById(id: String)

    @Query("SELECT * FROM macros ORDER BY createdAt DESC")
    fun observeMacros(): Flow<List<MacroEntity>>

    @Query("SELECT COUNT(*) FROM macros")
    suspend fun countMacros(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMacro(entity: MacroEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMacros(entities: List<MacroEntity>)

    @Query("DELETE FROM macros WHERE id = :id")
    suspend fun deleteMacroById(id: String)

    @Query("SELECT * FROM game_apps ORDER BY lastLaunchedAt DESC, addedAt DESC")
    fun observeGames(): Flow<List<GameAppEntity>>

    @Query("SELECT * FROM game_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getGameByPackage(packageName: String): GameAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGame(entity: GameAppEntity)

    @Query("DELETE FROM game_apps WHERE packageName = :packageName")
    suspend fun deleteGameByPackage(packageName: String)
}

@Database(
    entities = [SchemeEntity::class, MacroEntity::class, GameAppEntity::class],
    version = 5,
    exportSchema = false
)
abstract class KeymapDatabase : RoomDatabase() {
    abstract fun keymapDao(): KeymapDao

    companion object {
        @Volatile
        private var INSTANCE: KeymapDatabase? = null

        fun getInstance(context: Context): KeymapDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KeymapDatabase::class.java,
                    "keymap_studio.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
