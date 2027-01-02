package com.rafa.audiodsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DspLogicTest {

    @Test
    fun frequencies_iso30_terurut_dan_lengkap() {
        assertEquals(30, Frequencies.BAND_COUNT)
        assertEquals(30, Frequencies.iso30.size)
        assertEquals(25f, Frequencies.iso30.first())
        assertEquals(20000f, Frequencies.iso30.last())
        for (i in 1 until Frequencies.iso30.size) {
            assertTrue(Frequencies.iso30[i] > Frequencies.iso30[i - 1])
        }
        assertEquals("25", Frequencies.label(0))
        assertEquals("31.5", Frequencies.label(1))
        assertEquals("1K", Frequencies.label(16))
        assertEquals("20K", Frequencies.label(29))
        assertEquals("", Frequencies.label(99))
        assertEquals(1000f, Frequencies.frequency(99))
    }

    @Test
    fun eqSettings_normalizeGains_mengapit_dan_mengganti_nan() {
        val input = List(30) { i ->
            when (i) {
                0 -> 99f
                1 -> -99f
                2 -> Float.NaN
                else -> i.toFloat() - 10f
            }
        }
        val result = EqSettings.normalizeGains(input)
        assertEquals(30, result.size)
        assertEquals(EQ_MAX_DB, result[0], 0.0001f)
        assertEquals(EQ_MIN_DB, result[1], 0.0001f)
        assertEquals(0f, result[2], 0.0001f)
        assertEquals(-7f, result[3], 0.0001f)
    }

    @Test
    fun dspSnapshot_lerpTo_ujung_dan_tengah() {
        val low = DspSnapshot(
            eqGains = List(30) { -6f },
            preampDb = -3f,
            masterVolumeDb = -12f,
            eqBypass = false,
            fx = FxSettings(bassBoost = 0f, virtualizer = 0f, balance = 0f)
        )
        val high = DspSnapshot(
            eqGains = List(30) { 6f },
            preampDb = 3f,
            masterVolumeDb = 0f,
            eqBypass = true,
            fx = FxSettings(bassBoost = 100f, virtualizer = 100f, balance = 0f)
        )

        val start = low.lerpTo(high, 0f)
        assertEquals(-6f, start.eqGains[0], 0.0001f)
        assertEquals(-3f, start.preampDb, 0.0001f)
        assertEquals(-12f, start.masterVolumeDb, 0.0001f)
        assertFalse(start.eqBypass)

        val mid = low.lerpTo(high, 0.5f)
        assertEquals(0f, mid.eqGains[0], 0.0001f)
        assertEquals(0f, mid.preampDb, 0.0001f)
        assertEquals(-6f, mid.masterVolumeDb, 0.0001f)
        assertEquals(50f, mid.fx.bassBoost, 0.0001f)
        assertTrue(mid.eqBypass) // mode diskrit berganti di tengah

        val end = low.lerpTo(high, 1f)
        assertEquals(6f, end.eqGains[29], 0.0001f)
        assertEquals(3f, end.preampDb, 0.0001f)
        assertEquals(0f, end.masterVolumeDb, 0.0001f)
        assertTrue(end.eqBypass)
        assertEquals(100f, end.fx.bassBoost, 0.0001f)
    }

    @Test
    fun licenseMac_cocok_dengan_salt_debug_fallback() {
        // local.properties (salt produksi) tidak di-commit, jadi di sini
        // BuildConfig.LICENSE_SALT bernilai fallback debug.
        val deviceCode = "A1B2-C3D4"
        val epochDay = java.time.LocalDate.of(2027, 12, 31).toEpochDay()
        val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply {
            init(javax.crypto.spec.SecretKeySpec(BuildConfig.LICENSE_SALT.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        }.doFinal("$deviceCode|$epochDay".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02X".format(it) }.take(8)
        assertEquals("B90099F6", mac)
    }

    @Test
    fun licenseState_dspAllowed_berdasarkan_status() {
        assertTrue(LicenseState(status = LicenseStatus.TRIAL).dspAllowed)
        assertTrue(LicenseState(status = LicenseStatus.ACTIVE).dspAllowed)
        assertFalse(LicenseState(status = LicenseStatus.EXPIRED).dspAllowed)
    }

    @Test
    fun dynamicsAntiClip_aktif_di_semua_preset() {
        val limiter = LimiterSettings().sanitized()
        val mbc = MbcSettings().sanitized()
        assertTrue(limiter.enabled)
        assertTrue(limiter.thresholdDb <= -3f)
        assertTrue(limiter.ratio >= 8f)
        assertTrue(limiter.attackMs <= 5f)
        assertTrue(mbc.enabled)
        assertTrue(mbc.thresholdDb <= -12f)
    }

    @Test
    fun configJson_encode_decode_roundTrip() {
        val settings = DspSettings(
            eq = EqSettings(gains = List(30) { it.toFloat() - 10f }, preampDb = 2.5f, bypass = false),
            mbc = MbcSettings(),
            limiter = LimiterSettings(),
            fx = FxSettings(bassBoost = 120f, virtualizer = 80f, balance = -10f),
            masterVolumeDb = -3f,
            punchyDynamics = PunchyDynamicsSettings()
        ).sanitized()
        val raw = ConfigJson.encode("  Horeg Test  ", settings)
        val decoded = ConfigJson.decode(raw)
        assertEquals("Horeg Test", decoded?.name)
        assertEquals(settings.eq.gains, decoded?.settings?.eq?.gains)
        assertEquals(2.5f, decoded?.settings?.eq?.preampDb ?: 0f, 0.0001f)
        assertEquals(-3f, decoded?.settings?.masterVolumeDb ?: 0f, 0.0001f)
        assertEquals(120f, decoded?.settings?.fx?.bassBoost ?: 0f, 0.0001f)
        assertEquals(null, ConfigJson.decode("{invalid"))
    }

    @Test
    fun builtIn_berisi_preset_aman() {
        assertEquals(5, EqPresets.builtIn.size)
        val setRafa = EqPresets.builtIn.first { it.id == EqPresets.SET_RAFA_ID }
        val horeg = EqPresets.builtIn.first { it.id == EqPresets.HOREG_ID }
        val gler = EqPresets.builtIn.first { it.id == EqPresets.GLER_ID }
        val bassHarmoni = EqPresets.builtIn.first { it.id == EqPresets.BASS_HARMONI_ID }
        val hiResMewah = EqPresets.builtIn.first { it.id == EqPresets.HIRES_MEWAH_ID }
        assertEquals("SET RAFA", setRafa.name)
        assertEquals("Horeg Rafa Audio", horeg.name)
        assertEquals("Gler Rafa Audio", gler.name)
        assertEquals("Bass Harmoni", bassHarmoni.name)
        assertEquals("Hi-Res Mewah", hiResMewah.name)
        listOf(horeg, gler).forEach { p ->
            assertEquals(30, p.gains.size)
            assertTrue("Sub-bass tidak boleh over: ${p.name}", p.gains.take(10).maxOrNull()!! <= 6f)
            assertTrue("Preamp harus memberi headroom: ${p.name}", p.preampDb <= -5f)
            assertTrue("BassBoost tidak boleh tumpang tindih: ${p.name}", p.bassBoost <= 150f)
        }
        assertEquals(30, setRafa.gains.size)
        assertTrue("SET RAFA butuh preamp headroom", setRafa.preampDb <= -6f)
        assertTrue("SET RAFA bass boost dalam batas", setRafa.bassBoost <= 200f)
        assertTrue("SET RAFA gain puncak dalam batas", setRafa.gains.maxOrNull()!! <= 7f)
        assertEquals(30, bassHarmoni.gains.size)
        assertTrue("Bass Harmoni perlu preamp headroom", bassHarmoni.preampDb <= -7f)
        assertTrue("Treble Bass Harmoni harus lembut", bassHarmoni.gains.takeLast(6).maxOrNull()!! <= -1.5f)
        assertTrue("Hi-Res Mewah perlu headroom", hiResMewah.preampDb <= -8f)
        assertTrue("Treble Hi-Res Mewah harus lembut", hiResMewah.gains.takeLast(6).maxOrNull()!! <= -1f)
    }

    @Test
    fun setRafa_membawa_konfigurasi_lengkap_json() {
        val p = EqPresets.setRafa
        assertEquals(-1.5f, p.masterVolumeDb ?: 0f, 0.0001f)

        val mbc = requireNotNull(p.mbc)
        assertTrue(mbc.enabled)
        assertEquals(-18f, mbc.thresholdDb, 0.0001f)
        assertEquals(1.75f, mbc.ratio, 0.0001f)
        assertEquals(15f, mbc.attackMs, 0.0001f)
        assertEquals(180f, mbc.releaseMs, 0.0001f)
        assertEquals(6f, mbc.kneeDb, 0.0001f)
        assertEquals(0f, mbc.preGainDb, 0.0001f)

        val limiter = requireNotNull(p.limiter)
        assertTrue(limiter.enabled)
        assertEquals(-3f, limiter.thresholdDb, 0.0001f)
        assertEquals(8f, limiter.ratio, 0.0001f)
        assertEquals(5f, limiter.attackMs, 0.0001f)
        assertEquals(100f, limiter.releaseMs, 0.0001f)

        val punchy = requireNotNull(p.punchyDynamics)
        assertTrue(punchy.enabled)
        assertEquals(-15f, punchy.band0.thresholdDb, 0.0001f)
        assertEquals(1.75f, punchy.band0.ratio, 0.0001f)
        assertEquals(2.5f, punchy.band0.preGainDb, 0.0001f)
        assertEquals(10f, punchy.band0.attackMs, 0.0001f)
        assertEquals(120f, punchy.band0.releaseMs, 0.0001f)
        assertEquals(6f, punchy.band0.kneeDb, 0.0001f)
        assertEquals(-20f, punchy.midHigh.thresholdDb, 0.0001f)
        assertEquals(2.75f, punchy.midHigh.ratio, 0.0001f)
        assertEquals(0f, punchy.midHigh.preGainDb, 0.0001f)
        assertEquals(-1.5f, punchy.limiter.thresholdDb, 0.0001f)
        assertEquals(9f, punchy.limiter.ratio, 0.0001f)
        assertEquals(2f, punchy.limiter.attackMs, 0.0001f)
        assertEquals(65f, punchy.limiter.releaseMs, 0.0001f)
        assertTrue(PunchyDynamicsSettings().enabled)
    }

    @Test
    fun pcmSpectrum_mendeteksi_nada_1khz_dan_senyap() {
        val n = PcmSpectrum.FFT_SIZE
        val samples = FloatArray(n) { i ->
            0.5f * kotlin.math.sin(2.0 * kotlin.math.PI * 1000.0 * i / 48000.0).toFloat()
        }
        val result = PcmSpectrum.analyze(samples, 48000, FloatArray(30))
        assertTrue(result.level > 0.2f)
        val dominant = result.bands.indices.maxByOrNull { result.bands[it] } ?: -1
        assertTrue("Band dominan di sekitar 1 kHz, dapat $dominant", dominant in 14..18)
        assertTrue(result.bands[dominant] > 0.05f)

        val silent = PcmSpectrum.analyze(FloatArray(n), 48000, FloatArray(30))
        assertEquals(0f, silent.level, 0.0001f)
        assertEquals(0f, silent.bands.maxOrNull() ?: 0f, 0.0001f)
    }

    @Test
    fun quickPresetIds_tersedia_di_library() {
        val ids = EqPresets.builtIn.map { it.id }.toSet()
        DspForegroundService.QUICK_PRESETS.forEach { (id, _) ->
            assertTrue("Quick preset id tidak ditemukan: $id", ids.contains(id))
        }
    }

    @Test
    fun updateChecker_isNewerVersion_hanya_signal_rilis_lebih_baru() {
        assertTrue(UpdateChecker.isNewerVersion("v2.1.0", "2.0.0", 2))
        assertTrue(UpdateChecker.isNewerVersion("2.0.1", "2.0.0", 2))
        assertTrue(UpdateChecker.isNewerVersion("3", "2.0.0", 2))
        assertFalse(UpdateChecker.isNewerVersion("v2.0.0", "2.0.0", 2))
        assertFalse(UpdateChecker.isNewerVersion("v1.9.9", "2.0.0", 2))
        assertFalse(UpdateChecker.isNewerVersion("", "2.0.0", 2))
    }

    @Test
    fun spatialLfoPan_berputar_penuh_L_ke_R() {
        assertEquals(0f, spatialLfoPan(0f, 0.2f), 0.001f)
        assertEquals(100f, spatialLfoPan(1.25f, 0.2f), 0.001f) // kuarter periode => kanan penuh
        assertEquals(0f, spatialLfoPan(2.5f, 0.2f), 0.001f)    // setengah periode => tengah
        assertEquals(-100f, spatialLfoPan(3.75f, 0.2f), 0.001f) // tiga perempat => kiri penuh
    }

    @Test
    fun roundDb_snap_setengah_dan_mengapit() {
        assertEquals(0.5f, roundDb(0.4f), 0.0001f)
        assertEquals(-1f, roundDb(-1.2f), 0.0001f)
        assertEquals(EQ_MAX_DB, roundDb(99f), 0.0001f)
        assertEquals(EQ_MIN_DB, roundDb(-99f), 0.0001f)
    }
}
