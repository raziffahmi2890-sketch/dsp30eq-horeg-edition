# RafaDSP 2.2.2 — Global Audio Processor for Android

![RafaDSP Logo](app/src/main/res/mipmap-xxxhdpi/ic_launcher.png)

**RafaDSP 2.2.2** adalah aplikasi pemroses audio output global untuk Android (API 26–34) dengan antarmuka konsol pro-audio gelap, engine DSP real-time berbasis API native `DynamicsProcessing`, dan visualisasi spektrum *DAW-grade*.

---

## 🌟 Fitur Utama

1. **Equalizer Grafis 30-Band ISO (1/3 Octave) + LED Strip**
   - 30 fader analog presisi (mode *Fader*) atau *Touch Draw Curve*, dipetakan ke 10 band hardware DSP native.
   - **LED strip spektrum per fader** (tombol `RESPON VISUAL`, default aktif bila izin mikrofon diberikan): 16/20 segmen, warna mengikuti spektrum, *peak hold & decay* lokal, meredup saat BYPASS.
   - Tombol `FLAT` untuk reset kurva ke 0 dB.

2. **Dynamics Anti-Clip (berlaku global untuk semua preset)**
   - **MBC**: ON, threshold −14 dB, ratio 2,5:1, attack 5 ms, release 120 ms, knee 6 dB.
   - **Master Limiter**: ON, ceiling −3 dB, ratio 12:1, attack 0,5 ms, release 80 ms.
   - Tombol `ANTI-CLIP` di rack Dynamics untuk mengembalikan setingan ini kapan saja.
   - **Clip Guard** (opsional, default OFF): penurunan master otomatis maks 3 dB bila terdeteksi puncak ekstrem.

3. **Audio FX & 8D Spatial**
   - Pre-Amp ±15 dB, Bass Boost, Stereo Widener (*Virtualizer*), L/R Balance, Master Volume.
   - **8D Spatial**: modulasi LFO pan L/R ±10 dB + virtualizer untuk efek berputar di kepala lewat headphone, dengan pilihan `SLOW / NORM / FAST`.

4. **Preset & A/B Compare**
   - Preset bawaan: **`Horeg Rafa Audio`** (empuk & nendang di 80–100 Hz) dan **`Gler Rafa Audio`** (sub ketat, presence 1–6 kHz terbuka), serta preset kustom pengguna.
   - **A/B Compare + Morph 300 ms** (`SET A/B`, `REC A/B`, `MORPH/INSTANT`) untuk membandingkan dua konfigurasi tanpa *click*.
   - Ekspor/impor profil **`.rafadsp`** (JSON) melalui Storage Access Framework.

5. **Real-Time Spectrum Analyzer (180 bar)**
   - 180 bar rapat (90 bar pada **mode ECO**), interpolasi smoothstep, batching `Path` 16 bucket warna tidak merata untuk gradasi halus & performa ~60 fps.
   - **Overlay kurva EQ 30-band** + garis referensi 0 dB, indikator frekuensi dominan, **readout band saat disentuh** (frekuensi, dB, gain EQ), *Peak Hold & Decay*, VU meter, serta info perangkat output.

6. **Foreground Service & Kontrol Cepat**
   - Service `START_STICKY` bertipe `mediaPlayback` menjaga DSP tetap aktif di latar belakang.
   - Aksi notifikasi: **`Bypass EQ`/`Master ON`** (toggle master satu ketuk), **`Stop DSP`**, **`Horeg`**, **`Gler`**; sinkronisasi otomatis dengan UI.
   - Mode **ECO** menonaktifkan LED strip & memangkas spectrum menjadi 90 bar.
   - **Floating Controller**: Tombol melayang untuk kontrol cepat dari aplikasi lain, kini dengan fitur *Magnetic Docking* dan *Auto-Transparency*.

7. **Lisensi Offline, Donasi & Auto-Update**
   - Aktivasi offline HMAC-SHA256; label `AKTIVASI` berubah menjadi `AKTIF` saat lisensi aktif.
   - Layar aktivasi mencantumkan: **Silahkan DONASI by DANA atau QRis — hubungi admin WA +6287812412047**.
   - Pengecekan pembaruan otomatis via GitHub Releases API dengan perbandingan versi semantik.

---

## 🛠️ Tech Stack

- **Bahasa**: Kotlin 1.9.23, JVM 17
- **UI**: Jetpack Compose (BOM 2024.05.00), Material 3
- **Arsitektur**: MVVM + Unidirectional Data Flow (`StateFlow<UiState>`)
- **Audio Core**: `android.media.audiofx.DynamicsProcessing`, `Visualizer(0)`
- **Build**: Gradle 8.6, Android Gradle Plugin 8.3.0, R8 untuk rilis bertanda tangan
- **Versi**: `versionCode = 6`, `versionName = "2.2.2"`

---

## 📱 Panduan Build & Instalasi

### Prasyarat
- JDK 17, Android SDK (compileSdk/targetSdk 34, minSdk 26)

### Debug + Unit Test
```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```
APK: `app/build/outputs/apk/debug/app-debug.apk`

### Rilis (Production)
`local.properties` **wajib** berisi `license.salt` (atau env `LICENSE_SALT`) dan kredensial keystore (`release.storeFile`, `release.storePassword`, `release.keyAlias`, `release.keyPassword`). Build rilis tanpa salt ditolak oleh guard di `app/build.gradle.kts`.
```bash
./gradlew :app:assembleRelease
```
APK bertanda tangan: `app/build/outputs/apk/release/app-release.apk`

Instal ke perangkat:
```bash
adb uninstall com.rafa.audiodsp
adb install app/build/outputs/apk/release/app-release.apk
```

---

## 📄 Lisensi & Hak Cipta

Dikembangkan oleh **Rafa Audio**. Seluruh hak cipta dilindungi undang-undang. Tidak diperkenankan mendistribusikan ulang versi modifikasi tanpa izin resmi.