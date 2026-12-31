package com.example.input

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ArcadeInputBits
import com.example.data.EmulatorSettingsState
import com.example.data.TouchControlProfile
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeCyan
import com.example.ui.theme.ArcadeGreen
import com.example.ui.theme.ArcadeSurfaceHigh
import com.example.ui.theme.ArcadeVoid
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Multi-touch arcade overlay delivering genuine 8-way digital joystick diagonals
 * and simultaneous button presses directly to [onDirectionChange] / [onButtonChange].
 * Clears every pressed bit on dispose so controls never stick across screen changes.
 */
@Composable
fun TouchControlsOverlay(
    settings: EmulatorSettingsState,
    onDirectionChange: (Int) -> Unit,
    onButtonChange: (Int, Boolean) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    DisposableEffect(Unit) {
        onDispose { onClearAll() }
    }

    if (!settings.showTouchControls) return

    val scale = settings.touchScale.coerceIn(0.75f, 1.35f)
    val opacity = settings.touchOpacity.coerceIn(0.25f, 1f)
    val yOffsetDp = settings.touchVerticalOffsetDp.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(opacity)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Left: 8-way digital arcade joystick with real diagonal sector detection
        ArcadeJoystick8Way(
            size = (138f * scale).dp,
            enableHaptics = settings.touchHaptics,
            onDirectionChange = { mask ->
                if (settings.touchHaptics && mask != 0) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onDirectionChange(mask)
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(y = yOffsetDp)
                .testTag("touch_joystick"),
        )

        // Bottom Center: COIN / SELECT / START
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = yOffsetDp)
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArcadeMetaButton(
                label = "COIN",
                accent = ArcadeAmber,
                bit = ArcadeInputBits.COIN,
                hapticsEnabled = settings.touchHaptics,
                onButtonChange = onButtonChange,
                testTag = "touch_btn_coin",
            )
            ArcadeMetaButton(
                label = "SEL",
                accent = ArcadeCyan,
                bit = ArcadeInputBits.SELECT,
                hapticsEnabled = settings.touchHaptics,
                onButtonChange = onButtonChange,
                testTag = "touch_btn_select",
            )
            ArcadeMetaButton(
                label = "START",
                accent = ArcadeGreen,
                bit = ArcadeInputBits.START,
                hapticsEnabled = settings.touchHaptics,
                onButtonChange = onButtonChange,
                testTag = "touch_btn_start",
            )
        }

        // Right: Arcade action buttons per selected profile
        val btnSize = (54f * scale).dp
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(y = yOffsetDp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (settings.touchProfile) {
                TouchControlProfile.CLASSIC_2 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        ArcadeActionButton("A", ArcadeCoral, btnSize, ArcadeInputBits.BTN_A, settings.touchHaptics, onButtonChange, "touch_btn_a")
                        ArcadeActionButton("B", ArcadeCyan, btnSize, ArcadeInputBits.BTN_B, settings.touchHaptics, onButtonChange, "touch_btn_b")
                    }
                }
                TouchControlProfile.ARCADE_4 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Spacer(Modifier.width(12.dp))
                        ArcadeActionButton("C", ArcadeAmber, btnSize, ArcadeInputBits.BTN_C, settings.touchHaptics, onButtonChange, "touch_btn_c")
                        ArcadeActionButton("D", ArcadeGreen, btnSize, ArcadeInputBits.BTN_D, settings.touchHaptics, onButtonChange, "touch_btn_d")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ArcadeActionButton("A", ArcadeCoral, btnSize, ArcadeInputBits.BTN_A, settings.touchHaptics, onButtonChange, "touch_btn_a")
                        ArcadeActionButton("B", ArcadeCyan, btnSize, ArcadeInputBits.BTN_B, settings.touchHaptics, onButtonChange, "touch_btn_b")
                    }
                }
                TouchControlProfile.FIGHTER_6 -> {
                    val fighterBtn = (48f * scale).dp
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArcadeActionButton("D", ArcadeAmber, fighterBtn, ArcadeInputBits.BTN_D, settings.touchHaptics, onButtonChange, "touch_btn_d")
                        ArcadeActionButton("E", ArcadeGreen, fighterBtn, ArcadeInputBits.BTN_E, settings.touchHaptics, onButtonChange, "touch_btn_e")
                        ArcadeActionButton("F", ArcadeCyan, fighterBtn, ArcadeInputBits.BTN_F, settings.touchHaptics, onButtonChange, "touch_btn_f")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArcadeActionButton("A", ArcadeCoral, fighterBtn, ArcadeInputBits.BTN_A, settings.touchHaptics, onButtonChange, "touch_btn_a")
                        ArcadeActionButton("B", ArcadeAmber, fighterBtn, ArcadeInputBits.BTN_B, settings.touchHaptics, onButtonChange, "touch_btn_b")
                        ArcadeActionButton("C", ArcadeCyan, fighterBtn, ArcadeInputBits.BTN_C, settings.touchHaptics, onButtonChange, "touch_btn_c")
                    }
                }
            }
        }
    }
}

@Composable
private fun ArcadeJoystick8Way(
    size: Dp,
    enableHaptics: Boolean,
    onDirectionChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activePointer by remember { mutableStateOf<PointerId?>(null) }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var lastMask by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Joystick arcade de ocho direcciones" }
            .pointerInput(enableHaptics) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val center = Offset(this.size.width / 2f, this.size.height / 2f)
                        val maxRadius = (this.size.width.coerceAtMost(this.size.height) / 2f) * 0.68f
                        val deadzone = maxRadius * 0.24f

                        val change = if (activePointer == null) {
                            event.changes.firstOrNull { it.pressed }
                        } else {
                            event.changes.firstOrNull { it.id == activePointer }
                        }

                        if (change == null || !change.pressed) {
                            activePointer = null
                            knobOffset = Offset.Zero
                            if (lastMask != 0) {
                                lastMask = 0
                                onDirectionChange(0)
                            }
                        } else {
                            activePointer = change.id
                            val delta = change.position - center
                            val dist = hypot(delta.x, delta.y)
                            val clamped = if (dist > maxRadius && dist > 0f) {
                                Offset(delta.x / dist * maxRadius, delta.y / dist * maxRadius)
                            } else {
                                delta
                            }
                            knobOffset = clamped

                            val newMask = if (dist < deadzone) {
                                0
                            } else {
                                compute8WayBitmask(delta.x, delta.y)
                            }
                            if (newMask != lastMask) {
                                lastMask = newMask
                                onDirectionChange(newMask)
                            }
                            change.consume()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            // Base plate
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ArcadeSurfaceHigh.copy(alpha = 0.85f), ArcadeVoid.copy(alpha = 0.72f)),
                ),
                radius = r * 0.96f,
            )
            // Octagonal guide ring
            drawCircle(
                color = if (lastMask != 0) ArcadeCyan.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.2f),
                radius = r * 0.94f,
                style = Stroke(width = 3f),
            )
            // 8 directional ticks
            val dirs = listOf(
                Pair(ArcadeInputBits.UP, Offset(0f, -r * 0.74f)),
                Pair(ArcadeInputBits.DOWN, Offset(0f, r * 0.74f)),
                Pair(ArcadeInputBits.LEFT, Offset(-r * 0.74f, 0f)),
                Pair(ArcadeInputBits.RIGHT, Offset(r * 0.74f, 0f)),
            )
            dirs.forEach { (bit, vec) ->
                val active = (lastMask and bit) != 0
                drawCircle(
                    color = if (active) ArcadeCyan else Color.White.copy(alpha = 0.22f),
                    radius = if (active) 7f else 5f,
                    center = center + vec,
                )
            }
        }
        // Ball-top knob
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(size * 0.42f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            if (lastMask != 0) ArcadeCyan else ArcadeAmber,
                            ArcadeVoid.copy(alpha = 0.92f),
                        ),
                    ),
                )
                .border(
                    width = 2.dp,
                    color = if (lastMask != 0) ArcadeCyan else ArcadeAmber.copy(alpha = 0.8f),
                    shape = CircleShape,
                ),
        )
    }
}

/**
 * Pure 8-way direction math exported for Robolectric/unit verification.
 * Uses 22.5° sector boundaries so diagonals (UP+RIGHT, UP+LEFT, DOWN+RIGHT, DOWN+LEFT)
 * trigger cleanly and symmetrically.
 */
fun compute8WayBitmask(dx: Float, dy: Float): Int {
    if (dx == 0f && dy == 0f) return 0
    val angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
    return when {
        angle >= -22.5 && angle < 22.5 -> ArcadeInputBits.RIGHT
        angle >= 22.5 && angle < 67.5 -> ArcadeInputBits.RIGHT or ArcadeInputBits.DOWN
        angle >= 67.5 && angle < 112.5 -> ArcadeInputBits.DOWN
        angle >= 112.5 && angle < 157.5 -> ArcadeInputBits.DOWN or ArcadeInputBits.LEFT
        angle >= 157.5 || angle < -157.5 -> ArcadeInputBits.LEFT
        angle >= -157.5 && angle < -112.5 -> ArcadeInputBits.LEFT or ArcadeInputBits.UP
        angle >= -112.5 && angle < -67.5 -> ArcadeInputBits.UP
        else -> ArcadeInputBits.UP or ArcadeInputBits.RIGHT
    }
}

@Composable
private fun ArcadeActionButton(
    label: String,
    accent: Color,
    size: Dp,
    bit: Int,
    hapticsEnabled: Boolean,
    onButtonChange: (Int, Boolean) -> Unit,
    testTag: String,
) {
    val haptics = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(size.coerceAtLeast(48.dp))
            .clip(CircleShape)
            .background(
                if (pressed) accent.copy(alpha = 0.78f) else ArcadeSurfaceHigh.copy(alpha = 0.84f),
            )
            .border(
                width = if (pressed) 2.5.dp else 1.5.dp,
                color = if (pressed) Color.White else accent.copy(alpha = 0.9f),
                shape = CircleShape,
            )
            .semantics { contentDescription = "Botón arcade $label" }
            .testTag(testTag)
            .pointerInput(bit, hapticsEnabled) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val anyPressed = event.changes.any { it.pressed }
                        if (anyPressed != pressed) {
                            pressed = anyPressed
                            if (anyPressed && hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onButtonChange(bit, anyPressed)
                        }
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            ),
            color = if (pressed) ArcadeVoid else accent,
        )
    }
}

@Composable
private fun ArcadeMetaButton(
    label: String,
    accent: Color,
    bit: Int,
    hapticsEnabled: Boolean,
    onButtonChange: (Int, Boolean) -> Unit,
    testTag: String,
) {
    val haptics = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (pressed) accent.copy(alpha = 0.82f) else ArcadeSurfaceHigh.copy(alpha = 0.85f),
            )
            .border(
                width = 1.dp,
                color = accent.copy(alpha = 0.85f),
                shape = RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 14.dp)
            .semantics { contentDescription = "Botón $label" }
            .testTag(testTag)
            .pointerInput(bit, hapticsEnabled) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val anyPressed = event.changes.any { it.pressed }
                        if (anyPressed != pressed) {
                            pressed = anyPressed
                            if (anyPressed && hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onButtonChange(bit, anyPressed)
                        }
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (pressed) ArcadeVoid else accent,
        )
    }
}
