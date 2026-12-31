package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ArcadeDao {
    @Query("SELECT * FROM games ORDER BY displayTitle COLLATE NOCASE ASC")
    fun observeAllGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isFavorite = 1 ORDER BY displayTitle COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE lastPlayedAt IS NOT NULL ORDER BY lastPlayedAt DESC LIMIT 20")
    fun observeRecentlyPlayed(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id LIMIT 1")
    suspend fun getGameById(id: Long): GameEntity?

    @Query("SELECT * FROM games WHERE uriString = :uriString LIMIT 1")
    suspend fun getGameByUri(uriString: String): GameEntity?

    @Query("SELECT COUNT(*) FROM games WHERE contentHash = :hash AND uriString != :excludeUri")
    suspend fun countByContentHashExcluding(hash: String, excludeUri: String): Int

    @Query("SELECT romSetName FROM games")
    suspend fun getAllRomSetNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGame(game: GameEntity): Long

    @Update
    suspend fun updateGame(game: GameEntity)

    @Query("UPDATE games SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE games SET coverUri = :coverUri WHERE id = :id")
    suspend fun setCoverUri(id: Long, coverUri: String?)

    @Query("UPDATE games SET lastPlayedAt = :timestamp, playCount = playCount + 1 WHERE id = :id")
    suspend fun recordPlay(id: Long, timestamp: Long)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteGameById(id: Long)

    @Query("SELECT * FROM play_history ORDER BY timestamp DESC LIMIT 100")
    fun observeHistory(): Flow<List<PlayHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: PlayHistoryEntity)

    @Query("DELETE FROM play_history")
    suspend fun clearHistory()

    @Query("SELECT * FROM save_states WHERE gameId = :gameId ORDER BY slot ASC")
    fun observeSaveStates(gameId: Long): Flow<List<SaveStateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSaveState(meta: SaveStateEntity)

    @Query("DELETE FROM save_states WHERE gameId = :gameId AND slot = :slot")
    suspend fun deleteSaveState(gameId: Long, slot: Int)

    @Query("SELECT * FROM gamepad_mappings ORDER BY playerIndex ASC, arcadeAction ASC")
    fun observeGamepadMappings(): Flow<List<GamepadMappingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGamepadMapping(mapping: GamepadMappingEntity)

    @Query("DELETE FROM gamepad_mappings WHERE playerIndex = :playerIndex")
    suspend fun clearMappingsForPlayer(playerIndex: Int)
}
