# AGENTS.md — RafaDSP 2.2.0

Panduan ini dibaca otomatis oleh OpenCode (lokal maupun GitHub Actions) saat bekerja di repositori ini.

## Ringkasan Proyek

- **Repo:** `raziffahmi2890-sketch/dsp30eq-horeg-edition`
- **Aplikasi:** RafaDSP 2.2.0 (`versionCode 4`) — pengolah audio output global Android (equalizer, multi-band compression, limiter).
- **Package:** `com.rafa.audiodsp`
- **Stack:** Kotlin 1.9.23, Android Gradle Plugin 8.3.0, Jetpack Compose (BOM 2024.05.00), Material 3, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`.
- **SDK:** compileSdk/targetSdk 34, minSdk 26.

## Arsitektur

- `DspAudioEngine.kt` — wrapper `android.media.audiofx.DynamicsProcessing` (10-band EQ, MBC, limiter). Mengekspos `StateFlow<EngineState>` dan `applyPreset(gains)`.
- `DspModels.kt` — model tipe-aman `DspSettings`/`EqSettings`/`MbcSettings`/`LimiterSettings`/`PunchyDynamicsSettings`/`FxSettings` beserta `sanitized()` dan konstanta rentang.
- `DspForegroundService.kt` — foreground service `START_STICKY` bertipe `mediaPlayback`. Aksi notifikasi: toggle **Bypass EQ/Master ON**, **Stop DSP**, preset cepat **Horeg** & **Gler**.
- `MainActivity.kt` — activity utama; memulai `DspForegroundService`.
- `HomeScreen.kt` — shell konsol + routing rack (EQ/Dynamics/FX/Presets/Analyzer) dan dialog aktivasi.
- `CommonComponents.kt` / `EqConsoleComponents.kt` — komponen UI konsol (`ConsoleHeader`, panel, chip, tombol).
- `AnalogFader.kt` — 30 fader EQ dengan LED strip spektrum opsional (`showMeter`, `meterLevel` dibaca di draw phase saja).
- `RackScreens.kt` / `DynamicsConsole.kt` / `FxConsole.kt` — layar EQ, Dynamics (termasuk tombol **ANTI-CLIP**), dan FX (termasuk 8D Spatial).
- `Presets.kt` — `EqPreset`, preset bawaan **Horeg Rafa Audio** & **Gler Rafa Audio**, `ConfigJson` (serialisasi profil `.rafadsp`), `PresetRepository`.
- `PresetsConsole.kt` — rack Presets: library, A/B compare + morph 300 ms, device profile, **EXPORT/IMPORT `.rafadsp`** via SAF.
- `SpectrumAnalyzer.kt` — `Visualizer(0)` global output, `StateFlow<SpectrumState>` (30 band + `instantPeak` untuk Clip Guard).
- `AnalyzerConsole.kt` — `SpectrumGraph` 180 bar (90 pada mode ECO), overlay kurva EQ, batching `Path` 16 bucket warna.
- `DspViewModel.kt` — UDF `StateFlow<UiState>`, `syncSpectrumLifecycle` (satu-satunya otoritas analyzer), Clip Guard, A/B morph, ekspor/impor JSON.
- `Frequencies.kt` — konstanta 30 band ISO 1/3-oktaf. `AudioDeviceProfileManager.kt` — profil per jenis perangkat output.
- `LicenseManager.kt` / `LicenseScreen.kt` — aktivasi offline HMAC-SHA256; label header `AKTIVASI` (trial/expired) → `AKTIF`; dialog menampilkan QRIS `RAFA_mart` + donasi DANA/QRis + WA admin.
- `UpdateChecker.kt` — cek pembaruan via GitHub Releases API. `tools/generate_license.py` — generator kode aktivasi admin (membaca salt dari `local.properties`).

Semua file di `app/src/main/java/com/rafa/audiodsp/`.

## Kondisi Repo Saat Ini (perlu diketahui sebelum mengubah kode)

- Gradle wrapper dan `MainActivity.kt` **sudah ada**; proyek dapat di-build langsung. Rilis publik terakhir: **v2.2.0** di GitHub Releases (APK bertanda tangan dari CI).
- `local.properties` **sengaja tidak ada** di worktree (berisi kredensial; sudah dihapus). Build debug tetap jalan (salt debug fallback). Build rilis lokal membutuhkan `LICENSE_SALT` di environment **atau** `local.properties` berisi `license.salt` + kredensial keystore — guard di `app/build.gradle.kts` menolak fallback debug untuk rilis.
- R8/minify aktif hanya untuk rilis yang ditandatangani (`release.storeFile`, `release.storePassword`, `release.keyAlias`, `release.keyPassword`, atau env `KEYSTORE_PATH`/`KEYSTORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD`).
- **CI rilis** (`.github/workflows/build-and-release.yml`): pada tag `v*` mem-build APK dan, bila variabel `CI_RELEASE_ENABLED=true`, menerbitkan GitHub Release. Secret repo wajib terisi: `LICENSE_SALT`, `KEYSTORE_BASE64` (keystore base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Job release memakai `permissions: contents: write`.
- Jangan mengembalikan refactor lama yang rusak; jaga file tetap utuh dan bisa dikompilasi.

## Strategi Efisiensi Free Tier (WAJIB DIPATUHI)
- **Ringkas & Langsung:** Jangan berikan basa-basi. Jika diminta kode, berikan kode saja. Jika diminta penjelasan, berikan dalam bentuk poin singkat.
- **Batasi Konteks:** Hanya baca file yang benar-benar dibutuhkan. Jangan membaca seluruh struktur folder kecuali diminta.
- **Satu Langkah per Prompt:** Jangan pernah menulis rencana panjang jika bisa langsung dieksekusi. Selesaikan tugas dalam sesedikit mungkin iterasi.
- **Hindari Loop:** Jika kode sudah benar, jangan meminta verifikasi ulang kecuali Anda yakin ada kesalahan.
- **Gunakan Model Flash:** Pastikan Anda menggunakan Gemini 1.5 Flash.

- Pertahankan package `com.rafa.audiodsp` dan penamaan file yang sudah ada.
- UI: tema gelap ala konsol pro-audio, Material 3, aksen cyan `#00F3FF`, panel charcoal (`#161622` / `#1A1A24`).
- Gunakan API native `DynamicsProcessing`; hindari library DSP pihak ketiga yang berat.
- Jangan mengubah API publik tanpa memperbarui semua pemanggilnya.
- Jangan pernah commit `local.properties`, keystore, token, atau API key.
- Pada otomasi GitHub: kerjakan perubahan di branch fitur dan buka Pull Request; jangan push langsung ke `main`.

## Verifikasi

- Setelah mengubah kode Kotlin/Gradle: jalankan `./gradlew :app:assembleDebug :app:testDebugUnitTest`, lalu perbaiki error sebelum selesai.
- Untuk uji di perangkat fisik: uninstall versi lama bila tanda tangan berbeda (debug vs release), lalu `adb install app/build/outputs/apk/debug/app-debug.apk`.
- Jaga diff tetap kecil dan fokus pada permintaan.
