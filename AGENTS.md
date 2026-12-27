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
- `app/src/main/java/com/rafa/audiodsp/MainActivity.kt` — **belum ada** (manifest sudah mereferensikan `.MainActivity`).

## Kondisi Repo Saat Ini (perlu diketahui sebelum mengubah kode)

- Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`) belum ada — perlu di-generate sebelum build.
- `MainActivity.kt` belum dibuat sehingga aplikasi belum bisa dijalankan.
- `HomeScreen.kt` / `CommonComponents.kt` kemungkinan masih memiliki referensi yang belum lengkap (mis. `AudioDeviceProfileManager`, `Frequencies`, signature `Header`). Perbaiki error kompilasi sebelum menambah fitur baru.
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

- Setelah mengubah kode Kotlin/Gradle: jalankan `./gradlew assembleDebug` (setelah wrapper tersedia) atau `gradle assembleDebug`, lalu perbaiki error sebelum selesai.
- Jaga diff tetap kecil dan fokus pada permintaan.
