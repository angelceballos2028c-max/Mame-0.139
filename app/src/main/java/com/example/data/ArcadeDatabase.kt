package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(
    tableName = "games",
    indices = [
        Index(value = ["romSetName"]),
        Index(value = ["contentHash"]),
        Index(value = ["uriString"], unique = true),
    ],
)
data class GameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val romSetName: String,
    val displayTitle: String,
    val manufacturer: String,
    val year: String,
    val arcadeSystem: String,
    val parentRomSet: String?,
    val requiredBios: String?,
    val fileFormat: String, // ZIP or CHD
    val fileName: String,
    val fileSizeBytes: Long,
    val uriString: String,
    val contentHash: String,
    val entryCount: Int,
    val crcSummary: String,
    val compatibilityStatus: String, // PENDING_CORE_AUDIT, VERIFIED, MISSING_BIOS, INCOMPLETE, INVALID_ARCHIVE, UNSUPPORTED_VERSION, CHD_DETECTED
    val statusDetail: String,
    val missingEntries: String,
    val coverUri: String?,
    val isFavorite: Boolean = false,
    val isDuplicate: Boolean = false,
    val supportsSaveState: Boolean = false,
    val controlProfile: String = "CLASSIC_4",
    val lastPlayedAt: Long? = null,
    val playCount: Int = 0,
    val importedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameId: Long,
    val romSetName: String,
    val displayTitle: String,
    val action: String, // LAUNCH_ATTEMPT, INSPECTED, CORE_MISSING
    val timestamp: Long = System.currentTimeMillis(),
    val note: String,
)

@Entity(
    tableName = "save_states",
    indices = [Index(value = ["gameId", "slot"], unique = true)],
)
data class SaveStateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameId: Long,
    val romSetName: String,
    val slot: Int,
    val stateFilePath: String,
    val thumbnailPath: String?,
    val savedAt: Long,
    val fileSizeBytes: Long,
)

@Entity(
    tableName = "gamepad_mappings",
    indices = [Index(value = ["playerIndex", "arcadeAction"], unique = true)],
)
data class GamepadMappingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playerIndex: Int,
    val arcadeAction: String,
    val keyCode: Int,
    val deviceDescriptor: String = "ANY",
)

@Database(
    entities = [
        GameEntity::class,
        PlayHistoryEntity::class,
        SaveStateEntity::class,
        GamepadMappingEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ArcadeDatabase : RoomDatabase() {
    abstract fun arcadeDao(): ArcadeDao

    companion object {
        @Volatile
        private var INSTANCE: ArcadeDatabase? = null

        fun getInstance(context: Context): ArcadeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArcadeDatabase::class.java,
                    "afbn_mame.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
