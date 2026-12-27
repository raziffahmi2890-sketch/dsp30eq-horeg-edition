package com.rafa.audiodsp

import android.media.AudioManager
import android.media.AudioDeviceInfo
import android.content.Context
import android.content.SharedPreferences

/**
 * Menyimpan profil EQ per perangkat audio dan mendeteksi perangkat output aktif.
 */
class AudioDeviceProfileManager(context: Context) {

    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val activeDeviceName: String
        get() {
            val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
            val preferred = outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                ?: outputs.firstOrNull()
            val name = preferred?.productName?.toString()?.takeIf { it.isNotBlank() }
            return name ?: "Default Output"
        }

    var autoSwitchEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SWITCH, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_SWITCH, value).apply()
        }

    fun load(): List<Float> {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return List(10) { 0f }
        val values = raw.split(",").mapNotNull { it.trim().toFloatOrNull() }
        return if (values.size == 10) values else List(10) { 0f }
    }

    fun save(gains: List<Float>) {
        prefs.edit()
            .putString(KEY_PROFILE, gains.joinToString(","))
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "rafa_dsp_profiles"
        const val KEY_AUTO_SWITCH = "auto_switch"
        const val KEY_PROFILE = "eq_profile"
    }
}
