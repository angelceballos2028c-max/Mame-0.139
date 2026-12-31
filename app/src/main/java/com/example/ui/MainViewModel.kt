package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.CoreDiagnostics
import com.example.core.EngineState
import com.example.core.ImportSummary
import com.example.core.MameCore
import com.example.core.RomCompatibility
import com.example.core.RomImporter
import com.example.core.RomScanner
import com.example.core.SaveStateManager
import com.example.data.ArcadeDatabase
import com.example.data.ArcadeRepository
import com.example.data.EmulatorSettings
import com.example.data.EmulatorSettingsState
import com.example.data.GameEntity
import com.example.data.GamepadMappingEntity
import com.example.data.LibrarySortMode
import com.example.data.PlayHistoryEntity
import com.example.data.SaveStateEntity
import com.example.input.ArcadeAction
import com.example.input.ConnectedController
import com.example.input.GamepadManager
import com.example.media.AudioEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
    ALL("Todas"),
    VERIFIED("Verificadas"),
    PENDING_CORE("Pend. núcleo"),
    MISSING_BIOS("Falta BIOS"),
    INCOMPLETE("Incompletas"),
    CHD("CHD"),
    INVALID("Inválidas"),
}

data class LibraryUiState(
    val query: String = "",
    val filter: LibraryFilter = LibraryFilter.ALL,
    val sortMode: LibrarySortMode = LibrarySortMode.TITLE_ASC,
    val games: List<GameEntity> = emptyList(),
    val totalCount: Int = 0,
    val isImporting: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ArcadeDatabase.getInstance(application)
    val repository = ArcadeRepository(db.arcadeDao())
    val settingsStore = EmulatorSettings(application)
    val mameCore = MameCore(application)
    val audioEngine = AudioEngine(mameCore)
    private val romScanner = RomScanner(application)
    val romImporter = RomImporter(application, repository, romScanner)
    val saveStateManager = SaveStateManager(application, repository, mameCore)
    val gamepadManager = GamepadManager(application, mameCore)

    val settings: StateFlow<EmulatorSettingsState> = settingsStore.state.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        EmulatorSettingsState(),
    )

    val allGames: StateFlow<List<GameEntity>> = repository.allGames.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val favorites: StateFlow<List<GameEntity>> = repository.favorites.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val recentlyPlayed: StateFlow<List<GameEntity>> = repository.recentlyPlayed.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val history: StateFlow<List<PlayHistoryEntity>> = repository.history.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val engineState: StateFlow<EngineState> = mameCore.engineState
    val activeInputs: StateFlow<List<Int>> = mameCore.activeInputs
    val controllers: StateFlow<List<ConnectedController>> = gamepadManager.controllers
    val remappingTarget: StateFlow<Pair<Int, ArcadeAction>?> = gamepadManager.remappingTarget
    val lastControllerEvent: StateFlow<String?> = gamepadManager.lastPressedEvent
    val coreDiagnostics: CoreDiagnostics = mameCore.diagnostics

    private val _searchQuery = MutableStateFlow("")
    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    private val _isImporting = MutableStateFlow(false)

    private val _activeGame = MutableStateFlow<GameEntity?>(null)
    val activeGame: StateFlow<GameEntity?> = _activeGame.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage = _toastMessage.asSharedFlow()

    val libraryState: StateFlow<LibraryUiState> = combine(
        allGames,
        _searchQuery,
        _selectedFilter,
        settings,
        _isImporting,
    ) { games, query, filter, currentSettings, importing ->
        val filtered = games.filter { g ->
            val matchesQuery = query.isBlank() ||
                g.displayTitle.contains(query, ignoreCase = true) ||
                g.romSetName.contains(query, ignoreCase = true) ||
                g.manufacturer.contains(query, ignoreCase = true) ||
                g.arcadeSystem.contains(query, ignoreCase = true)

            val matchesFilter = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.VERIFIED -> g.compatibilityStatus == RomCompatibility.VERIFIED
                LibraryFilter.PENDING_CORE -> g.compatibilityStatus == RomCompatibility.PENDING_CORE_AUDIT ||
                    g.compatibilityStatus == RomCompatibility.BIOS_ARCHIVE
                LibraryFilter.MISSING_BIOS -> g.compatibilityStatus == RomCompatibility.MISSING_BIOS
                LibraryFilter.INCOMPLETE -> g.compatibilityStatus == RomCompatibility.INCOMPLETE
                LibraryFilter.CHD -> g.fileFormat == "CHD" || g.compatibilityStatus == RomCompatibility.CHD_DETECTED
                LibraryFilter.INVALID -> g.compatibilityStatus == RomCompatibility.INVALID_ARCHIVE ||
                    g.compatibilityStatus == RomCompatibility.UNSUPPORTED_VERSION
            }
            matchesQuery && matchesFilter
        }
        val sorted = when (currentSettings.sortMode) {
            LibrarySortMode.TITLE_ASC -> filtered.sortedBy { it.displayTitle.lowercase() }
            LibrarySortMode.TITLE_DESC -> filtered.sortedByDescending { it.displayTitle.lowercase() }
            LibrarySortMode.YEAR_ASC -> filtered.sortedBy { it.year }
            LibrarySortMode.RECENT -> filtered.sortedByDescending { it.lastPlayedAt ?: 0L }
        }
        LibraryUiState(
            query = query,
            filter = filter,
            sortMode = currentSettings.sortMode,
            games = sorted,
            totalCount = games.size,
            isImporting = importing,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    init {
        val currentSettings = settings.value
        mameCore.initialize(
            sampleRate = currentSettings.sampleRate,
            channels = if (currentSettings.stereoAudio) 2 else 1,
            performanceMode = currentSettings.performanceMode,
        )
        viewModelScope.launch {
            repository.gamepadMappings.collect { mappings ->
                gamepadManager.applySavedMappings(mappings)
            }
        }
        gamepadManager.onRemapCaptured = { playerIdx, action, keyCode, descriptor ->
            viewModelScope.launch {
                repository.upsertGamepadMapping(
                    GamepadMappingEntity(
                        playerIndex = playerIdx,
                        arcadeAction = action.name,
                        keyCode = keyCode,
                        deviceDescriptor = descriptor,
                    ),
                )
            }
        }
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun importRomFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            val summary = romImporter.importFiles(uris)
            _isImporting.value = false
            emitImportToast(summary)
        }
    }

    fun importRomFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            val summary = romImporter.importFolder(treeUri)
            _isImporting.value = false
            emitImportToast(summary)
        }
    }

    fun refreshLibrary() {
        val current = allGames.value
        if (current.isEmpty()) {
            _toastMessage.tryEmit("No hay referencias importadas para actualizar.")
            return
        }
        viewModelScope.launch {
            _isImporting.value = true
            val summary = romImporter.rescanAll(current)
            _isImporting.value = false
            _toastMessage.tryEmit("Biblioteca actualizada: ${summary.importedCount} archivos verificados.")
        }
    }

    private fun emitImportToast(summary: ImportSummary) {
        val parts = mutableListOf("${summary.importedCount} importada(s)")
        if (summary.duplicateCount > 0) parts.add("${summary.duplicateCount} duplicada(s)")
        if (summary.missingBiosCount > 0) parts.add("${summary.missingBiosCount} falta BIOS")
        if (summary.invalidCount > 0) parts.add("${summary.invalidCount} inválida(s)")
        _toastMessage.tryEmit(parts.joinToString(" • "))
    }

    fun toggleFavorite(game: GameEntity) {
        viewModelScope.launch {
            repository.setFavorite(game.id, !game.isFavorite)
        }
    }

    fun assignLocalCover(game: GameEntity, coverUri: Uri) {
        try {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                coverUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Photo Picker may issue session-scoped URI permissions.
        }
        viewModelScope.launch {
            repository.setCoverUri(game.id, coverUri.toString())
            _toastMessage.tryEmit("Carátula local asignada a ${game.displayTitle}.")
        }
    }

    fun deleteGameReference(game: GameEntity) {
        viewModelScope.launch {
            repository.deleteGame(game.id)
            _toastMessage.tryEmit("Referencia eliminada (archivo original intacto).")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _toastMessage.tryEmit("Historial borrado.")
        }
    }

    fun openGameInEmulator(game: GameEntity) {
        _activeGame.value = game
        viewModelScope.launch {
            val gamesSnapshot = allGames.value
            val auxUris = buildMap {
                game.requiredBios?.let { biosName ->
                    gamesSnapshot.firstOrNull { it.romSetName.equals(biosName, ignoreCase = true) }
                        ?.let { put(biosName, it.uriString) }
                }
                game.parentRomSet?.let { parentName ->
                    gamesSnapshot.firstOrNull { it.romSetName.equals(parentName, ignoreCase = true) }
                        ?.let { put(parentName, it.uriString) }
                }
            }
            val code = mameCore.loadAndStartGame(game, auxUris)
            val action = when (code) {
                0 -> "LAUNCH_OK"
                -1010 -> "CORE_PARTIAL_LINK"
                else -> "CORE_MISSING"
            }
            repository.recordPlay(
                game = game,
                action = action,
                note = mameCore.statusToSpanishMessage(code),
            )
            if (code == 0 && mameCore.isCoreExecutable) {
                audioEngine.start(settings.value)
            } else {
                audioEngine.stop()
            }
        }
    }

    fun pauseEmulation() {
        mameCore.pause()
        audioEngine.pause()
    }

    fun resumeEmulation() {
        mameCore.resume()
        audioEngine.resume()
    }

    fun resetEmulation() {
        val code = mameCore.reset()
        _toastMessage.tryEmit(mameCore.statusToSpanishMessage(code))
    }

    fun closeEmulator() {
        audioEngine.stop()
        mameCore.closeGame()
        _activeGame.value = null
    }

    fun onAppPaused() {
        if (mameCore.engineState.value is EngineState.Running) {
            pauseEmulation()
        } else {
            mameCore.clearAllInputs()
            audioEngine.pause()
        }
    }

    fun onAppResumed() {
        if (_activeGame.value != null && mameCore.engineState.value is EngineState.Paused) {
            resumeEmulation()
        }
    }

    fun observeSaveStates(gameId: Long): Flow<List<SaveStateEntity>> =
        saveStateManager.observeSlots(gameId)

    fun saveStateToSlot(game: GameEntity, slot: Int) {
        viewModelScope.launch {
            val res = saveStateManager.saveToSlot(game, slot)
            _toastMessage.tryEmit(res.message)
        }
    }

    fun loadStateFromSlot(game: GameEntity, slot: Int) {
        viewModelScope.launch {
            val res = saveStateManager.loadFromSlot(game, slot)
            _toastMessage.tryEmit(res.message)
        }
    }

    fun deleteSaveSlot(game: GameEntity, slot: Int) {
        viewModelScope.launch {
            saveStateManager.deleteSlot(game, slot)
            _toastMessage.tryEmit("Ranura $slot eliminada.")
        }
    }

    fun updateSettings(transform: (EmulatorSettingsState) -> EmulatorSettingsState) {
        viewModelScope.launch {
            settingsStore.update(transform)
            val updated = settings.value
            audioEngine.updateVolume(updated.volume)
        }
    }

    fun resetGamepadMappings(playerIndex: Int) {
        viewModelScope.launch {
            repository.clearMappingsForPlayer(playerIndex)
            _toastMessage.tryEmit("Controles de Jugador ${playerIndex + 1} restablecidos.")
        }
    }

    fun showToast(msg: String) {
        _toastMessage.tryEmit(msg)
    }

    override fun onCleared() {
        audioEngine.stop()
        mameCore.closeGame()
        gamepadManager.release()
        super.onCleared()
    }
}
