package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.GameEntity
import com.example.data.LibrarySortMode
import com.example.ui.LibraryFilter
import com.example.ui.LibraryUiState
import com.example.ui.components.ArcadeEmptyState
import com.example.ui.components.CompatibilityBadge
import com.example.ui.components.formatFileSize
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeCyan
import com.example.ui.theme.ArcadeOutline
import com.example.ui.theme.ArcadeSurface
import com.example.ui.theme.ArcadeSurfaceVariant
import com.example.ui.theme.ArcadeVoid

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameLibraryScreen(
    state: LibraryUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (LibraryFilter) -> Unit,
    onSortChange: (LibrarySortMode) -> Unit,
    onImportFile: () -> Unit,
    onImportFolder: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onToggleFavorite: (GameEntity) -> Unit,
    onAssignCover: (GameEntity, Uri) -> Unit,
    onDeleteGame: (GameEntity) -> Unit,
    onLaunchGame: (GameEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedDetailGame by remember { mutableStateOf<GameEntity?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var pendingCoverGame by remember { mutableStateOf<GameEntity?>(null) }

    // Zero-permission Android Photo Picker for optional user-selected local covers
    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val target = pendingCoverGame
        if (uri != null && target != null) {
            onAssignCover(target, uri)
            if (selectedDetailGame?.id == target.id) {
                selectedDetailGame = target.copy(coverUri = uri.toString())
            }
        }
        pendingCoverGame = null
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Biblioteca Arcade",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${state.games.size} de ${state.totalCount} ROMs mostradas",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row {
                IconButton(
                    onClick = onRefreshLibrary,
                    modifier = Modifier.testTag("library_refresh_btn"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Actualizar biblioteca", tint = ArcadeCyan)
                }
                Box {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier.testTag("library_sort_btn"),
                    ) {
                        Icon(Icons.Outlined.Sort, contentDescription = "Ordenar", tint = ArcadeAmber)
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        containerColor = ArcadeSurfaceVariant,
                    ) {
                        LibrarySortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        mode.label,
                                        color = if (mode == state.sortMode) ArcadeCyan else MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                onClick = {
                                    onSortChange(mode)
                                    showSortMenu = false
                                },
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onImportFile,
                    modifier = Modifier.testTag("library_import_file_btn"),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = "Importar archivo ROM", tint = ArcadeCyan)
                }
                IconButton(
                    onClick = onImportFolder,
                    modifier = Modifier.testTag("library_import_folder_btn"),
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Importar carpeta ROMs", tint = ArcadeAmber)
                }
            }
        }

        if (state.isImporting) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = ArcadeCyan,
                trackColor = ArcadeSurfaceVariant,
            )
        }

        // Search Field
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            placeholder = { Text("Buscar ROM, título o fabricante…") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ArcadeCyan,
                unfocusedBorderColor = ArcadeOutline,
                focusedContainerColor = ArcadeSurface,
                unfocusedContainerColor = ArcadeSurface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("library_search_input"),
        )

        Spacer(Modifier.height(10.dp))

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LibraryFilter.entries) { filter ->
                val selected = filter == state.filter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ArcadeCyan.copy(alpha = 0.2f),
                        selectedLabelColor = ArcadeCyan,
                        containerColor = ArcadeSurface,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ArcadeOutline,
                        selectedBorderColor = ArcadeCyan,
                    ),
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (state.games.isEmpty()) {
            ArcadeEmptyState(
                title = if (state.totalCount == 0) "Tu biblioteca arcade está vacía" else "Sin coincidencias",
                subtitle = if (state.totalCount == 0) {
                    "Importa tus archivos ZIP o CHD mediante Storage Access Framework. Los originales nunca se modifican ni descomprimen."
                } else {
                    "Prueba a cambiar el filtro o los términos de búsqueda."
                },
                actionLabel = if (state.totalCount == 0) "Importar ROM (ZIP / CHD)" else null,
                onAction = if (state.totalCount == 0) onImportFile else null,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.games, key = { it.id }) { game ->
                    GameLibraryCard(
                        game = game,
                        onOpen = { onLaunchGame(game) },
                        onInspect = { selectedDetailGame = game },
                        onToggleFavorite = { onToggleFavorite(game) },
                    )
                }
            }
        }
    }

    // Detail Bottom Sheet
    val detail = selectedDetailGame
    if (detail != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedDetailGame = null },
            containerColor = ArcadeSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GameCoverThumb(detail, size = 64.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(detail.displayTitle, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${detail.manufacturer} • ${detail.year}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompatibilityBadge(detail.compatibilityStatus)
                    if (detail.isDuplicate) {
                        CompatibilityBadge(status = "INCOMPLETE")
                    }
                }
                HorizontalDivider(color = ArcadeOutline)
                DetailRow("Conjunto ROM", detail.romSetName)
                DetailRow("Archivo original", "${detail.fileName} (${formatFileSize(detail.fileSizeBytes)})")
                DetailRow("Sistema arcade", detail.arcadeSystem)
                DetailRow("Entradas ZIP / Cabecera", "${detail.entryCount} • ${detail.fileFormat}")
                DetailRow("CRC32 / Firma", detail.crcSummary)
                detail.parentRomSet?.let { DetailRow("ROM padre", it) }
                detail.requiredBios?.let { DetailRow("BIOS requerida", "$it.zip") }
                if (detail.missingEntries.isNotBlank()) {
                    DetailRow("Faltantes", detail.missingEntries)
                }
                Text(
                    text = detail.statusDetail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ArcadeAmber,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            selectedDetailGame = null
                            onLaunchGame(detail)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ArcadeCyan, contentColor = ArcadeVoid),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_launch_btn"),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Abrir en emulador")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingCoverGame = detail
                            coverPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = "Asignar carátula local")
                    }
                    OutlinedButton(
                        onClick = {
                            selectedDetailGame = null
                            onDeleteGame(detail)
                        },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Quitar referencia", tint = ArcadeCoral)
                    }
                }
            }
        }
    }
}

@Composable
fun GameLibraryCard(
    game: GameEntity,
    onOpen: () -> Unit,
    onInspect: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onInspect() }
            .testTag("game_card_${game.romSetName}"),
        shape = RoundedCornerShape(16.dp),
        color = ArcadeSurfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeOutline),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GameCoverThumb(game, size = 56.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.displayTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${game.manufacturer} • ${game.year} • ${game.arcadeSystem}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompatibilityBadge(status = game.compatibilityStatus)
                    if (game.isDuplicate) {
                        Text(
                            text = "DUP",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcadeCoral,
                        )
                    }
                    Text(
                        text = game.romSetName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("fav_btn_${game.romSetName}"),
            ) {
                Icon(
                    imageVector = if (game.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (game.isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                    tint = if (game.isFavorite) ArcadeAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onOpen,
                modifier = Modifier.testTag("play_btn_${game.romSetName}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = "Ejecutar ${game.displayTitle}",
                    tint = ArcadeCyan,
                )
            }
        }
    }
}

@Composable
private fun GameCoverThumb(game: GameEntity, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(ArcadeSurface)
            .border(1.dp, ArcadeOutline, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (!game.coverUri.isNullOrBlank()) {
            AsyncImage(
                model = Uri.parse(game.coverUri),
                contentDescription = "Carátula de ${game.displayTitle}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.SportsEsports,
                contentDescription = null,
                tint = ArcadeCyan.copy(alpha = 0.7f),
                modifier = Modifier.size(size * 0.48f),
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
