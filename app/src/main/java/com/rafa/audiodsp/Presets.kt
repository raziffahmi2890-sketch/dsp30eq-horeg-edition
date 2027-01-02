package com.rafa.audiodsp

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Satu preset EQ 30 band beserta pengaturan pre-amp/FX ringkas.
 * Preset bawaan (builtIn = true) tidak dapat dihapus dari bank.
 */
data class EqPreset(
    val id: String,
    val name: String,
    val gains: List<Float>,
    val preampDb: Float = 0f,
    val bassBoost: Float = 0f,
    val virtualizer: Float = 0f,
    val balance: Float = 0f,
    val masterVolumeDb: Float? = null,
    val mbc: MbcSettings? = null,
    val limiter: LimiterSettings? = null,
    val punchyDynamics: PunchyDynamicsSettings? = null,
    val builtIn: Boolean = false
) {
    fun sanitized(): EqPreset = copy(
        name = name.trim().take(40).ifEmpty { "Preset" },
        gains = EqSettings.normalizeGains(gains),
        preampDb = preampDb.takeIf { it.isFinite() }?.coerceIn(PREAMP_MIN_DB, PREAMP_MAX_DB) ?: 0f,
        bassBoost = bassBoost.takeIf { it.isFinite() }?.coerceIn(0f, 1000f) ?: 0f,
        virtualizer = virtualizer.takeIf { it.isFinite() }?.coerceIn(0f, 1000f) ?: 0f,
        balance = balance.takeIf { it.isFinite() }?.coerceIn(-100f, 100f) ?: 0f,
        masterVolumeDb = masterVolumeDb?.takeIf { it.isFinite() }?.coerceIn(MASTER_MIN_DB, MASTER_MAX_DB),
        mbc = mbc?.sanitized(),
        limiter = limiter?.sanitized(),
        punchyDynamics = punchyDynamics?.sanitized()
    )
}

/** Preset bawaan untuk 30 band ISO 1/3-oktaf. */
object EqPresets {
    const val BAND_COUNT = Frequencies.BAND_COUNT
    const val SET_RAFA_ID = "builtin:set_rafa"
    const val HOREG_ID = "builtin:horeg"
    const val GLER_ID = "builtin:gler"
    const val BASS_HARMONI_ID = "builtin:bass_harmoni"
    const val HIRES_MEWAH_ID = "builtin:hires_mewah"

    private fun preset(
        id: String,
        name: String,
        vararg gains: Float,
        preampDb: Float = 0f,
        bassBoost: Float = 0f,
        virtualizer: Float = 0f,
        balance: Float = 0f,
        masterVolumeDb: Float? = null,
        mbc: MbcSettings? = null,
        limiter: LimiterSettings? = null,
        punchyDynamics: PunchyDynamicsSettings? = null
    ): EqPreset {
        require(gains.size == BAND_COUNT) { "Kurva bawaan harus 30 band" }
        val safeGains = EqSettings.normalizeGains(gains.toList())
        return EqPreset(
            id = "builtin:$id",
            name = name,
            gains = safeGains,
            preampDb = preampDb,
            bassBoost = bassBoost,
            virtualizer = virtualizer,
            balance = balance,
            masterVolumeDb = masterVolumeDb,
            mbc = mbc,
            limiter = limiter,
            punchyDynamics = punchyDynamics,
            builtIn = true
        ).sanitized()
    }

    fun flatGains(): List<Float> = List(BAND_COUNT) { 0f }

    /** SET RAFA: Default factory preset pilihan utama (dari file SET_RAFA.rafadsp). */
    val setRafa: EqPreset = preset(
        "set_rafa", "SET RAFA",
        2.9f, 4.4f, 5.3f, 6.3f, 6.6f, 5f, 2.9f, 0f, -2.9f, -4.4f,
        -4.8f, -3.5f, -0.9f, 0.5f, 1f, 1.5f, 2f, 2f, 1.5f, 1.5f,
        1f, 1f, 0.5f, 0.5f, 0f, 0f, -0.5f, -0.5f, -1f, -1f,
        preampDb = -6f,
        bassBoost = 190f,
        virtualizer = 100f,
        masterVolumeDb = -1.5f,
        mbc = MbcSettings(
            enabled = true,
            thresholdDb = -18f,
            ratio = 1.75f,
            attackMs = 15f,
            releaseMs = 180f,
            kneeDb = 6f,
            preGainDb = 0f
        ),
        limiter = LimiterSettings(
            enabled = true,
            thresholdDb = -3f,
            ratio = 8f,
            attackMs = 5f,
            releaseMs = 100f
        ),
        punchyDynamics = PunchyDynamicsSettings(
            enabled = true,
            band0 = MbcBandSettings(
                thresholdDb = -15f,
                ratio = 1.75f,
                preGainDb = 2.5f,
                attackMs = 10f,
                releaseMs = 120f,
                kneeDb = 6f
            ),
            midHigh = MbcBandSettings(
                thresholdDb = -20f,
                ratio = 2.75f,
                preGainDb = 0f,
                attackMs = 10f,
                releaseMs = 120f,
                kneeDb = 6f
            ),
            limiter = LimiterSettings(
                enabled = true,
                thresholdDb = -1.5f,
                ratio = 9f,
                attackMs = 2f,
                releaseMs = 65f
            )
        )
    )

    /** Horeg lembut di sub-bass, nendang di 63–125 Hz, tetap jernih & anti-over. */
    val horeg: EqPreset = preset(
        "horeg", "Horeg Rafa Audio",
        1.5f, 2.5f, 3f, 3.5f, 4f, 5f, 4.5f, 3f, 1.5f, 0.5f,
        0f, -0.5f, 0f, 0.5f, 1f, 1.5f, 2f, 2f, 1.5f, 1.5f,
        1f, 1f, 0.5f, 0.5f, 0f, 0f, -0.5f, -0.5f, -1f, -1f,
        preampDb = -6f,
        bassBoost = 100f,
        virtualizer = 100f
    )

    /** Gler Rafa Audio: sub ketat, vokal/open presence 1–6 kHz, stereo lega & aman. */
    val gler: EqPreset = preset(
        "gler", "Gler Rafa Audio",
        0.5f, 1f, 1.5f, 2f, 2.5f, 2.5f, 2f, 1.5f, 1f, 0.5f,
        0f, -0.5f, 0f, 0.5f, 1f, 1.5f, 2f, 2.5f, 2.5f, 2f,
        1.5f, 1.5f, 1.5f, 1f, 0.5f, 0.5f, 0f, -0.5f, -0.5f, -1f,
        preampDb = -5f,
        bassBoost = 60f,
        virtualizer = 180f
    )

    /** Bass menggelegar, vokal & instrumen tetap terbuka, treble halus. */
    val bassHarmoni: EqPreset = preset(
        "bass_harmoni", "Bass Harmoni",
        4.5f, 5.5f, 6.5f, 6f, 5f, 4f, 3f, 2f, 1f, 0f,
        -0.5f, 0f, 0.5f, 1f, 1.5f, 2f, 2f, 1.5f, 1f, 0.5f,
        0.5f, 0f, -0.5f, -1f, -1.5f, -2f, -2.5f, -2.5f, -3f, -3f,
        preampDb = -7f,
        bassBoost = 150f,
        virtualizer = 120f,
        balance = 0f
    )

    /** Profil halus: warm bass, vokal natural, treble lembut, headroom tinggi. */
    val hiResMewah: EqPreset = preset(
        "hires_mewah", "Hi-Res Mewah",
        -1.5f, -1f, -0.5f, 0f, 1f, 2f, 2.5f, 2f, 1f, 0.5f,
        0f, 0.5f, 1f, 1.5f, 1.5f, 1f, 0.5f, 0.5f, 0.5f, 0f,
        0f, -0.5f, -0.5f, -1f, -1f, -1.5f, -1.5f, -2f, -2f, -2f,
        preampDb = -8f,
        bassBoost = 90f,
        virtualizer = 120f,
        balance = 0f
    )

    val builtIn: List<EqPreset> = listOf(setRafa, horeg, gler, bassHarmoni, hiResMewah)
}

/** Serialisasi konfigurasi lengkap (EQ, MBC, Limiter, FX) ke JSON untuk SAF. */
data class ExportedConfig(
    val name: String,
    val settings: DspSettings
)

object ConfigJson {
    private const val VERSION = 1

    fun encode(name: String, settings: DspSettings): String {
        val safe = settings.sanitized()
        val root = JSONObject()
        root.put("app", "RafaDSP")
        root.put("version", VERSION)
        root.put("name", name.trim().take(40).ifEmpty { "RafaDSP Config" })
        root.put("masterVolumeDb", safe.masterVolumeDb.toDouble())

        val eq = JSONObject()
        eq.put("preampDb", safe.eq.preampDb.toDouble())
        eq.put("bypass", safe.eq.bypass)
        eq.put("gains", JSONArray().also { array -> safe.eq.gains.forEach { array.put(it.toDouble()) } })
        root.put("eq", eq)

        val mbc = JSONObject()
        mbc.put("enabled", safe.mbc.enabled)
        mbc.put("thresholdDb", safe.mbc.thresholdDb.toDouble())
        mbc.put("ratio", safe.mbc.ratio.toDouble())
        mbc.put("attackMs", safe.mbc.attackMs.toDouble())
        mbc.put("releaseMs", safe.mbc.releaseMs.toDouble())
        mbc.put("kneeDb", safe.mbc.kneeDb.toDouble())
        mbc.put("preGainDb", safe.mbc.preGainDb.toDouble())
        safe.mbc.band0?.let { mbc.put("band0", encodeMbcBand(it)) }
        safe.mbc.midHigh?.let { mbc.put("midHigh", encodeMbcBand(it)) }
        root.put("mbc", mbc)

        val limiter = JSONObject()
        limiter.put("enabled", safe.limiter.enabled)
        limiter.put("thresholdDb", safe.limiter.thresholdDb.toDouble())
        limiter.put("ratio", safe.limiter.ratio.toDouble())
        limiter.put("attackMs", safe.limiter.attackMs.toDouble())
        limiter.put("releaseMs", safe.limiter.releaseMs.toDouble())
        root.put("limiter", limiter)

        val punchy = JSONObject()
        punchy.put("enabled", safe.punchyDynamics.enabled)
        punchy.put("band0", encodeMbcBand(safe.punchyDynamics.band0))
        punchy.put("midHigh", encodeMbcBand(safe.punchyDynamics.midHigh))
        punchy.put("limiter", JSONObject().apply {
            put("enabled", safe.punchyDynamics.limiter.enabled)
            put("thresholdDb", safe.punchyDynamics.limiter.thresholdDb.toDouble())
            put("ratio", safe.punchyDynamics.limiter.ratio.toDouble())
            put("attackMs", safe.punchyDynamics.limiter.attackMs.toDouble())
            put("releaseMs", safe.punchyDynamics.limiter.releaseMs.toDouble())
        })
        root.put("punchyDynamics", punchy)

        val fx = JSONObject()
        fx.put("bassBoost", safe.fx.bassBoost.toDouble())
        fx.put("virtualizer", safe.fx.virtualizer.toDouble())
        fx.put("balance", safe.fx.balance.toDouble())
        fx.put("bypass", safe.fx.bypass)
        root.put("fx", fx)

        return root.toString(2)
    }

    fun decode(raw: String): ExportedConfig? {
        val root = try {
            JSONObject(raw.trim())
        } catch (_: Exception) {
            return null
        }
        val eqObj = root.optJSONObject("eq") ?: return null
        val gains = eqObj.optJSONArray("gains")?.toGainList() ?: return null
        val eq = EqSettings(
            gains = gains,
            preampDb = eqObj.optFloat("preampDb", 0f),
            bypass = eqObj.optBoolean("bypass", false)
        )

        val mbcObj = root.optJSONObject("mbc")
        val defaults = MbcSettings()
        val mbc = if (mbcObj != null) {
            MbcSettings(
                enabled = mbcObj.optBoolean("enabled", defaults.enabled),
                thresholdDb = mbcObj.optFloat("thresholdDb", defaults.thresholdDb),
                ratio = mbcObj.optFloat("ratio", defaults.ratio),
                attackMs = mbcObj.optFloat("attackMs", defaults.attackMs),
                releaseMs = mbcObj.optFloat("releaseMs", defaults.releaseMs),
                kneeDb = mbcObj.optFloat("kneeDb", defaults.kneeDb),
                preGainDb = mbcObj.optFloat("preGainDb", defaults.preGainDb),
                band0 = mbcObj.optMbcBandOrNull("band0"),
                midHigh = mbcObj.optMbcBandOrNull("midHigh")
            )
        } else {
            defaults
        }

        val limiterObj = root.optJSONObject("limiter")
        val limiterDefaults = LimiterSettings()
        val limiter = if (limiterObj != null) {
            LimiterSettings(
                enabled = limiterObj.optBoolean("enabled", limiterDefaults.enabled),
                thresholdDb = limiterObj.optFloat("thresholdDb", limiterDefaults.thresholdDb),
                ratio = limiterObj.optFloat("ratio", limiterDefaults.ratio),
                attackMs = limiterObj.optFloat("attackMs", limiterDefaults.attackMs),
                releaseMs = limiterObj.optFloat("releaseMs", limiterDefaults.releaseMs)
            )
        } else {
            limiterDefaults
        }

        val punchyObj = root.optJSONObject("punchyDynamics")
        val punchyDefaults = PunchyDynamicsSettings()
        val punchyLimiterDefaults = punchyDefaults.limiter
        val punchyDynamics = if (punchyObj != null) {
            val punchyLimiterObj = punchyObj.optJSONObject("limiter")
            val punchyLimiter = if (punchyLimiterObj != null) {
                LimiterSettings(
                    enabled = punchyLimiterObj.optBoolean("enabled", punchyLimiterDefaults.enabled),
                    thresholdDb = punchyLimiterObj.optFloat("thresholdDb", punchyLimiterDefaults.thresholdDb),
                    ratio = punchyLimiterObj.optFloat("ratio", punchyLimiterDefaults.ratio),
                    attackMs = punchyLimiterObj.optFloat("attackMs", punchyLimiterDefaults.attackMs),
                    releaseMs = punchyLimiterObj.optFloat("releaseMs", punchyLimiterDefaults.releaseMs)
                )
            } else {
                punchyLimiterDefaults
            }
            PunchyDynamicsSettings(
                enabled = punchyObj.optBoolean("enabled", punchyDefaults.enabled),
                band0 = punchyObj.optMbcBand("band0", punchyDefaults.band0),
                midHigh = punchyObj.optMbcBand("midHigh", punchyDefaults.midHigh),
                limiter = punchyLimiter
            )
        } else {
            punchyDefaults
        }

        val fxObj = root.optJSONObject("fx")
        val fxDefaults = FxSettings()
        val fx = if (fxObj != null) {
            FxSettings(
                bassBoost = fxObj.optFloat("bassBoost", fxDefaults.bassBoost),
                virtualizer = fxObj.optFloat("virtualizer", fxDefaults.virtualizer),
                balance = fxObj.optFloat("balance", fxDefaults.balance),
                bypass = fxObj.optBoolean("bypass", fxDefaults.bypass)
            )
        } else {
            fxDefaults
        }

        val masterVolumeDb = root.optFloat("masterVolumeDb", 0f)
        return ExportedConfig(
            name = root.optString("name").trim().ifEmpty { "Imported Config" }.take(40),
            settings = DspSettings(
                eq = eq,
                mbc = mbc,
                limiter = limiter,
                fx = fx,
                masterVolumeDb = masterVolumeDb,
                punchyDynamics = punchyDynamics
            ).sanitized()
        )
    }

    internal fun encodeMbcBand(band: MbcBandSettings): JSONObject = JSONObject().apply {
        put("thresholdDb", band.thresholdDb.toDouble())
        put("ratio", band.ratio.toDouble())
        put("preGainDb", band.preGainDb.toDouble())
        put("attackMs", band.attackMs.toDouble())
        put("releaseMs", band.releaseMs.toDouble())
        put("kneeDb", band.kneeDb.toDouble())
    }

    private fun JSONObject.optMbcBand(key: String, fallback: MbcBandSettings): MbcBandSettings {
        val obj = optJSONObject(key) ?: return fallback
        return MbcBandSettings(
            thresholdDb = obj.optFloat("thresholdDb", fallback.thresholdDb),
            ratio = obj.optFloat("ratio", fallback.ratio),
            preGainDb = obj.optFloat("preGainDb", fallback.preGainDb),
            attackMs = obj.optFloat("attackMs", fallback.attackMs),
            releaseMs = obj.optFloat("releaseMs", fallback.releaseMs),
            kneeDb = obj.optFloat("kneeDb", fallback.kneeDb)
        )
    }

    private fun JSONObject.optMbcBandOrNull(key: String): MbcBandSettings? {
        if (optJSONObject(key) == null) return null
        return optMbcBand(key, MbcBandSettings())
    }

    private fun JSONObject.optFloat(key: String, fallback: Float): Float {
        val value = optDouble(key, fallback.toDouble()).toFloat()
        return if (value.isFinite()) value else fallback
    }

    private fun JSONArray.toGainList(): List<Float>? {
        if (length() == 0) return null
        val values = ArrayList<Float>(length())
        for (index in 0 until length()) {
            val value = optDouble(index, Double.NaN)
            if (value.isNaN() || !value.isFinite()) return null
            values.add(value.toFloat())
        }
        return EqSettings.normalizeGains(values)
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
                    val gains = obj.optJSONArray("gains")?.let { parseGains(it) } ?: continue
                    val id = obj.optString("id").trim().ifEmpty { presetIdForName(name) }
                    val punchyDefaults = PunchyDynamicsSettings()
                    add(
                        EqPreset(
                            id = id,
                            name = name,
                            gains = gains,
                            preampDb = obj.optDouble("preampDb", 0.0).toFloat(),
                            bassBoost = obj.optDouble("bassBoost", 0.0).toFloat(),
                            virtualizer = obj.optDouble("virtualizer", 0.0).toFloat(),
                            balance = obj.optDouble("balance", 0.0).toFloat(),
                            masterVolumeDb = if (obj.has("masterVolumeDb")) {
                                obj.optDouble("masterVolumeDb", -1.5).toFloat()
                            } else {
                                null
                            },
                            mbc = obj.optJSONObject("mbc")?.let { parseMbc(it) },
                            limiter = obj.optJSONObject("limiter")?.let { parseLimiter(it, LimiterSettings()) },
                            punchyDynamics = obj.optJSONObject("punchyDynamics")?.let { p ->
                                PunchyDynamicsSettings(
                                    enabled = p.optBoolean("enabled", punchyDefaults.enabled),
                                    band0 = p.optJSONObject("band0")?.let { parseMbcBand(it) } ?: punchyDefaults.band0,
                                    midHigh = p.optJSONObject("midHigh")?.let { parseMbcBand(it) } ?: punchyDefaults.midHigh,
                                    limiter = p.optJSONObject("limiter")?.let { parseLimiter(it, punchyDefaults.limiter) }
                                        ?: punchyDefaults.limiter
                                ).sanitized()
                            },
                            builtIn = false
                        ).sanitized()
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Menyimpan (atau menimpa) preset pengguna, lalu mengembalikan daftar terbaru. */
    fun saveUserPreset(preset: EqPreset): List<EqPreset> {
        val safe = preset.sanitized()
        val stored = safe.copy(
            id = safe.id.ifBlank { presetIdForName(safe.name) },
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

    private fun parseGains(array: JSONArray): List<Float>? {
        if (array.length() == 0) return null
        val values = ArrayList<Float>(array.length())
        for (i in 0 until array.length()) {
            val value = array.optDouble(i, Double.NaN).toFloat()
            if (!value.isFinite()) return null
            values.add(value)
        }
        return EqSettings.normalizeGains(values)
    }

    private fun parseMbcBand(obj: JSONObject): MbcBandSettings = MbcBandSettings(
        thresholdDb = obj.optDouble("thresholdDb", -18.0).toFloat(),
        ratio = obj.optDouble("ratio", 2.5).toFloat(),
        preGainDb = obj.optDouble("preGainDb", 0.0).toFloat(),
        attackMs = obj.optDouble("attackMs", 10.0).toFloat(),
        releaseMs = obj.optDouble("releaseMs", 120.0).toFloat(),
        kneeDb = obj.optDouble("kneeDb", 6.0).toFloat()
    ).sanitized()

    private fun parseMbc(obj: JSONObject): MbcSettings = MbcSettings(
        enabled = obj.optBoolean("enabled", true),
        thresholdDb = obj.optDouble("thresholdDb", -18.0).toFloat(),
        ratio = obj.optDouble("ratio", 1.75).toFloat(),
        attackMs = obj.optDouble("attackMs", 15.0).toFloat(),
        releaseMs = obj.optDouble("releaseMs", 180.0).toFloat(),
        kneeDb = obj.optDouble("kneeDb", 6.0).toFloat(),
        preGainDb = obj.optDouble("preGainDb", 0.0).toFloat(),
        band0 = obj.optJSONObject("band0")?.let { parseMbcBand(it) },
        midHigh = obj.optJSONObject("midHigh")?.let { parseMbcBand(it) }
    ).sanitized()

    private fun parseLimiter(obj: JSONObject, fallback: LimiterSettings): LimiterSettings = LimiterSettings(
        enabled = obj.optBoolean("enabled", fallback.enabled),
        thresholdDb = obj.optDouble("thresholdDb", fallback.thresholdDb.toDouble()).toFloat(),
        ratio = obj.optDouble("ratio", fallback.ratio.toDouble()).toFloat(),
        attackMs = obj.optDouble("attackMs", fallback.attackMs.toDouble()).toFloat(),
        releaseMs = obj.optDouble("releaseMs", fallback.releaseMs.toDouble()).toFloat()
    ).sanitized()

    private fun encodeJson(presets: List<EqPreset>): String {
        val array = JSONArray()
        presets.forEach { preset ->
            val obj = JSONObject()
            obj.put("id", preset.id)
            obj.put("name", preset.name)
            obj.put("gains", JSONArray().also { arr -> preset.gains.forEach { arr.put(it.toDouble()) } })
            obj.put("preampDb", preset.preampDb.toDouble())
            obj.put("bassBoost", preset.bassBoost.toDouble())
            obj.put("virtualizer", preset.virtualizer.toDouble())
            obj.put("balance", preset.balance.toDouble())
            preset.masterVolumeDb?.let { obj.put("masterVolumeDb", it.toDouble()) }
            preset.mbc?.let { m ->
                obj.put("mbc", JSONObject().apply {
                    put("enabled", m.enabled)
                    put("thresholdDb", m.thresholdDb.toDouble())
                    put("ratio", m.ratio.toDouble())
                    put("attackMs", m.attackMs.toDouble())
                    put("releaseMs", m.releaseMs.toDouble())
                    put("kneeDb", m.kneeDb.toDouble())
                    put("preGainDb", m.preGainDb.toDouble())
                    m.band0?.let { put("band0", ConfigJson.encodeMbcBand(it)) }
                    m.midHigh?.let { put("midHigh", ConfigJson.encodeMbcBand(it)) }
                })
            }
            preset.limiter?.let { l ->
                obj.put("limiter", JSONObject().apply {
                    put("enabled", l.enabled)
                    put("thresholdDb", l.thresholdDb.toDouble())
                    put("ratio", l.ratio.toDouble())
                    put("attackMs", l.attackMs.toDouble())
                    put("releaseMs", l.releaseMs.toDouble())
                })
            }
            preset.punchyDynamics?.let { p ->
                obj.put("punchyDynamics", JSONObject().apply {
                    put("enabled", p.enabled)
                    put("band0", ConfigJson.encodeMbcBand(p.band0))
                    put("midHigh", ConfigJson.encodeMbcBand(p.midHigh))
                    put("limiter", JSONObject().apply {
                        put("enabled", p.limiter.enabled)
                        put("thresholdDb", p.limiter.thresholdDb.toDouble())
                        put("ratio", p.limiter.ratio.toDouble())
                        put("attackMs", p.limiter.attackMs.toDouble())
                        put("releaseMs", p.limiter.releaseMs.toDouble())
                    })
                })
            }
            array.put(obj)
        }
        return array.toString()
    }

    companion object {
        private const val PREFS_NAME = "rafa_dsp_preset_bank"
        private const val KEY_USER_PRESETS = "user_presets"
        private const val KEY_SELECTED_PRESET = "selected_preset"

        fun presetIdForName(name: String): String =
            "user:" + name.trim().lowercase(Locale.ROOT)
    }
}
