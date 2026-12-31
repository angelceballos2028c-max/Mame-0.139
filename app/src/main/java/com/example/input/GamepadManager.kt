package com.example.input

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.example.core.ArcadeInputBits
import com.example.core.MameCore
import com.example.data.GamepadMappingEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class ConnectedController(
    val deviceId: Int,
    val name: String,
    val descriptor: String,
    val playerIndex: Int,
    val isGamepad: Boolean,
    val isJoystick: Boolean,
)

enum class ArcadeAction(val label: String, val bit: Int, val defaultKeyCode: Int) {
    UP("Arriba", ArcadeInputBits.UP, KeyEvent.KEYCODE_DPAD_UP),
    DOWN("Abajo", ArcadeInputBits.DOWN, KeyEvent.KEYCODE_DPAD_DOWN),
    LEFT("Izquierda", ArcadeInputBits.LEFT, KeyEvent.KEYCODE_DPAD_LEFT),
    RIGHT("Derecha", ArcadeInputBits.RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT),
    BTN_A("Botón A", ArcadeInputBits.BTN_A, KeyEvent.KEYCODE_BUTTON_A),
    BTN_B("Botón B", ArcadeInputBits.BTN_B, KeyEvent.KEYCODE_BUTTON_B),
    BTN_C("Botón C (X)", ArcadeInputBits.BTN_C, KeyEvent.KEYCODE_BUTTON_X),
    BTN_D("Botón D (Y)", ArcadeInputBits.BTN_D, KeyEvent.KEYCODE_BUTTON_Y),
    BTN_E("Botón E (L1)", ArcadeInputBits.BTN_E, KeyEvent.KEYCODE_BUTTON_L1),
    BTN_F("Botón F (R1)", ArcadeInputBits.BTN_F, KeyEvent.KEYCODE_BUTTON_R1),
    COIN("Coin (Select / L2)", ArcadeInputBits.COIN, KeyEvent.KEYCODE_BUTTON_SELECT),
    START("Start (R2)", ArcadeInputBits.START, KeyEvent.KEYCODE_BUTTON_START),
    SELECT("Select (L2)", ArcadeInputBits.SELECT, KeyEvent.KEYCODE_BUTTON_L2),
    SERVICE("Service (R2)", ArcadeInputBits.SERVICE, KeyEvent.KEYCODE_BUTTON_R2),
}

/**
 * Real Bluetooth & USB controller manager supporting multi-player (P1/P2),
 * D-Pad, analog stick deadzone, L1/R1/L2/R2, and live interactive key remapping.
 */
class GamepadManager(
    context: Context,
    private val mameCore: MameCore,
) : InputManager.InputDeviceListener {

    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
    private val _controllers = MutableStateFlow<List<ConnectedController>>(emptyList())
    val controllers: StateFlow<List<ConnectedController>> = _controllers.asStateFlow()

    private val _remappingTarget = MutableStateFlow<Pair<Int, ArcadeAction>?>(null)
    val remappingTarget: StateFlow<Pair<Int, ArcadeAction>?> = _remappingTarget.asStateFlow()

    private val _lastPressedEvent = MutableStateFlow<String?>(null)
    val lastPressedEvent: StateFlow<String?> = _lastPressedEvent.asStateFlow()

    // playerIndex -> (keyCode -> ArcadeAction)
    private val playerKeyMaps = Array(4) {
        ArcadeAction.entries.associateBy { it.defaultKeyCode }.toMutableMap()
    }

    var onRemapCaptured: ((playerIndex: Int, action: ArcadeAction, keyCode: Int, descriptor: String) -> Unit)? = null

    private val analogDeadzone = 0.28f

    init {
        refreshConnectedControllers()
        inputManager.registerInputDeviceListener(this, null)
    }

    fun release() {
        inputManager.unregisterInputDeviceListener(this)
    }

    fun applySavedMappings(mappings: List<GamepadMappingEntity>) {
        // Reset to defaults first, then overlay user custom mappings
        for (p in 0..3) {
            playerKeyMaps[p] = ArcadeAction.entries.associateBy { it.defaultKeyCode }.toMutableMap()
        }
        for (m in mappings) {
            val action = runCatching { ArcadeAction.valueOf(m.arcadeAction) }.getOrNull() ?: continue
            if (m.playerIndex in 0..3) {
                playerKeyMaps[m.playerIndex].entries.removeIf { it.value == action }
                playerKeyMaps[m.playerIndex][m.keyCode] = action
            }
        }
    }

    fun startRemap(playerIndex: Int, action: ArcadeAction) {
        _remappingTarget.value = playerIndex to action
    }

    fun cancelRemap() {
        _remappingTarget.value = null
    }

    fun refreshConnectedControllers() {
        val list = mutableListOf<ConnectedController>()
        var nextPlayer = 0
        for (id in InputDevice.getDeviceIds()) {
            val dev = InputDevice.getDevice(id) ?: continue
            if (dev.isVirtual) continue
            val src = dev.sources
            val isGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
            val isJoystick = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (isGamepad || isJoystick) {
                list.add(
                    ConnectedController(
                        deviceId = id,
                        name = dev.name ?: "Mando externo",
                        descriptor = dev.descriptor ?: "device_$id",
                        playerIndex = nextPlayer.coerceAtMost(3),
                        isGamepad = isGamepad,
                        isJoystick = isJoystick,
                    ),
                )
                nextPlayer++
            }
        }
        _controllers.value = list
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        val device = event.device
        val src = event.source
        val fromController = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (src and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD ||
            (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK

        val remap = _remappingTarget.value
        if (remap != null && event.action == KeyEvent.ACTION_DOWN) {
            val (playerIdx, action) = remap
            playerKeyMaps[playerIdx].entries.removeIf { it.value == action }
            playerKeyMaps[playerIdx][event.keyCode] = action
            _remappingTarget.value = null
            onRemapCaptured?.invoke(
                playerIdx,
                action,
                event.keyCode,
                device?.descriptor ?: "ANY",
            )
            _lastPressedEvent.value = "Asignado ${KeyEvent.keyCodeToString(event.keyCode)} → ${action.label}"
            return true
        }

        if (!fromController && !isMappedArcadeKey(event.keyCode)) return false

        val playerIndex = resolvePlayerIndex(event.deviceId)
        val action = playerKeyMaps[playerIndex][event.keyCode] ?: return false
        val pressed = when (event.action) {
            KeyEvent.ACTION_DOWN -> true
            KeyEvent.ACTION_UP -> false
            else -> return false
        }

        if (pressed) {
            _lastPressedEvent.value = "P${playerIndex + 1}: ${action.label} (${KeyEvent.keyCodeToString(event.keyCode)})"
        }
        mameCore.setInputBit(playerIndex, action.bit, pressed)
        return true
    }

    fun handleMotionEvent(event: MotionEvent): Boolean {
        val fromJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (!fromJoystick || event.action != MotionEvent.ACTION_MOVE) return false

        val playerIndex = resolvePlayerIndex(event.deviceId)
        val axisX = event.getAxisValue(MotionEvent.AXIS_X)
        val axisY = event.getAxisValue(MotionEvent.AXIS_Y)
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)

        var dirMask = 0
        if (axisX < -analogDeadzone || hatX < -0.5f) dirMask = dirMask or ArcadeInputBits.LEFT
        if (axisX > analogDeadzone || hatX > 0.5f) dirMask = dirMask or ArcadeInputBits.RIGHT
        if (axisY < -analogDeadzone || hatY < -0.5f) dirMask = dirMask or ArcadeInputBits.UP
        if (axisY > analogDeadzone || hatY > 0.5f) dirMask = dirMask or ArcadeInputBits.DOWN
        mameCore.setDirectionMask(playerIndex, dirMask)

        // Analog triggers L2 / R2
        val lTrigger = event.getAxisValue(MotionEvent.AXIS_LTRIGGER)
        val rTrigger = event.getAxisValue(MotionEvent.AXIS_RTRIGGER)
        mameCore.setInputBit(playerIndex, ArcadeInputBits.COIN, abs(lTrigger) > 0.45f)
        mameCore.setInputBit(playerIndex, ArcadeInputBits.START, abs(rTrigger) > 0.45f)
        return true
    }

    private fun resolvePlayerIndex(deviceId: Int): Int {
        return _controllers.value.firstOrNull { it.deviceId == deviceId }?.playerIndex ?: 0
    }

    private fun isMappedArcadeKey(keyCode: Int): Boolean =
        playerKeyMaps.any { it.containsKey(keyCode) }

    override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedControllers()
    override fun onInputDeviceRemoved(deviceId: Int) {
        refreshConnectedControllers()
        mameCore.clearAllInputs()
    }
    override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedControllers()

    fun getKeyCodeLabel(playerIndex: Int, action: ArcadeAction): String {
        val code = playerKeyMaps[playerIndex.coerceIn(0, 3)].entries
            .firstOrNull { it.value == action }?.key ?: action.defaultKeyCode
        return KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
    }
}
