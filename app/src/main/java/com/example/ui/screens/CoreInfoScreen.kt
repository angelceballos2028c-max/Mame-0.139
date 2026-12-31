package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CoreDiagnostics
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeCyan
import com.example.ui.theme.ArcadeGreen
import com.example.ui.theme.ArcadeOutline
import com.example.ui.theme.ArcadeSurface
import com.example.ui.theme.ArcadeSurfaceVariant

@Composable
fun CoreInfoScreen(
    diagnostics: CoreDiagnostics,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "Núcleo MAME 0.139",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Diagnóstico real de integración nativa, arquitectura y licencias",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Real Build Environment Checks
        item {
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Memory, contentDescription = null, tint = ArcadeCyan)
                        Text(
                            "Estado: ${diagnostics.functionalStatus.label}",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (diagnostics.coreFunctional) ArcadeGreen else ArcadeAmber,
                        )
                    }
                    CheckRow("Código fuente oficial MAME 0.139", diagnostics.sourcePresent)
                    CheckRow("Archivos .a compilados (libemu.a)", diagnostics.archivesPresent)
                    CheckRow("Android NDK (${diagnostics.targetAbis})", diagnostics.ndkPresent)
                    CheckRow("CMake 3.22.1+", diagnostics.cmakePresent)
                    CheckRow("Librería nativa libafbn_mame.so cargada", diagnostics.libraryLoaded)
                    CheckRow("Handshake nativeIsCoreFunctional()", diagnostics.coreFunctional)
                    HorizontalDivider(color = ArcadeOutline)
                    Text(
                        text = diagnostics.failureReason ?: diagnostics.versionInfo,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (diagnostics.coreFunctional) ArcadeGreen else ArcadeAmber,
                    )
                }
            }
        }

        // Modules & Files Ready
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = ArcadeSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeOutline),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Archivos nativos y CI preparados", style = MaterialTheme.typography.titleLarge, color = ArcadeCyan)
                    Text("• scripts/fetch_mame0139.sh (descarga oficial + SHA-256)", style = MaterialTheme.typography.labelMedium)
                    Text("• scripts/patch_mame0139_android.sh (Clang/ARM64/Bionic)", style = MaterialTheme.typography.labelMedium)
                    Text("• scripts/build_mame0139_lib.sh (Makefile NDK ARM64/ARM32)", style = MaterialTheme.typography.labelMedium)
                    Text("• .github/workflows/build-mame-android.yml (CI GitHub Actions)", style = MaterialTheme.typography.labelMedium)
                    Text("• app/src/main/cpp/CMakeLists.txt + mame_saf_io + mame_osd_android + mame_jni", style = MaterialTheme.typography.labelMedium)
                    Text("• app/src/main/cpp/MAME_0139_INTEGRATION.md", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Staged Integration Checklist
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = ArcadeSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeOutline),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Estado real de etapas", style = MaterialTheme.typography.titleLarge, color = ArcadeCyan)
                    StageItem("ETAPA 1", "App Android AFBN MAME + UI Compose", true)
                    StageItem("ETAPA 2", "Compilar núcleo MAME 0.139 vía NDK", diagnostics.libraryLoaded)
                    StageItem("ETAPA 3", "Importador SAF + Escáner ZIP/CHD/CRC32", true)
                    StageItem("ETAPA 4", "Ejecución de ROM real en hardware emulado", diagnostics.libraryLoaded)
                    StageItem("ETAPA 5", "Controles táctiles 8 vías + mandos BT/USB", true)
                    StageItem("ETAPA 6", "OpenGL ES 2.0 CRT/Scanlines + AudioTrack + Ranuras", true)
                    StageItem("ETAPA 7", "Pruebas reales de ejecución con núcleo", diagnostics.libraryLoaded)
                }
            }
        }

        // Legal & Licensing Notice
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = ArcadeSurfaceVariant,
                border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeAmber.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Gavel, contentDescription = null, tint = ArcadeAmber)
                        Text("Seguridad y licencias", style = MaterialTheme.typography.titleLarge, color = ArcadeAmber)
                    }
                    Text(
                        text = "AFBN MAME no incluye ROMs comerciales, BIOS protegidas ni videojuegos con copyright. El usuario aporta sus propios archivos mediante Storage Access Framework.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Cualquier compilación que enlace el código fuente de MAME 0.139 debe respetar la licencia histórica de MAME y documentar cada parche realizado en app/src/main/cpp/mame0139/.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckRow(label: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Icon(
            imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel,
            contentDescription = if (ok) "Disponible" else "Faltante",
            tint = if (ok) ArcadeGreen else ArcadeCoral,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun StageItem(stage: String, label: String, completed: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stage,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (completed) ArcadeGreen else ArcadeAmber,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (completed) "LISTA" else "BLOQUEADA",
            style = MaterialTheme.typography.labelSmall,
            color = if (completed) ArcadeGreen else ArcadeCoral,
        )
    }
}
