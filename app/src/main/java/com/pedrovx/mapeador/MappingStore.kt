package com.pedrovx.mapeador

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class KeyMapping(
    val keyCode: Int,
    val keyLabel: String,
    val xPercent: Int,
    val yPercent: Int
)

object MappingStore {
    private const val PREFS = "mapeadorpro_v2"
    private const val KEY_MAPPINGS = "mappings"

    fun load(context: Context): MutableList<KeyMapping> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MAPPINGS, "[]") ?: "[]"
        val result = mutableListOf<KeyMapping>()
        return try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                result.add(KeyMapping(o.getInt("keyCode"), o.getString("keyLabel"),
                    o.getInt("x"), o.getInt("y")))
            }
            result
        } catch (_: Exception) { mutableListOf() }
    }

    fun save(context: Context, mappings: List<KeyMapping>) {
        val arr = JSONArray()
        mappings.forEach {
            arr.put(JSONObject().put("keyCode", it.keyCode).put("keyLabel", it.keyLabel)
                .put("x", it.xPercent).put("y", it.yPercent))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_MAPPINGS, arr.toString()).apply()
    }
}
