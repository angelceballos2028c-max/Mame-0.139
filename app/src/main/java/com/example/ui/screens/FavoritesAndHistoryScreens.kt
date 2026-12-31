package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.GameEntity
import com.example.data.PlayHistoryEntity
import com.example.ui.components.ArcadeEmptyState
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeCyan
import com.example.ui.theme.ArcadeOutline
import com.example.ui.theme.ArcadeSurfaceVariant
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FavoritesScreen(
    favorites: List<GameEntity>,
    onToggleFavorite: (GameEntity) -> Unit,
    onLaunchGame: (GameEntity) -> Unit,
    onNavigateLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = "Favoritos",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${favorites.size} máquinas marcadas",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (favorites.isEmpty()) {
            ArcadeEmptyState(
                title = "Sin favoritos aún",
                subtitle = "Marca tus ROMs favoritas en la biblioteca para acceder rápidamente desde aquí.",
                actionLabel = "Ir a Biblioteca",
                onAction = onNavigateLibrary,
                showIllustration = false,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(favorites, key = { it.id }) { game ->
                    GameLibraryCard(
                        game = game,
                        onOpen = { onLaunchGame(game) },
                        onInspect = { onLaunchGame(game) },
                        onToggleFavorite = { onToggleFavorite(game) },
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    history: List<PlayHistoryEntity>,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Historial",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${history.size} registros recientes",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (history.isNotEmpty()) {
                IconButton(
                    onClick = onClearHistory,
                    modifier = Modifier.testTag("history_clear_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = "Borrar historial",
                        tint = ArcadeCoral,
                    )
                }
            }
        }

        if (history.isEmpty()) {
            ArcadeEmptyState(
                title = "Sin historial de ejecución",
                subtitle = "Los intentos de arranque e inspecciones de ROMs aparecerán registrados aquí.",
                showIllustration = false,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(history, key = { it.id }) { item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ArcadeSurfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeOutline),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = if (item.action == "LAUNCH_OK") ArcadeCyan else ArcadeAmber,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.displayTitle} (${item.romSetName})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = item.note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${formatter.format(Date(item.timestamp))} • ${item.action}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArcadeCyan,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
