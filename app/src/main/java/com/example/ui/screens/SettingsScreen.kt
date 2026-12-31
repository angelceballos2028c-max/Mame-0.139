package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AspectMode
import com.example.data.EmulatorSettingsState
import com.example.data.PerformanceMode
import com.example.data.TouchControlProfile
import com.example.input.ArcadeAction
import com.example.input.ConnectedController
import com.example.input.GamepadManager
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ArcadeCyan
import com.example.ui.theme.ArcadeGreen
import com.example.ui.theme.ArcadeOutline
import com.example.ui.theme.ArcadeSurface
import com.example.ui.theme.ArcadeSurfaceVariant

@Composable
fun SettingsScreen(
    settings: EmulatorSettingsState,
    controllers: List<ConnectedController>,
    remappingTarget: Pair<Int, ArcadeAction>?,
    lastControllerEvent: String?,
    gamepadManager: GamepadManager,
    onUpdateSettings: ((EmulatorSettingsState) -> EmulatorSettingsState) -> Unit,
    onRefreshControllers: () -> Unit,
    onResetMappings: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "Ajustes",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Gráficos, audio PCM, rendimiento, controles táctiles y mandos Bluetooth/USB",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Graphics Section
        item {
            SettingsCard(title = "Gráficos y calidad de imagen") {
                Text("Relación de aspecto", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AspectMode.entries) { mode ->
                        ArcadeChip(
                            label = mode.label,
                            selected = settings.aspectMode == mode,
                            onClick = { onUpdateSettings { it.copy(aspectMode = mode) } },
                        )
                    }
                }
                Text("Rotación de pantalla", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 90, 180, 270).forEach { deg ->
                        ArcadeChip(
                            label = "$deg°",
                            selected = settings.rotationDeg == deg,
                            onClick = { onUpdateSettings { it.copy(rotationDeg = deg) } },
                        )
                    }
                }
                SwitchSetting("Suavizado lineal", "Interpolación bilineal vs píxel nítido", settings.linearSmoothing) { v ->
                    onUpdateSettings { it.copy(linearSmoothing = v) }
                }
                SwitchSetting("Filtro CRT", "Curvatura de tubo arcade en OpenGL ES", settings.crtFilter) { v ->
                    onUpdateSettings { it.copy(crtFilter = v) }
                }
                SwitchSetting("Líneas de escaneo (Scanlines)", "Máscara horizontal clásica", settings.scanlines) { v ->
                    onUpdateSettings { it.copy(scanlines = v) }
                }
                if (settings.scanlines) {
                    SliderSetting("Intensidad scanlines: ${(settings.scanlineStrength * 100).toInt()}%", settings.scanlineStrength, 0.05f..0.7f) { v ->
                        onUpdateSettings { it.copy(scanlineStrength = v) }
                    }
                }
                SliderSetting("Brillo: ${(settings.brightness * 100).toInt()}%", settings.brightness, 0.6f..1.4f) { v ->
                    onUpdateSettings { it.copy(brightness = v) }
                }
            }
        }

        // Audio Section
        item {
            SettingsCard(title = "Audio nativo (AudioTrack baja latencia)") {
                SwitchSetting("Audio activado", "Salida real del motor MAME sin sonidos falsos", settings.audioEnabled) { v ->
                    onUpdateSettings { it.copy(audioEnabled = v) }
                }
                SwitchSetting("Sonido estéreo", "Dos canales cuando la placa arcade lo admita", settings.stereoAudio) { v ->
                    onUpdateSettings { it.copy(stereoAudio = v) }
                }
                Text("Frecuencia de muestreo", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(22050, 44100, 48000).forEach { rate ->
                        ArcadeChip(
                            label = "$rate Hz",
                            selected = settings.sampleRate == rate,
                            onClick = { onUpdateSettings { it.copy(sampleRate = rate) } },
                        )
                    }
                }
                SliderSetting("Volumen: ${(settings.volume * 100).toInt()}%", settings.volume, 0f..1f) { v ->
                    onUpdateSettings { it.copy(volume = v) }
                }
            }
        }

        // Performance Section
        item {
            SettingsCard(title = "Rendimiento (optimizado gama media)") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PerformanceMode.entries) { mode ->
                        ArcadeChip(
                            label = mode.label,
                            selected = settings.performanceMode == mode,
                            onClick = { onUpdateSettings { it.copy(performanceMode = mode) } },
                        )
                    }
                }
                Text(
                    text = settings.performanceMode.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SwitchSetting("Mostrar contador FPS", "Velocidad real de fotogramas", settings.showFpsCounter) { v ->
                    onUpdateSettings { it.copy(showFpsCounter = v) }
                }
            }
        }

        // Touch Controls Section
        item {
            SettingsCard(title = "Controles táctiles (8 direcciones)") {
                SwitchSetting("Mostrar controles en pantalla", "Ocultar al usar mando Bluetooth/USB", settings.showTouchControls) { v ->
                    onUpdateSettings { it.copy(showTouchControls = v) }
                }
                SwitchSetting("Vibración háptica", "Respuesta táctil al pulsar joystick o botones", settings.touchHaptics) { v ->
                    onUpdateSettings { it.copy(touchHaptics = v) }
                }
                Text("Perfil de botones", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TouchControlProfile.entries) { profile ->
                        ArcadeChip(
                            label = profile.label,
                            selected = settings.touchProfile == profile,
                            onClick = { onUpdateSettings { it.copy(touchProfile = profile) } },
                        )
                    }
                }
                SliderSetting("Tamaño: ${(settings.touchScale * 100).toInt()}%", settings.touchScale, 0.75f..1.35f) { v ->
                    onUpdateSettings { it.copy(touchScale = v) }
                }
                SliderSetting("Transparencia: ${(settings.touchOpacity * 100).toInt()}%", settings.touchOpacity, 0.25f..1f) { v ->
                    onUpdateSettings { it.copy(touchOpacity = v) }
                }
                SliderSetting("Posición vertical: ${settings.touchVerticalOffsetDp.toInt()} dp", settings.touchVerticalOffsetDp, -48f..48f) { v ->
                    onUpdateSettings { it.copy(touchVerticalOffsetDp = v) }
                }
            }
        }

        // Bluetooth & USB Gamepads Section
        item {
            SettingsCard(title = "Mandos Bluetooth y USB (P1 / P2)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (controllers.isEmpty()) "Ningún mando detectado" else "${controllers.size} mando(s) conectado(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (controllers.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else ArcadeGreen,
                    )
                    Row {
                        IconButton(onClick = onRefreshControllers) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Detectar mandos", tint = ArcadeCyan)
                        }
                        IconButton(onClick = { onResetMappings(0) }) {
                            Icon(Icons.Outlined.Restore, contentDescription = "Restablecer controles P1", tint = ArcadeAmber)
                        }
                    }
                }
                controllers.forEach { dev ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ArcadeSurfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeGreen.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.Gamepad, contentDescription = null, tint = ArcadeGreen)
                            Column {
                                Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Jugador ${dev.playerIndex + 1} • Gamepad=${dev.isGamepad} • Joystick=${dev.isJoystick}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (lastControllerEvent != null) {
                    Text(
                        text = "Última señal real: $lastControllerEvent",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcadeCyan,
                    )
                }
                if (remappingTarget != null) {
                    Text(
                        text = "Pulsa cualquier botón en tu mando para asignar a «${remappingTarget.second.label}»…",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = ArcadeAmber,
                    )
                    OutlinedButton(onClick = { gamepadManager.cancelRemap() }) {
                        Text("Cancelar reasignación")
                    }
                }
                HorizontalDivider(color = ArcadeOutline)
                Text("Reasignación Jugador 1", style = MaterialTheme.typography.labelLarge)
                ArcadeAction.entries.forEach { action ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(action.label, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(
                            onClick = { gamepadManager.startRemap(0, action) },
                            modifier = Modifier.height(48.dp).testTag("remap_btn_${action.name.lowercase()}"),
                        ) {
                            Text(
                                text = gamepadManager.getKeyCodeLabel(0, action),
                                style = MaterialTheme.typography.labelMedium,
                                color = ArcadeCyan,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ArcadeSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeOutline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = ArcadeCyan,
            )
            content()
        }
    }
}

@Composable
private fun SwitchSetting(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SliderSetting(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun ArcadeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = ArcadeCyan.copy(alpha = 0.2f),
            selectedLabelColor = ArcadeCyan,
            containerColor = ArcadeSurfaceVariant,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = ArcadeOutline,
            selectedBorderColor = ArcadeCyan,
        ),
    )
}
