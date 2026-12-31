package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.CoreDiagnostics
import com.example.data.GameEntity
import com.example.input.ConnectedController
import com.example.ui.components.CompatibilityBadge
import com.example.ui.components.CoreStatusBanner
import com.example.ui.components.StatTile
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeCyan
import com.example.ui.theme.ArcadeGreen
import com.example.ui.theme.ArcadeOutline
import com.example.ui.theme.ArcadeSurface
import com.example.ui.theme.ArcadeSurfaceVariant
import com.example.ui.theme.ArcadeVoid

@Composable
fun HomeScreen(
    games: List<GameEntity>,
    favorites: List<GameEntity>,
    recent: List<GameEntity>,
    controllers: List<ConnectedController>,
    diagnostics: CoreDiagnostics,
    onImportFile: () -> Unit,
    onImportFolder: () -> Unit,
    onNavigateLibrary: () -> Unit,
    onNavigateFavorites: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateInfo: () -> Unit,
    onLaunchGame: (GameEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_arcade_hero)
    } else null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Brand Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, ArcadeOutline, RoundedCornerShape(22.dp)),
            ) {
                AsyncImage(
                    model = R.drawable.img_arcade_hero,
                    contentDescription = "Cabina arcade AFBN MAME",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ArcadeVoid.copy(alpha = 0.94f),
                                    ArcadeVoid.copy(alpha = 0.65f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(0.70f)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Text(
                        text = "MOTOR MAME 0.139 • ANDROID",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ArcadeCyan,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "AFBN MAME",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Arquitectura arcade nativa con SAF, OpenGL ES, audio PCM y mandos Bluetooth/USB.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Honest Core Status Banner
        item {
            CoreStatusBanner(
                isCoreCompiled = diagnostics.libraryLoaded,
                onInspectCore = onNavigateInfo,
                modifier = Modifier.testTag("home_core_status_banner"),
            )
        }

        // Quick Import Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onImportFile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcadeCyan,
                        contentColor = ArcadeVoid,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("home_import_file_btn"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Importar ROM", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onImportFolder,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("home_import_folder_btn"),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeOutline),
                ) {
                    Icon(
                        Icons.Outlined.CreateNewFolder,
                        contentDescription = null,
                        tint = ArcadeAmber,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Carpeta",
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Stats Overview Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatTile(
                    value = games.size.toString(),
                    label = "ROMs indexadas",
                    accent = ArcadeCyan,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    value = favorites.size.toString(),
                    label = "Favoritos",
                    accent = ArcadeAmber,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    value = controllers.size.toString(),
                    label = "Mandos activos",
                    accent = if (controllers.isNotEmpty()) ArcadeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Recently Played Section
        if (recent.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Últimos ejecutados",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent.take(8), key = { it.id }) { game ->
                        Surface(
                            modifier = Modifier
                                .width(200.dp)
                                .clickable { onLaunchGame(game) }
                                .testTag("recent_game_card_${game.romSetName}"),
                            shape = RoundedCornerShape(16.dp),
                            color = ArcadeSurfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeOutline),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                CompatibilityBadge(status = game.compatibilityStatus)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = game.displayTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${game.arcadeSystem} • ${game.year}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Module Grid
        item {
            Text(
                text = "Panel arcade",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile("Biblioteca", "Buscar y filtrar", Icons.Outlined.SportsEsports, ArcadeCyan, onNavigateLibrary, Modifier.weight(1f), "tile_library")
                    QuickTile("Favoritos", "${favorites.size} marcadas", Icons.Outlined.FavoriteBorder, ArcadeAmber, onNavigateFavorites, Modifier.weight(1f), "tile_favorites")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile("Historial", "Actividad reciente", Icons.Outlined.History, ArcadeGreen, onNavigateHistory, Modifier.weight(1f), "tile_history")
                    QuickTile("Ajustes", "Vídeo, audio y mandos", Icons.Outlined.Tune, ArcadeCoral, onNavigateSettings, Modifier.weight(1f), "tile_settings")
                }
                QuickTile("Información del núcleo", "Estado real MAME 0.139, NDK y licencias", Icons.Outlined.Info, ArcadeCyan, onNavigateInfo, Modifier.fillMaxWidth(), "tile_core_info")
            }
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = ArcadeSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeOutline),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
