package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainViewModel
import com.example.ui.screens.CoreInfoScreen
import com.example.ui.screens.EmulatorScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.GameLibraryScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AfbnMameTheme
import com.example.ui.theme.ArcadeCyan
import com.example.ui.theme.ArcadeSurface
import com.example.ui.theme.ArcadeTextSecondary
import com.example.ui.theme.ArcadeVoid
import kotlinx.coroutines.flow.flowOf

object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val FAVORITES = "favorites"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val INFO = "info"
    const val EMULATOR = "emulator"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val primaryTabs = listOf(
    NavTab(Routes.HOME, "Inicio", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab(Routes.LIBRARY, "Biblioteca", Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports),
    NavTab(Routes.FAVORITES, "Favoritos", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    NavTab(Routes.SETTINGS, "Ajustes", Icons.Filled.Tune, Icons.Outlined.Tune),
    NavTab(Routes.INFO, "Núcleo", Icons.Filled.Info, Icons.Outlined.Info),
)

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AfbnMameTheme {
                AfbnMameApp(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        viewModel.onAppPaused()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (viewModel.gamepadManager.handleKeyEvent(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (viewModel.gamepadManager.handleMotionEvent(ev)) {
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }
}

@Composable
private fun AfbnMameApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allGames by viewModel.allGames.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recent by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val activeInputs by viewModel.activeInputs.collectAsStateWithLifecycle()
    val activeGame by viewModel.activeGame.collectAsStateWithLifecycle()
    val controllers by viewModel.controllers.collectAsStateWithLifecycle()
    val remappingTarget by viewModel.remappingTarget.collectAsStateWithLifecycle()
    val lastControllerEvent by viewModel.lastControllerEvent.collectAsStateWithLifecycle()

    val saveSlotsFlow = remember(activeGame?.id) {
        activeGame?.let { viewModel.observeSaveStates(it.id) } ?: flowOf(emptyList())
    }
    val saveSlots by saveSlotsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Storage Access Framework launchers (zero broad storage permissions)
    val importFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importRomFiles(uris)
            navController.navigate(Routes.LIBRARY) { launchSingleTop = true }
        }
    }

    val importFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            viewModel.importRomFolder(uri)
            navController.navigate(Routes.LIBRARY) { launchSingleTop = true }
        }
    }

    val onImportFile = {
        importFilesLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"))
    }
    val onImportFolder = {
        importFolderLauncher.launch(null)
    }

    val isEmulatorRoute = currentRoute == Routes.EMULATOR

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp && !isEmulatorRoute

        Scaffold(
            containerColor = ArcadeVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isEmulatorRoute && !useNavRail) {
                    NavigationBar(containerColor = ArcadeSurface) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ArcadeVoid,
                                    selectedTextColor = ArcadeCyan,
                                    indicatorColor = ArcadeCyan,
                                    unselectedIconColor = ArcadeTextSecondary,
                                    unselectedTextColor = ArcadeTextSecondary,
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isEmulatorRoute) Modifier else Modifier.padding(innerPadding)),
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = ArcadeSurface) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ArcadeVoid,
                                    selectedTextColor = ArcadeCyan,
                                    indicatorColor = ArcadeCyan,
                                    unselectedIconColor = ArcadeTextSecondary,
                                    unselectedTextColor = ArcadeTextSecondary,
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                games = allGames,
                                favorites = favorites,
                                recent = recent,
                                controllers = controllers,
                                diagnostics = viewModel.coreDiagnostics,
                                onImportFile = onImportFile,
                                onImportFolder = onImportFolder,
                                onNavigateLibrary = { navController.navigate(Routes.LIBRARY) { launchSingleTop = true } },
                                onNavigateFavorites = { navController.navigate(Routes.FAVORITES) { launchSingleTop = true } },
                                onNavigateHistory = { navController.navigate(Routes.HISTORY) { launchSingleTop = true } },
                                onNavigateSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                                onNavigateInfo = { navController.navigate(Routes.INFO) { launchSingleTop = true } },
                                onLaunchGame = { game ->
                                    viewModel.openGameInEmulator(game)
                                    navController.navigate(Routes.EMULATOR) { launchSingleTop = true }
                                },
                            )
                        }
                        composable(Routes.LIBRARY) {
                            GameLibraryScreen(
                                state = libraryState,
                                onQueryChange = viewModel::setSearchQuery,
                                onFilterChange = viewModel::setFilter,
                                onSortChange = { mode -> viewModel.updateSettings { it.copy(sortMode = mode) } },
                                onImportFile = onImportFile,
                                onImportFolder = onImportFolder,
                                onRefreshLibrary = viewModel::refreshLibrary,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onAssignCover = viewModel::assignLocalCover,
                                onDeleteGame = viewModel::deleteGameReference,
                                onLaunchGame = { game ->
                                    viewModel.openGameInEmulator(game)
                                    navController.navigate(Routes.EMULATOR) { launchSingleTop = true }
                                },
                            )
                        }
                        composable(Routes.FAVORITES) {
                            FavoritesScreen(
                                favorites = favorites,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onLaunchGame = { game ->
                                    viewModel.openGameInEmulator(game)
                                    navController.navigate(Routes.EMULATOR) { launchSingleTop = true }
                                },
                                onNavigateLibrary = { navController.navigate(Routes.LIBRARY) { launchSingleTop = true } },
                            )
                        }
                        composable(Routes.HISTORY) {
                            HistoryScreen(
                                history = history,
                                onClearHistory = viewModel::clearHistory,
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                controllers = controllers,
                                remappingTarget = remappingTarget,
                                lastControllerEvent = lastControllerEvent,
                                gamepadManager = viewModel.gamepadManager,
                                onUpdateSettings = viewModel::updateSettings,
                                onRefreshControllers = { viewModel.gamepadManager.refreshConnectedControllers() },
                                onResetMappings = viewModel::resetGamepadMappings,
                            )
                        }
                        composable(Routes.INFO) {
                            CoreInfoScreen(diagnostics = viewModel.coreDiagnostics)
                        }
                        composable(Routes.EMULATOR) {
                            EmulatorScreen(
                                game = activeGame,
                                engineState = engineState,
                                settings = settings,
                                activeInputs = activeInputs,
                                saveSlots = saveSlots,
                                mameCore = viewModel.mameCore,
                                onPause = viewModel::pauseEmulation,
                                onResume = viewModel::resumeEmulation,
                                onReset = viewModel::resetEmulation,
                                onExit = {
                                    viewModel.closeEmulator()
                                    navController.popBackStack()
                                },
                                onSaveSlot = { slot -> activeGame?.let { viewModel.saveStateToSlot(it, slot) } },
                                onLoadSlot = { slot -> activeGame?.let { viewModel.loadStateFromSlot(it, slot) } },
                                onOpenCoreInfo = {
                                    viewModel.closeEmulator()
                                    navController.navigate(Routes.INFO) {
                                        popUpTo(Routes.HOME)
                                        launchSingleTop = true
                                    }
                                },
                                onUpdateSettings = viewModel::updateSettings,
                            )
                        }
                    }
                }
            }
        }
    }
}
