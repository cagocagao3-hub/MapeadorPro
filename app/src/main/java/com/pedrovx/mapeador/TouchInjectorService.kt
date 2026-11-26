package com.pedrovx.mapeador

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import kotlin.math.cos
import kotlin.math.sin

class TouchInjectorService : AccessibilityService() {

    companion object {
        var instance: TouchInjectorService? = null
    }

    private val activeKeys = mutableSetOf<Int>()
    private var currentAimX = 0f
    private var currentAimY = 0f

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (event.action == KeyEvent.ACTION_DOWN) {
            // Tecla de Suspensão do Mouse Look
            if (code == MapperConfig.suspendKeyCode) {
                MapperConfig.isMouseSuspended = !MapperConfig.isMouseSuspended
                OverlayService.instance?.updateCursorState()
                return true
            }

            if (!activeKeys.contains(code)) {
                activeKeys.add(code)
                handleKeyboardInput(code, true)
            }
            if (isMappedKey(code)) return true

        } else if (event.action == KeyEvent.ACTION_UP) {
            activeKeys.remove(code)
            handleKeyboardInput(code, false)
            if (isMappedKey(code)) return true
        }
        return super.onKeyEvent(event)
    }

    private fun isMappedKey(code: Int): Boolean {
        if (code in listOf(KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_D)) {
            return MapperConfig.controls.any { it.type == ControlType.JOYSTICK }
        }
        return MapperConfig.controls.any { !it.isMouseButton && it.inputCode == code && it.type == ControlType.BUTTON }
    }

    private fun handleKeyboardInput(keyCode: Int, isDown: Boolean) {
        // Verifica Joystick WASD
        val joy = MapperConfig.controls.find { it.type == ControlType.JOYSTICK }
        if (joy != null && keyCode in listOf(KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_D)) {
            processJoystickMovement(joy)
            return
        }

        // Verifica Botão Simples
        if (isDown) {
            val btn = MapperConfig.controls.find { !it.isMouseButton && it.inputCode == keyCode && it.type == ControlType.BUTTON }
            if (btn != null) {
                performTap(btn.x + (btn.size / 2f), btn.y + (btn.size / 2f))
            }
        }
    }

    fun handleMouseButton(buttonState: Int) {
        val btn = MapperConfig.controls.find { it.isMouseButton && it.inputCode == buttonState && it.type == ControlType.BUTTON }
        if (btn != null) {
            performTap(btn.x + (btn.size / 2f), btn.y + (btn.size / 2f))
        }
    }

    private fun processJoystickMovement(joy: MappedControl) {
        val centerX = joy.x + (joy.size / 2f)
        val centerY = joy.y + (joy.size / 2f)
        val radius = joy.size * 0.45f

        var dx = 0f
        var dy = 0f
        if (activeKeys.contains(KeyEvent.KEYCODE_W)) dy -= 1f
        if (activeKeys.contains(KeyEvent.KEYCODE_S)) dy += 1f
        if (activeKeys.contains(KeyEvent.KEYCODE_A)) dx -= 1f
        if (activeKeys.contains(KeyEvent.KEYCODE_D)) dx += 1f

        if (dx == 0f && dy == 0f) return

        val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble())
        val targetX = centerX + (cos(angle) * radius).toFloat()
        val targetY = centerY + (sin(angle) * radius).toFloat()

        performSwipe(centerX, centerY, targetX, targetY, 120)
    }

    // Motor do Mouse Look (Converte delta X/Y do mouse em giro de câmera)
    fun processMouseLookDelta(deltaX: Float, deltaY: Float) {
        if (MapperConfig.isMouseSuspended) return
        val lookControl = MapperConfig.controls.find { it.type == ControlType.MOUSE_LOOK } ?: return

        val baseX = lookControl.x + (lookControl.size / 2f)
        val baseY = lookControl.y + (lookControl.size / 2f)

        if (currentAimX == 0f && currentAimY == 0f) {
            currentAimX = baseX
            currentAimY = baseY
        }

        val nextX = currentAimX + (deltaX * MapperConfig.sensX)
        val nextY = currentAimY + (deltaY * MapperConfig.sensY)

        // Limita dentro de uma zona segura ao redor do ponto de mira para não bater na borda
        val maxOffset = 350f
        if (kotlin.math.abs(nextX - baseX) > maxOffset || kotlin.math.abs(nextY - baseY) > maxOffset) {
            currentAimX = baseX
            currentAimY = baseY
            return
        }

        performSwipe(currentAimX, currentAimY, nextX, nextY, 16)
        currentAimX = nextX
        currentAimY = nextY
    }

    fun performTap(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 35)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    fun performSwipe(startX: Float, startY: Float, endX: Float, endY: Float, duration: Long) {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, duration)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }
}
