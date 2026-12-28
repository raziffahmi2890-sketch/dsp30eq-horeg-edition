# Trial & Aktivasi Offline — RafaDSP 2.0

## Alur
- **Trial 7 hari** sejak pertama kali aplikasi dijalankan. Badge di header menampilkan sisa hari (mis. `7H`).
- Setelah trial habis, **DSP global dikunci** (`master OFF`, foreground service tidak mengaktifkan engine). Semua preset, profil perangkat, dan pengaturan tetap tersimpan.
- Badge lisensi di header dapat diklik kapan saja untuk membuka dialog aktivasi.
- Kode aktivasi berlaku sampai tanggal tertentu dan terikat pada perangkat (Android ID ter-hash).

## Format kode
```
RAFA-YYYYMMDD-XXXXXXXX
```
`XXXXXXXX` = 8 karakter pertama HMAC-SHA256(salt, `"<KODE_PERANGKAT>|<epochDay>"`) dalam huruf besar.

## Pembuat & kontak aktivasi
- **Pembuat:** Rafa Audio
- **WhatsApp aktivasi:** `+6287812412047` (tombol `CHAT WA` di layar lisensi membuka WhatsApp dengan pesan berisi kode perangkat)

## Membuat kode aktivasi (admin)
1. Minta **KODE PERANGKAT** (`XXXX-XXXX`) dari layar aktivasi di aplikasi (tombol `SALIN`), atau langsung lewat tombol `CHAT WA` ke `+6287812412047`.
2. Untuk rilis produksi, isi `license.salt=<string-rahasia>` di `local.properties` (file ini **tidak di-commit**) atau lewat secret CI saat build. Debug memakai salt bawaan `rafadsp-debug-local-activation`.
3. Jalankan:
   ```bash
   python tools/generate_license.py --device A1B2-C3D4 --days 365
   # atau tanggal pasti:
   python tools/generate_license.py --device A1B2-C3D4 --until 2027-12-31
   ```
4. Kirim kode hasil generate ke pengguna; masukkan di aplikasi lalu tekan `AKTIVASI`.

## Catatan keamanan
- Verifikasi sepenuhnya offline; tidak ada server/API key di repositori.
- `license.salt` disuntikkan ke `BuildConfig.LICENSE_SALT` dari `local.properties` saat build; jangan pernah meng-commit `local.properties`.
- Perubahan jam sistem mundur terdeteksi lewat `last_seen_ms` dan mengunci trial.
- Untuk proteksi lebih kuat pada rilis publik, gunakan salt unik per rilis dan/atau tanda tangan APK (Play App Signing).
