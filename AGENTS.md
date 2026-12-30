# AGENTS.md — RafaDSP 2.0

Panduan ini dibaca otomatis oleh OpenCode (lokal maupun GitHub Actions) saat bekerja di repositori ini.

## Ringkasan Proyek

- **Repo:** `raziffahmi2890-sketch/dsp30eq_new`
- **Aplikasi:** RafaDSP 2.0 — pengolah audio output global Android (equalizer, multi-band compression, limiter).
- **Package:** `com.rafa.audiodsp`
- **Stack:** Kotlin 1.9.23, Android Gradle Plugin 8.3.0, Jetpack Compose (BOM 2024.05.00), Material 3, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`.
- **SDK:** compileSdk/targetSdk 34, minSdk 26.

## Arsitektur

- `app/src/main/java/com/rafa/audiodsp/DspAudioEngine.kt` — wrapper `android.media.audiofx.DynamicsProcessing` (10-band EQ, MBC, limiter). Mengekspos `StateFlow<EngineState>` dan `applyPreset(gains)`.
- `app/src/main/java/com/rafa/audiodsp/DspForegroundService.kt` — foreground service `START_STICKY` bertipe `mediaPlayback` agar DSP tetap aktif di background.
- `app/src/main/java/com/rafa/audiodsp/HomeScreen.kt` — UI konsol 30-band bergaya TaGunner EQ; 30 fader dipetakan/dirata-rata ke 10 band DSP.
- `app/src/main/java/com/rafa/audiodsp/CommonComponents.kt` — komponen UI konsol yang dapat dipakai ulang (`ConsoleFader`, dll.).
- `app/src/main/java/com/rafa/audiodsp/MainActivity.kt` — activity utama (sudah ada, direferensikan manifest).
- `app/src/main/java/com/rafa/audiodsp/AnalogFader.kt` — 30 fader EQ dengan LED strip spektrum opsional (`showMeter`, `meterLevel` dibaca di draw phase saja).
- `app/src/main/java/com/rafa/audiodsp/SpectrumAnalyzer.kt` — `Visualizer(0)` global output, `StateFlow<SpectrumState>` (30 band + `instantPeak` untuk Clip Guard).
- `app/src/main/java/com/rafa/audiodsp/AnalyzerConsole.kt` — `SpectrumGraph` 180 bar (90 pada mode ECO), overlay kurva EQ, batching `Path` 16 bucket warna.
- `app/src/main/java/com/rafa/audiodsp/DspViewModel.kt` — UDF `StateFlow<UiState>`, `syncSpectrumLifecycle` (satu-satunya otoritas analyzer), Clip Guard, A/B morph, Quick Preset sync.

## Kondisi Repo Saat Ini (perlu diketahui sebelum mengubah kode)

- Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`) dan `MainActivity.kt` **sudah ada**; proyek dapat di-build langsung.
- Build rilis (`assembleRelease`) **wajib** memiliki `license.salt` di `local.properties` atau `LICENSE_SALT` di environment; fallback salt debug ditolak oleh guard di `app/build.gradle.kts`.
- R8/minify aktif hanya untuk rilis yang ditandatangani (`release.storeFile`, `release.storePassword`, `release.keyAlias`, `release.keyPassword`).
- Jangan mengembalikan refactor lama yang rusak; jaga file tetap utuh dan bisa dikompilasi.

## Konvensi

- Selalu jaga perubahan tetap koheren dan bisa dikompilasi; jangan tinggalkan stub, file terpotong, atau import hilang.
- Pertahankan package `com.rafa.audiodsp` dan penamaan file yang sudah ada.
- UI: tema gelap ala konsol pro-audio, Material 3, aksen cyan `#00F3FF`, panel charcoal (`#161622` / `#1A1A24`).
- Gunakan API native `DynamicsProcessing`; hindari library DSP pihak ketiga yang berat.
- Jangan mengubah API publik tanpa memperbarui semua pemanggilnya.
- Jangan pernah commit `local.properties`, keystore, token, atau API key.
- Pada otomasi GitHub: kerjakan perubahan di branch fitur dan buka Pull Request; jangan push langsung ke `main`.

## Verifikasi

- Setelah mengubah kode Kotlin/Gradle: jalankan `./gradlew :app:assembleDebug :app:testDebugUnitTest`, lalu perbaiki error sebelum selesai.
- Untuk uji di perangkat fisik: `adb install app/build/outputs/apk/debug/app-debug.apk` (hapus versi lama bila tanda tangan berbeda).
- Jaga diff tetap kecil dan fokus pada permintaan.
