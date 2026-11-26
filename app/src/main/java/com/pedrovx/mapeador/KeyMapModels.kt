package com.pedrovx.mapeador

import android.content.Context
import android.view.KeyEvent
import android.view.MotionEvent
import org.json.JSONArray
import org.json.JSONObject

enum class ControlType { BUTTON, JOYSTICK, MOUSE_LOOK }

data class MappedControl(
    val id: String,
    val type: ControlType,
    var inputCode: Int,       // KeyCode ou MotionEvent.BUTTON_*
    var isMouseButton: Boolean = false,
    var label: String,
    var x: Float,
    var y: Float,
    var size: Int = 110
)

object MapperConfig {
    var sensX: Float = 2.5f
    var sensY: Float = 2.2f
    var suspendKeyCode: Int = KeyEvent.KEYCODE_F1
    var isMouseSuspended: Boolean = false
    val controls = mutableListOf<MappedControl>()

    fun saveConfig(context: Context) {
        val prefs = context.getSharedPreferences("MappingsProPrefs", Context.MODE_PRIVATE)
        val json = JSONObject()
        json.put("sensX", sensX.toDouble())
        json.put("sensY", sensY.toDouble())
        json.put("suspendKeyCode", suspendKeyCode)

        val arr = JSONArray()
        for (c in controls) {
            val obj = JSONObject()
            obj.put("id", c.id)
            obj.put("type", c.type.name)
            obj.put("inputCode", c.inputCode)
            obj.put("isMouseButton", c.isMouseButton)
            obj.put("label", c.label)
            obj.put("x", c.x.toDouble())
            obj.put("y", c.y.toDouble())
            obj.put("size", c.size)
            arr.put(obj)
        }
        json.put("controls", arr)
        prefs.edit().putString("config_data", json.toString()).apply()
    }

    fun loadConfig(context: Context) {
        val prefs = context.getSharedPreferences("MappingsProPrefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("config_data", null) ?: return
        try {
            val json = JSONObject(raw)
            sensX = json.optDouble("sensX", 2.5).toFloat()
            sensY = json.optDouble("sensY", 2.2).toFloat()
            suspendKeyCode = json.optInt("suspendKeyCode", KeyEvent.KEYCODE_F1)

            controls.clear()
            val arr = json.getJSONArray("controls")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                controls.add(
                    MappedControl(
                        id = obj.getString("id"),
                        type = ControlType.valueOf(obj.getString("type")),
                        inputCode = obj.getInt("inputCode"),
                        isMouseButton = obj.optBoolean("isMouseButton", false),
                        label = obj.getString("label"),
                        x = obj.getDouble("x").toFloat(),
                        y = obj.getDouble("y").toFloat(),
                        size = obj.getInt("size")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getMouseButtonName(buttonState: Int): String {
        return when (buttonState) {
            MotionEvent.BUTTON_PRIMARY -> "M1 (Esq)"
            MotionEvent.BUTTON_SECONDARY -> "M2 (Dir)"
            MotionEvent.BUTTON_TERTIARY -> "M3 (Meio)"
            MotionEvent.BUTTON_BACK -> "M4 (Lat1)"
            MotionEvent.BUTTON_FORWARD -> "M5 (Lat2)"
            else -> "M_BTN"
        }
    }
}
