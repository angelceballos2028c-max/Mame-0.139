package com.example.data

import kotlinx.coroutines.flow.Flow

class ArcadeRepository(private val dao: ArcadeDao) {
    val allGames: Flow<List<GameEntity>> = dao.observeAllGames()
    val favorites: Flow<List<GameEntity>> = dao.observeFavorites()
    val recentlyPlayed: Flow<List<GameEntity>> = dao.observeRecentlyPlayed()
    val history: Flow<List<PlayHistoryEntity>> = dao.observeHistory()
    val gamepadMappings: Flow<List<GamepadMappingEntity>> = dao.observeGamepadMappings()

    fun observeSaveStates(gameId: Long): Flow<List<SaveStateEntity>> = dao.observeSaveStates(gameId)

    suspend fun getGameById(id: Long): GameEntity? = dao.getGameById(id)
    suspend fun getGameByUri(uri: String): GameEntity? = dao.getGameByUri(uri)
    suspend fun getAllRomSetNames(): List<String> = dao.getAllRomSetNames()
    suspend fun countDuplicates(contentHash: String, excludeUri: String): Int =
        dao.countByContentHashExcluding(contentHash, excludeUri)

    suspend fun upsertGame(game: GameEntity): Long = dao.upsertGame(game)
    suspend fun updateGame(game: GameEntity) = dao.updateGame(game)
    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)
    suspend fun setCoverUri(id: Long, coverUri: String?) = dao.setCoverUri(id, coverUri)
    suspend fun deleteGame(id: Long) = dao.deleteGameById(id)

    suspend fun recordPlay(game: GameEntity, action: String, note: String) {
        val now = System.currentTimeMillis()
        dao.recordPlay(game.id, now)
        dao.insertHistory(
            PlayHistoryEntity(
                gameId = game.id,
                romSetName = game.romSetName,
                displayTitle = game.displayTitle,
                action = action,
                timestamp = now,
                note = note,
            ),
        )
    }

    suspend fun recordInspection(game: GameEntity, note: String) {
        dao.insertHistory(
            PlayHistoryEntity(
                gameId = game.id,
                romSetName = game.romSetName,
                displayTitle = game.displayTitle,
                action = "INSPECTED",
                timestamp = System.currentTimeMillis(),
                note = note,
            ),
        )
    }

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun upsertSaveState(meta: SaveStateEntity) = dao.upsertSaveState(meta)
    suspend fun deleteSaveState(gameId: Long, slot: Int) = dao.deleteSaveState(gameId, slot)

    suspend fun upsertGamepadMapping(mapping: GamepadMappingEntity) = dao.upsertGamepadMapping(mapping)
    suspend fun clearMappingsForPlayer(playerIndex: Int) = dao.clearMappingsForPlayer(playerIndex)
}
