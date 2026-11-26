package com.pedrovx.mapeador

enum class ControlType { BUTTON, JOYSTICK, MOUSE_LOOK }

data class MappedControl(
    val id: String,
    val type: ControlType,
    var keyCode: Int,
    var label: String,
    var x: Float,
    var y: Float,
    var size: Int = 120
)

object MapperConfig {
    var sensX: Float = 2.0f
    var sensY: Float = 1.8f
    var suspendKeyCode: Int = android.view.KeyEvent.KEYCODE_F1
    var isMouseSuspended: Boolean = false
    val controls = mutableListOf<MappedControl>()
}
