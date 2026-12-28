package com.rafa.audiodsp

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.ceil

enum class LicenseStatus { TRIAL, ACTIVE, EXPIRED }

data class LicenseState(
    val status: LicenseStatus = LicenseStatus.TRIAL,
    val deviceCode: String = "",
    val trialDaysLeft: Int = BuildConfig.TRIAL_DAYS,
    val trialEndsAt: Long = 0L,
    val activatedUntil: String? = null,
    val message: String? = null
) {
    val dspAllowed: Boolean get() = status != LicenseStatus.EXPIRED
}

sealed interface LicenseActivationResult {
    data class Success(val expiresOn: String) : LicenseActivationResult
    data class Failure(val reason: String) : LicenseActivationResult
}

/**
 * Lisensi offline: trial 7 hari sejak first launch + aktivasi kode yang diverifikasi
 * dengan HMAC-SHA256 terhadap kode perangkat. Tidak memerlukan server atau API key.
 *
 * Format kode: RAFA-YYYYMMDD-XXXXXXXX
 * Generator: tools/generate_license.py
 */
class LicenseManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val deviceCode: String by lazy { computeDeviceCode(appContext) }

    @Volatile
    private var cachedState: LicenseState? = null

    fun refresh(): LicenseState {
        val now = System.currentTimeMillis()
        val firstLaunch = prefs.getLong(KEY_FIRST_LAUNCH, 0L).let { stored ->
            if (stored <= 0L) {
                prefs.edit().putLong(KEY_FIRST_LAUNCH, now).apply()
                now
            } else stored
        }
        val lastSeen = prefs.getLong(KEY_LAST_SEEN, 0L)
        // Deteksi mundurnya jam sistem agar trial tidak diperpanjang dengan rollback.
        val clockRolledBack = lastSeen > 0L && now < lastSeen - DAY_MS
        if (now > lastSeen) prefs.edit().putLong(KEY_LAST_SEEN, now).apply()

        val trialEnd = firstLaunch + BuildConfig.TRIAL_DAYS.toLong() * DAY_MS
        val todayEpochDay = now / DAY_MS
        val licenseUntilDay = prefs.getLong(KEY_LICENSE_UNTIL_DAY, -1L)
        val hasValidLicense = !clockRolledBack &&
            licenseUntilDay >= todayEpochDay &&
            licenseUntilDay > 0L

        val status = when {
            hasValidLicense -> LicenseStatus.ACTIVE
            !clockRolledBack && now < trialEnd -> LicenseStatus.TRIAL
            else -> LicenseStatus.EXPIRED
        }
        val daysLeft = ceil((trialEnd - now).toDouble() / DAY_MS).toInt().coerceAtLeast(0)
        val expiresOn = if (hasValidLicense) {
            LocalDate.ofEpochDay(licenseUntilDay).format(DATE_FORMAT)
        } else null
        val message = when (status) {
            LicenseStatus.ACTIVE -> "Lisensi aktif hingga $expiresOn"
            LicenseStatus.TRIAL -> "Trial ${BuildConfig.TRIAL_DAYS} hari • sisa $daysLeft hari"
            LicenseStatus.EXPIRED -> if (clockRolledBack) {
                "Trial berakhir (perubahan jam sistem terdeteksi)"
            } else {
                "Trial ${BuildConfig.TRIAL_DAYS} hari habis • masukkan kode aktivasi"
            }
        }
        val state = LicenseState(
            status = status,
            deviceCode = deviceCode,
            trialDaysLeft = daysLeft,
            trialEndsAt = trialEnd,
            activatedUntil = expiresOn,
            message = message
        )
        cachedState = state
        return state
    }

    fun currentState(): LicenseState = cachedState ?: refresh()

    fun isExpired(): Boolean = refresh().status == LicenseStatus.EXPIRED

    fun activate(rawCode: String): LicenseActivationResult {
        val normalized = rawCode.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
        if (!normalized.startsWith("RAFA") || normalized.length != 20) {
            return LicenseActivationResult.Failure("Format kode tidak valid (RAFA-YYYYMMDD-XXXXXXXX)")
        }
        val datePart = normalized.substring(4, 12)
        val providedMac = normalized.substring(12, 20)
        val expiresDate = try {
            LocalDate.parse(
                datePart,
                DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US)
            )
        } catch (_: Exception) {
            return LicenseActivationResult.Failure("Tanggal kedaluwarsa tidak valid")
        }
        val epochDay = expiresDate.toEpochDay()
        val today = LocalDate.now(ZoneOffset.UTC).toEpochDay()
        if (epochDay < today) {
            return LicenseActivationResult.Failure("Kode aktivasi sudah kedaluwarsa")
        }
        val expectedMac = computeMac(deviceCode, epochDay)
        val valid = MessageDigest.isEqual(
            providedMac.toByteArray(StandardCharsets.US_ASCII),
            expectedMac.toByteArray(StandardCharsets.US_ASCII)
        )
        if (!valid) {
            return LicenseActivationResult.Failure("Kode tidak cocok dengan perangkat ini")
        }
        val prev = prefs.getLong(KEY_LICENSE_UNTIL_DAY, -1L)
        // Reset last_seen_ms saat aktivasi kode valid agar perangkat yang sempat
        // mengalami lonjakan jam NTP tidak terkunci permanen oleh deteksi rollback.
        prefs.edit()
            .putLong(KEY_LICENSE_UNTIL_DAY, maxOf(prev, epochDay))
            .putLong(KEY_LAST_SEEN, System.currentTimeMillis())
            .apply()
        return LicenseActivationResult.Success(expiresDate.format(DATE_FORMAT)).also { refresh() }
    }

    /** Kode perangkat yang dikirim ke admin untuk pembuatan kode aktivasi. */
    fun deviceCode(): String = deviceCode

    private fun computeMac(code: String, epochDay: Long): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(BuildConfig.LICENSE_SALT.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val digest = mac.doFinal("$code|$epochDay".toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02X".format(it) }.take(8)
    }

    companion object {
        private const val PREFS_NAME = "rafadsp_license"
        private const val KEY_FIRST_LAUNCH = "first_launch_ms"
        private const val KEY_LAST_SEEN = "last_seen_ms"
        private const val KEY_LICENSE_UNTIL_DAY = "license_until_epoch_day"
        private const val DAY_MS = 86_400_000L
        private val DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("id", "ID"))

        @Volatile
        private var instance: LicenseManager? = null

        fun getInstance(context: Context): LicenseManager =
            instance ?: synchronized(this) {
                instance ?: LicenseManager(context).also { instance = it }
            }

        private fun computeDeviceCode(context: Context): String {
            val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                ?: "no-android-id"
            val raw = "$androidId|${BuildConfig.APPLICATION_ID}"
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(raw.toByteArray(StandardCharsets.UTF_8))
            val hex = digest.joinToString("") { "%02X".format(it) }.take(8)
            return "${hex.take(4)}-${hex.takeLast(4)}"
        }
    }
}
