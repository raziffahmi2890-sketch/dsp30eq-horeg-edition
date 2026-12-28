# RafaDSP 2.0 — Global Audio Processor for Android

![RafaDSP Logo](app/src/main/res/mipmap-xxxhdpi/ic_launcher.png)

**RafaDSP 2.0** adalah aplikasi pemroses audio output global tingkat lanjut untuk Android (kompatibel dari Android 8.0 Oreo / API 26 hingga Android 14 / API 34). Dirancang khusus dengan antarmuka konsol pro-audio gelap, engine DSP real-time latensi rendah berbasis API native Android (`DynamicsProcessing`), serta visualisasi spektrum kelas studio (*DAW-grade*).

---

## 🌟 Fitur Utama

1. **Equalizer Grafis 30-Band ISO (1/3 Octave)**
   - Kontrol fader analog presisi untuk 30 band frekuensi.
   - Dipetakan secara cerdas dan efisien ke 10 band hardware DSP native (`DynamicsProcessing`).
   - Mendukung dua mode kurva: *Analog Fader* dan *Touch Draw Curve*.

2. **Multi-Band Compression (MBC) & Limiter**
   - Pengaturan kompresi multi-band untuk menjaga dinamika audio tetap padat dan bertenaga.
   - Limiter built-in untuk mencegah *clipping* atau distorsi digital pada volume tinggi.

3. **Audio FX & Pre-Amp**
   - **Pre-Amp Gain**: Pengaturan *headroom* input dari -15 dB hingga +15 dB.
   - **Bass Boost**: Penguatan sub-bass mendalam ala sound system *Horeg*.
   - **Stereo Widener**: Perluasan panggung suara (*soundstage*).
   - **Channel Balance**: Pengaturan keseimbangan L/R.

4. **Preset Library Lengkap (9 Slot Factory + User Presets)**
   - Preset bawaan: `Flat`, `Bass Boost`, `Horeg` (Karakter sub-bass kuat & punchy), `Horeg Dangdut` (Kendang/ketipung bulat & vokal jernih), `Horeg Karnaval` (Outdoor maksimal), `Vocal`, `Rock`, `Jazz`, dan `Hi-Res`.
   - Kemampuan menyimpan, memuat, dan menghapus preset kustom pengguna.

5. **Real-Time DAW-Grade Spectrum Analyzer**
   - Visualisasi spektrum 60-bar berkerapatan tinggi dengan interpolasi mulus.
   - Indikator **Peak Hold & Decay** (puncak tertahan yang turun secara gravitasi ala DAW profesional).
   - Metering level & *peak* real-time presisi tinggi.

6. **Foreground Service Berkelanjutan**
   - Berjalan stabil di latar belakang (tipe `mediaPlayback`) sehingga DSP tetap aktif meskipun aplikasi diminimalkan atau layar mati.

7. **Sistem Lisensi Offline & Auto-Update Checker**
   - Aktivasi lisensi offline berbasis HMAC-SHA256 yang aman.
   - Fitur pengecekan pembaruan otomatis (*Auto-Update Checker*) terintegrasi dengan GitHub Releases API.

---

## 🛠️ Tech Stack

- **Bahasa**: Kotlin 1.9.23
- **UI Framework**: Jetpack Compose (BOM 2024.05.00), Material 3
- **Architecture**: MVVM + Unidirectional Data Flow (UDF)
- **Audio Core**: `android.media.audiofx.DynamicsProcessing` (Native Android API)
- **Build System**: Gradle 8.6, Android Gradle Plugin 8.3.0

---

## 📱 Panduan Build & Instalasi

### 1. Prasyarat
- JDK 17
- Android SDK (compileSdk/targetSdk 34, minSdk 26)

### 2. Membangun APK Debug (Pengujian Lokal)
```bash
./gradlew assembleDebug
```
APK debug akan tersedia di: `app/build/outputs/apk/debug/app-debug.apk`

### 3. Membangun APK Rilis (Production)
Pastikan file `local.properties` Anda dikonfigurasi dengan path keystore dan *secret salt* rilis, lalu jalankan:
```bash
./gradlew assembleRelease
```
APK rilis bertanda tangan akan tersedia di: `app/build/outputs/apk/release/app-release.apk`

---

## 📄 Lisensi & Hak Cipta

Dikembangkan oleh **Rafa Audio**. Seluruh hak cipta dilindungi undang-undang. Tidak diperkenankan mendistribusikan ulang versi modifikasi tanpa izin resmi.
