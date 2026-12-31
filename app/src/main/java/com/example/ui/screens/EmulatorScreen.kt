package com.example.ui.screens

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.ArcadeInputBits
import com.example.core.EngineState
import com.example.core.MameCore
import com.example.data.AspectMode
import com.example.data.EmulatorSettingsState
import com.example.data.GameEntity
import com.example.data.SaveStateEntity
import com.example.data.TouchControlProfile
import com.example.input.TouchControlsOverlay
import com.example.media.EmulatorRenderer
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeCyan
import com.example.ui.theme.ArcadeGreen
import com.example.ui.theme.ArcadeOutline
import com.example.ui.theme.ArcadeSurface
import com.example.ui.theme.ArcadeSurfaceVariant
import com.example.ui.theme.ArcadeVoid

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmulatorScreen(
    game: GameEntity?,
    engineState: EngineState,
    settings: EmulatorSettingsState,
    activeInputs: List<Int>,
    saveSlots: List<SaveStateEntity>,
    mameCore: MameCore,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
    onExit: () -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onOpenCoreInfo: () -> Unit,
    onUpdateSettings: ((EmulatorSettingsState) -> EmulatorSettingsState) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onExit() }

    val context = LocalContext.current
    val renderer = remember { EmulatorRenderer(mameCore) }
    renderer.updateSettings(settings)

    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    var showQuickSettings by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            glViewRef?.onPause()
            mameCore.clearAllInputs()
        }
    }

    val isPaused = engineState is EngineState.Paused
    val isCoreMissing = engineState is EngineState.CoreMissing || !mameCore.isCoreExecutable
    val p1Mask = activeInputs.getOrNull(0) ?: 0

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ArcadeVoid)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Real OpenGL ES 2.0 Surface (renders genuine MAME 0.139 framebuffer when compiled)
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            update = { view ->
                renderer.updateSettings(settings)
                if (isPaused) view.onPause() else view.onResume()
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("emulator_gl_surface"),
        )

        // Honest Diagnostic Panel when real MAME 0.139 native library is NOT compiled
        if (isCoreMissing) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 110.dp),
                shape = RoundedCornerShape(20.dp),
                color = ArcadeSurface.copy(alpha = 0.94f),
                border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeAmber.copy(alpha = 0.65f)),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Memory,
                        contentDescription = null,
                        tint = ArcadeAmber,
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = "Núcleo nativo MAME 0.139 ausente",
                        style = MaterialTheme.typography.titleLarge,
                        color = ArcadeAmber,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = game?.let {
                            "ROM seleccionada: ${it.displayTitle} (${it.romSetName}.${it.fileFormat.lowercase()})"
                        } ?: "Sin ROM cargada",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcadeCyan,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "AFBN MAME no simula videojuegos ni reproduce demos falsas. Puedes probar el joystick de 8 direcciones y los mandos Bluetooth/USB ahora mismo (mira el bitmask real arriba).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenCoreInfo,
                            modifier = Modifier.height(48.dp).testTag("emulator_open_core_info"),
                        ) {
                            Text("Ver requisitos NDK", color = ArcadeCyan)
                        }
                        Button(
                            onClick = onExit,
                            colors = ButtonDefaults.buttonColors(containerColor = ArcadeCoral, contentColor = ArcadeVoid),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Volver")
                        }
                    }
                }
            }
        }

        // Top Emulator Control HUD
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(ArcadeSurface.copy(alpha = 0.85f))
                    .border(1.dp, ArcadeOutline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Column {
                    Text(
                        text = game?.displayTitle ?: "AFBN MAME",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = formatInputTelemetry(p1Mask, engineState, settings.showFpsCounter),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (p1Mask != 0) ArcadeGreen else ArcadeCyan,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(ArcadeSurface.copy(alpha = 0.85f))
                    .border(1.dp, ArcadeOutline, RoundedCornerShape(14.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { if (isPaused) onResume() else onPause() },
                    modifier = Modifier.testTag("emu_pause_resume_btn"),
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        contentDescription = if (isPaused) "Reanudar" else "Pausar",
                        tint = ArcadeCyan,
                    )
                }
                IconButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("emu_reset_btn"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Reiniciar", tint = ArcadeAmber)
                }
                IconButton(
                    onClick = { showSaveDialog = true },
                    modifier = Modifier.testTag("emu_saves_btn"),
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = "Guardar/Cargar estado", tint = ArcadeGreen)
                }
                IconButton(
                    onClick = { showQuickSettings = true },
                    modifier = Modifier.testTag("emu_quick_settings_btn"),
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = "Configuración rápida", tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(
                    onClick = onExit,
                    modifier = Modifier.testTag("emu_exit_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ExitToApp, contentDescription = "Salir", tint = ArcadeCoral)
                }
            }
        }

        // Real Multi-Touch 8-Way Arcade Controls
        TouchControlsOverlay(
            settings = settings,
            onDirectionChange = { mask -> mameCore.setDirectionMask(0, mask) },
            onButtonChange = { bit, pressed -> mameCore.setInputBit(0, bit, pressed) },
            onClearAll = { mameCore.clearAllInputs() },
        )
    }

    // Save/Load State Sheet
    if (showSaveDialog && game != null) {
        ModalBottomSheet(
            onDismissRequest = { showSaveDialog = false },
            containerColor = ArcadeSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Estados guardados • ${game.displayTitle}", style = MaterialTheme.typography.headlineSmall)
                if (!mameCore.isSaveStateSupported(game)) {
                    Text(
                        "Los guardados requieren el núcleo MAME 0.139 compilado y un controlador con bandera GAME_SUPPORTS_SAVE. No se crean archivos falsos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ArcadeAmber,
                    )
                }
                for (slot in 1..4) {
                    val existing = saveSlots.firstOrNull { it.slot == slot }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ArcadeSurfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeOutline),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Ranura $slot", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (existing != null) "Guardado real (${existing.fileSizeBytes} B)" else "Vacía",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onSaveSlot(slot) },
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Guardar")
                                }
                                OutlinedButton(
                                    onClick = { onLoadSlot(slot) },
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Cargar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick Settings Sheet
    if (showQuickSettings) {
        ModalBottomSheet(
            onDismissRequest = { showQuickSettings = false },
            containerColor = ArcadeSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Configuración rápida", style = MaterialTheme.typography.headlineSmall)
                Text("Relación de aspecto", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AspectMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.aspectMode == mode,
                            onClick = { onUpdateSettings { it.copy(aspectMode = mode) } },
                            label = { Text(mode.label.substringBefore(" ")) },
                        )
                    }
                }
                Text("Perfil de controles táctiles", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TouchControlProfile.entries.forEach { profile ->
                        FilterChip(
                            selected = settings.touchProfile == profile,
                            onClick = { onUpdateSettings { it.copy(touchProfile = profile) } },
                            label = { Text(profile.label.substringBefore(" ")) },
                        )
                    }
                }
                QuickSwitchRow("Controles táctiles", settings.showTouchControls) { checked ->
                    onUpdateSettings { it.copy(showTouchControls = checked) }
                }
                QuickSwitchRow("Filtro CRT", settings.crtFilter) { checked ->
                    onUpdateSettings { it.copy(crtFilter = checked) }
                }
                QuickSwitchRow("Líneas de escaneo", settings.scanlines) { checked ->
                    onUpdateSettings { it.copy(scanlines = checked) }
                }
                QuickSwitchRow("Suavizado lineal", settings.linearSmoothing) { checked ->
                    onUpdateSettings { it.copy(linearSmoothing = checked) }
                }
                Text("Opacidad táctil: ${(settings.touchOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = settings.touchOpacity,
                    onValueChange = { v -> onUpdateSettings { it.copy(touchOpacity = v) } },
                    valueRange = 0.25f..1f,
                )
                Text("Brillo: ${(settings.brightness * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = settings.brightness,
                    onValueChange = { v -> onUpdateSettings { it.copy(brightness = v) } },
                    valueRange = 0.6f..1.4f,
                )
            }
        }
    }
}

@Composable
private fun QuickSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun formatInputTelemetry(mask: Int, state: EngineState, showFps: Boolean): String {
    val active = mutableListOf<String>()
    if ((mask and ArcadeInputBits.UP) != 0) active.add("↑")
    if ((mask and ArcadeInputBits.DOWN) != 0) active.add("↓")
    if ((mask and ArcadeInputBits.LEFT) != 0) active.add("←")
    if ((mask and ArcadeInputBits.RIGHT) != 0) active.add("→")
    if ((mask and ArcadeInputBits.BTN_A) != 0) active.add("A")
    if ((mask and ArcadeInputBits.BTN_B) != 0) active.add("B")
    if ((mask and ArcadeInputBits.BTN_C) != 0) active.add("C")
    if ((mask and ArcadeInputBits.BTN_D) != 0) active.add("D")
    if ((mask and ArcadeInputBits.BTN_E) != 0) active.add("E")
    if ((mask and ArcadeInputBits.BTN_F) != 0) active.add("F")
    if ((mask and ArcadeInputBits.COIN) != 0) active.add("COIN")
    if ((mask and ArcadeInputBits.SELECT) != 0) active.add("SEL")
    if ((mask and ArcadeInputBits.START) != 0) active.add("START")

    val fpsLabel = if (showFps && state is EngineState.Running) "${state.fps.toInt()} FPS • " else ""
    return if (active.isEmpty()) {
        "${fpsLabel}Entrada P1: reposo"
    } else {
        "${fpsLabel}P1: ${active.joinToString("+")}"
    }
}
