package com.rafa.audiodsp

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Satu preset EQ: kurva 60 band untuk channel kiri dan kanan.
 * Preset bawaan (builtIn = true) tidak bisa dihapus dari bank.
 */
data class EqPreset(
    val id: String,
    val name: String,
    val leftGains: List<Float>,
    val rightGains: List<Float>,
    val builtIn: Boolean = false
)

/** Kumpulan preset bawaan yang tampil di dropdown "Choose a profile". */
object EqPresets {
    const val BAND_COUNT = 60
    const val FLAT_ID = "builtin:flat"

    /** Kurva 10 band (31 Hz .. 16 kHz) diulang ke 60 band agar cocok dengan pemetaan engine. */
    private fun curve(vararg tenBand: Float): List<Float> {
        require(tenBand.size == 10) { "Kurva bawaan harus 10 band" }
        return List(BAND_COUNT) { index ->
            tenBand[index * tenBand.size / BAND_COUNT].coerceIn(EQ_MIN_DB, EQ_MAX_DB)
        }
    }

    private fun preset(id: String, name: String, vararg tenBand: Float): EqPreset {
        val gains = curve(*tenBand)
        return EqPreset(
            id = "builtin:$id",
            name = name,
            leftGains = gains,
            rightGains = gains,
            builtIn = true
        )
    }

    fun flatGains(): List<Float> = List(BAND_COUNT) { 0f }

    val flat: EqPreset = preset(
        "flat", "Flat",
        0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f
    )

    val builtIn: List<EqPreset> = listOf(
        flat,
        preset(
            "bass_boost", "Bass Boost",
            6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f
        ),
        preset(
            "vocal_boost", "Vocal Boost",
            -1f, -1f, 0f, 1.5f, 3f, 3.5f, 3f, 1.5f, 0f, -1f
        ),
        preset(
            "v_shape", "V-Shape",
            5f, 4f, 2f, 0f, -1f, -1f, 0f, 2f, 4f, 5f
        ),
        preset(
            "rock", "Rock",
            4f, 3f, 2f, 0f, -1f, -1f, 1f, 3f, 4f, 4f
        ),
        preset(
            "pop", "Pop",
            -1f, 1f, 3f, 4f, 2f, 0f, -1f, 0f, 1f, 2f
        ),
        preset(
            "jazz", "Jazz",
            3f, 2f, 1f, 1f, -1f, -1f, -2f, -1f, 0f, 2f
        ),
        preset(
            "classical", "Classical",
            3f, 2f, 0f, -1f, -1f, 0f, 1f, 2f, 3f, 4f
        ),
        preset(
            "electronic", "Electronic",
            5f, 4f, 1f, 0f, -1f, 1f, 2f, 1f, 3f, 4f
        ),
        preset(
            "hip_hop", "Hip-Hop",
            5f, 4f, 2f, 1f, -1f, -1f, 0f, 1f, 2f, 3f
        ),
        preset(
            "loudness", "Loudness",
            6f, 4f, 0f, -1f, -2f, -1f, 0f, 2f, 4f, 5f
        ),
        preset(
            "treble_boost", "Treble Boost",
            0f, 0f, 0f, 0f, 0f, 1f, 2f, 4f, 5f, 6f
        )
    )
}

/**
 * Format teks "formula" preset agar bisa dibagikan/ditempel lewat Share & Transfer.
 * Bentuk: RAFAEQ1:<Base64 URL-safe dari "nama\nleft,left,...\nright,right,...">
 */
object PresetFormula {
    private const val PREFIX = "RAFAEQ1:"

    fun encode(name: String, leftGains: List<Float>, rightGains: List<Float>): String {
        val safeName = name.replace('\n', ' ').replace('\r', ' ').trim().ifEmpty { "Preset" }
        val payload = buildString {
            append(safeName)
            append('\n')
            append(leftGains.joinToString(",") { formatGain(it) })
            append('\n')
            append(rightGains.joinToString(",") { formatGain(it) })
        }
        val encoded = Base64.encodeToString(
            payload.toByteArray(StandardCharsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return PREFIX + encoded
    }

    fun decode(raw: String): EqPreset? {
        val text = raw.filterNot { it.isWhitespace() }
        if (!text.startsWith(PREFIX)) return null
        val body = text.removePrefix(PREFIX)
        if (body.isEmpty()) return null
        val payload = try {
            String(Base64.decode(body, Base64.URL_SAFE), StandardCharsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val parts = payload.split('\n')
        if (parts.size < 3) return null
        val name = parts[0].trim().ifEmpty { "Imported" }.take(40)
        val left = parseGains(parts[1]) ?: return null
        val right = parseGains(parts[2]) ?: left
        return EqPreset(
            id = PresetRepository.presetIdForName(name),
            name = name,
            leftGains = left,
            rightGains = right,
            builtIn = false
        )
    }

    private fun formatGain(gain: Float): String {
        val clamped = gain.coerceIn(EQ_MIN_DB, EQ_MAX_DB)
        val tenths = (clamped * 10f).roundToInt()
        return String.format(Locale.US, "%.1f", tenths / 10f)
    }

    private fun parseGains(part: String): List<Float>? {
        val trimmed = part.trim()
        if (trimmed.isEmpty()) return null
        val values = trimmed.split(',').map { token ->
            token.trim().toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
        }
        if (values.isEmpty()) return null
        // Formula dari jumlah band lain (mis. 10/30 band) di-resample ke 60 band.
        return List(EqPresets.BAND_COUNT) { index ->
            values[index * values.size / EqPresets.BAND_COUNT].coerceIn(EQ_MIN_DB, EQ_MAX_DB)
        }
    }
}

/** Menyimpan preset buatan pengguna dan pilihan terakhir ke SharedPreferences. */
class PresetRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadUserPresets(): List<EqPreset> {
        val raw = prefs.getString(KEY_USER_PRESETS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isEmpty()) continue
                    val left = obj.optJSONArray("left")?.toGainList() ?: continue
                    val right = obj.optJSONArray("right")?.toGainList() ?: left
                    val id = obj.optString("id").trim().ifEmpty { presetIdForName(name) }
                    add(
                        EqPreset(
                            id = id,
                            name = name,
                            leftGains = left,
                            rightGains = right,
                            builtIn = false
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Menyimpan (atau menimpa) preset pengguna, lalu mengembalikan daftar terbaru. */
    fun saveUserPreset(preset: EqPreset): List<EqPreset> {
        val stored = preset.copy(
            id = preset.id.ifBlank { presetIdForName(preset.name) },
            name = preset.name.trim().take(40),
            leftGains = normalize(preset.leftGains),
            rightGains = normalize(preset.rightGains),
            builtIn = false
        )
        val updated = loadUserPresets()
            .filterNot { it.id == stored.id || it.name.equals(stored.name, ignoreCase = true) } + stored
        prefs.edit().putString(KEY_USER_PRESETS, encodeJson(updated)).apply()
        return updated
    }

    /** Menghapus preset pengguna berdasarkan id, lalu mengembalikan daftar terbaru. */
    fun deleteUserPreset(id: String): List<EqPreset> {
        val updated = loadUserPresets().filterNot { it.id == id }
        prefs.edit().putString(KEY_USER_PRESETS, encodeJson(updated)).apply()
        return updated
    }

    var lastSelectedPresetId: String?
        get() = prefs.getString(KEY_SELECTED_PRESET, null)
        set(value) {
            prefs.edit().putString(KEY_SELECTED_PRESET, value).apply()
        }

    private fun normalize(gains: List<Float>): List<Float> = List(EqPresets.BAND_COUNT) { index ->
        gains.getOrElse(index) { 0f }.let { if (it.isFinite()) it.coerceIn(EQ_MIN_DB, EQ_MAX_DB) else 0f }
    }

    private fun encodeJson(presets: List<EqPreset>): String {
        val array = JSONArray()
        presets.forEach { preset ->
            val obj = JSONObject()
            obj.put("id", preset.id)
            obj.put("name", preset.name)
            obj.put("left", JSONArray().also { arr -> preset.leftGains.forEach { arr.put(it.toDouble()) } })
            obj.put("right", JSONArray().also { arr -> preset.rightGains.forEach { arr.put(it.toDouble()) } })
            array.put(obj)
        }
        return array.toString()
    }

    private fun JSONArray.toGainList(): List<Float>? {
        if (length() == 0) return null
        val values = ArrayList<Float>(length())
        for (i in 0 until length()) {
            val value = optDouble(i, Double.NaN)
            if (value.isNaN() || !value.isFinite()) return null
            values.add(value.toFloat().coerceIn(EQ_MIN_DB, EQ_MAX_DB))
        }
        return values
    }

    companion object {
        private const val PREFS_NAME = "rafa_dsp_preset_bank"
        private const val KEY_USER_PRESETS = "user_presets"
        private const val KEY_SELECTED_PRESET = "selected_preset"

        fun presetIdForName(name: String): String =
            "user:" + name.trim().lowercase(Locale.ROOT)
    }
}
