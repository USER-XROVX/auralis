package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.EqualizerState
import com.example.audio.RemixDspState
import com.example.audio.SavedCustomPreset
import com.example.audio.WidgetVisualStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.auralisDataStore by preferencesDataStore(name = "auralis_studio_prefs")

data class WidgetCustomizationState(
    val selectedStyle: WidgetVisualStyle = WidgetVisualStyle.PRISM_DECK,
    val glassFrostIntensity: Float = 0.72f,
    val specularGlow: Float = 0.85f
)

class AuralisPreferences(private val context: Context) {

    private object Keys {
        val WIDGET_STYLE = stringPreferencesKey("widget_style")
        val WIDGET_FROST = floatPreferencesKey("widget_frost")
        val WIDGET_GLOW = floatPreferencesKey("widget_glow")
        val SAVED_PRESETS_JSON = stringPreferencesKey("saved_presets_json")
    }

    val widgetCustomization: Flow<WidgetCustomizationState> =
        context.auralisDataStore.data.map { prefs ->
            val styleName = prefs[Keys.WIDGET_STYLE] ?: WidgetVisualStyle.PRISM_DECK.name
            val style = runCatching { WidgetVisualStyle.valueOf(styleName) }
                .getOrDefault(WidgetVisualStyle.PRISM_DECK)
            WidgetCustomizationState(
                selectedStyle = style,
                glassFrostIntensity = prefs[Keys.WIDGET_FROST] ?: 0.72f,
                specularGlow = prefs[Keys.WIDGET_GLOW] ?: 0.85f
            )
        }

    val savedPresets: Flow<List<SavedCustomPreset>> =
        context.auralisDataStore.data.map { prefs ->
            parsePresets(prefs[Keys.SAVED_PRESETS_JSON])
        }

    suspend fun saveWidgetCustomization(state: WidgetCustomizationState) {
        context.auralisDataStore.edit { prefs ->
            prefs[Keys.WIDGET_STYLE] = state.selectedStyle.name
            prefs[Keys.WIDGET_FROST] = state.glassFrostIntensity
            prefs[Keys.WIDGET_GLOW] = state.specularGlow
        }
    }

    suspend fun addCustomPreset(preset: SavedCustomPreset) {
        context.auralisDataStore.edit { prefs ->
            val existing = parsePresets(prefs[Keys.SAVED_PRESETS_JSON]).filterNot { it.id == preset.id }
            val updated = (listOf(preset) + existing).take(16)
            prefs[Keys.SAVED_PRESETS_JSON] = serializePresets(updated)
        }
    }

    private fun serializePresets(list: List<SavedCustomPreset>): String {
        val arr = JSONArray()
        list.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("isRemix", item.isRemix)
            item.eqState?.let { eq ->
                val eqObj = JSONObject()
                eqObj.put("presetName", eq.presetName)
                eqObj.put("bassBoost", eq.bassBoost.toDouble())
                eqObj.put("stereoWidth", eq.stereoWidth.toDouble())
                eqObj.put("preampDb", eq.preampDb.toDouble())
                eqObj.put("rationale", eq.aiRationale)
                val bArr = JSONArray()
                eq.bandsDb.forEach { bArr.put(it.toDouble()) }
                eqObj.put("bandsDb", bArr)
                obj.put("eq", eqObj)
            }
            item.remixState?.let { rmx ->
                val rObj = JSONObject()
                rObj.put("remixTitle", rmx.remixTitle)
                rObj.put("vibeSummary", rmx.vibeSummary)
                rObj.put("productionNotes", rmx.productionNotes)
                rObj.put("speedRatio", rmx.speedRatio.toDouble())
                rObj.put("pitchSemitones", rmx.pitchSemitones.toDouble())
                rObj.put("reverbMix", rmx.reverbMix.toDouble())
                rObj.put("reverbRoomSize", rmx.reverbRoomSize.toDouble())
                rObj.put("reverbDamping", rmx.reverbDamping.toDouble())
                rObj.put("echoMix", rmx.echoMix.toDouble())
                rObj.put("echoDelayMs", rmx.echoDelayMs.toDouble())
                rObj.put("echoFeedback", rmx.echoFeedback.toDouble())
                rObj.put("spatial8dDepth", rmx.spatial8dDepth.toDouble())
                rObj.put("spatial8dSpeedHz", rmx.spatial8dSpeedHz.toDouble())
                rObj.put("warmthDrive", rmx.warmthDrive.toDouble())
                rObj.put("lowPassCutoffHz", rmx.lowPassCutoffHz.toDouble())
                obj.put("remix", rObj)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parsePresets(raw: String?): List<SavedCustomPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val eq = obj.optJSONObject("eq")?.let { e ->
                    val bArr = e.optJSONArray("bandsDb")
                    val bands = List(10) { idx ->
                        bArr?.optDouble(idx, 0.0)?.toFloat() ?: 0f
                    }
                    EqualizerState(
                        enabled = true,
                        presetName = e.optString("presetName", "Custom EQ"),
                        bandsDb = bands,
                        bassBoost = e.optDouble("bassBoost", 0.25).toFloat(),
                        stereoWidth = e.optDouble("stereoWidth", 1.1).toFloat(),
                        preampDb = e.optDouble("preampDb", 0.0).toFloat(),
                        aiRationale = e.optString("rationale", "")
                    )
                }
                val remix = obj.optJSONObject("remix")?.let { r ->
                    RemixDspState(
                        enabled = true,
                        remixTitle = r.optString("remixTitle", "Saved Remix"),
                        vibeSummary = r.optString("vibeSummary", ""),
                        productionNotes = r.optString("productionNotes", ""),
                        speedRatio = r.optDouble("speedRatio", 1.0).toFloat(),
                        pitchSemitones = r.optDouble("pitchSemitones", 0.0).toFloat(),
                        reverbMix = r.optDouble("reverbMix", 0.0).toFloat(),
                        reverbRoomSize = r.optDouble("reverbRoomSize", 0.65).toFloat(),
                        reverbDamping = r.optDouble("reverbDamping", 0.35).toFloat(),
                        echoMix = r.optDouble("echoMix", 0.0).toFloat(),
                        echoDelayMs = r.optDouble("echoDelayMs", 260.0).toFloat(),
                        echoFeedback = r.optDouble("echoFeedback", 0.35).toFloat(),
                        spatial8dDepth = r.optDouble("spatial8dDepth", 0.0).toFloat(),
                        spatial8dSpeedHz = r.optDouble("spatial8dSpeedHz", 0.18).toFloat(),
                        warmthDrive = r.optDouble("warmthDrive", 0.0).toFloat(),
                        lowPassCutoffHz = r.optDouble("lowPassCutoffHz", 20000.0).toFloat()
                    )
                }
                SavedCustomPreset(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    isRemix = obj.optBoolean("isRemix", false),
                    eqState = eq,
                    remixState = remix
                )
            }
        }.getOrDefault(emptyList())
    }
}
