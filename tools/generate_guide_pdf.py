"""Generator Buku Panduan RafaDSP (PDF) - hanya memakai Python stdlib.

Hasil: app/src/main/assets/panduan-rafadsp.pdf
Jalankan ulang setelah mengubah isi panduan:
    python tools/generate_guide_pdf.py
"""

from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "app/src/main/assets/panduan-rafadsp.pdf"

# (gaya, teks) - gaya: title | h1 | h2 | body | bullet | note
CONTENT = [
    ("title", "RafaDSP 2.2.0"),
    ("title2", "BUKU PANDUAN PENGGUNA"),
    ("note", "Equalizer 30-Band - Dynamics Anti-Clip - FX & 8D Spatial - Preset - Analyzer"),
    ("body", "Buku panduan ini menjelaskan cara memakai aplikasi RafaDSP: mulai dari menyetel equalizer 30 band, memakai preset Horeg Rafa Audio dan Gler Rafa Audio, menjaga audio tetap aman dengan Dynamics Anti-Clip, sampai mengekspor profil .rafadsp dan mengaktifkan lisensi. Bacalah berurutan bila baru pertama kali memakai, atau lompat langsung ke bab yang dibutuhkan."),
    ("h1", "1. Sekilas RafaDSP"),
    ("body", "RafaDSP adalah pengolah audio output global untuk Android (API 26 ke atas). Suaranya diproses lewat API native Android DynamicsProcessing pada sesi audio global, sehingga efeknya berlaku untuk semua aplikasi pemutar musik/video, bukan hanya di dalam RafaDSP."),
    ("bullet", "- Aktifkan Master (tombol ON di kanan atas) agar DSP bekerja."),
    ("bullet", "- Service latar belakang menjaga DSP tetap aktif saat layar mati."),
    ("bullet", "- Izin aplikasi: RECORD_AUDIO untuk visualizer spektrum, POST_NOTIFICATIONS untuk notifikasi kontrol."),
    ("bullet", "- Bila suara hilang, gunakan tombol Stop DSP di notifikasi, lalu nyalakan lagi Master."),
    ("h1", "2. Rack EQUALIZER - Cara Setting EQ"),
    ("body", "Layar EQ berisi 30 fader ISO 1/3-oktaf dari 25 Hz sampai 20 kHz. Pengaturan pengguna dipetakan ke 10 band perangkat keras DynamicsProcessing. Geser fader untuk mengubah gain tiap band (rentang -15 s.d. +15 dB, langkah 0,1 dB). Ketuk dua kali (double-tap) pada satu fader untuk mengembalikannya ke 0 dB. Tombol FLAT meratakan seluruh kurva. Mode FADER untuk menggeser satu per satu; mode DRAW untuk menggambar kurva dengan menyeret jari."),
    ("h2", "Fungsi tiap rentang frekuensi"),
    ("bullet", "- 25-60 Hz (sub-bass): fondasi dan getaran. Naikkan sedikit untuk sound system horeg; berlebihan membuat speaker cepat lelah/clipping."),
    ("bullet", "- 63-125 Hz (bass): pukulan (punch) kick. Area utama preset Horeg Rafa Audio."),
    ("bullet", "- 160-500 Hz (low-mid): kehangatan nada. Berlebihan menumpuk dan terdengar keruh (muddy)."),
    ("bullet", "- 630 Hz-2 kHz (mid): vokal dan instrumen utama. Jaga seimbang agar tidak menusuk."),
    ("bullet", "- 2,5-6 kHz (presence): kejernihan dan detail vokal. Area andalan preset Gler Rafa Audio."),
    ("bullet", "- 8-20 kHz (treble/air): desis dan kilau. Sedikit saja; terlalu banyak terdengar tajam/pedas."),
    ("h2", "Pre-Amp dan headroom"),
    ("body", "Pre-Amp (-15 s.d. +15 dB) mengatur level sebelum EQ. Aturan praktis anti-pecah: bila banyak fader dinaikkan di atas +3 dB, turunkan Pre-Amp seimbang (preset Horeg memakai -6 dB, Gler -5 dB). Naikkan volume dari sumber/aplikasi pemutar, bukan dari menumpuk gain EQ."),
    ("h2", "LED strip dan bypass"),
    ("body", "Tombol RESPON VISUAL menyalakan strip LED spektrum di sisi tiap fader (membutuhkan izin mikrofon). Tombol EQ ON/OFF melakukan bypass EQ tanpa mengubah kurva yang disimpan - cocok untuk membandingkan sebelum/sesudah secara cepat."),
    ("h1", "3. Preset Bawaan"),
    ("bullet", "- Horeg Rafa Audio: sub lembut, pukulan kuat di 63-125 Hz, bass boost + virtualizer 100. Cocok untuk speaker/bluetooth yang ingin bunyi besar dan nendang."),
    ("bullet", "- Gler Rafa Audio: sub ketat, presence 1-6 kHz terbuka, bass boost 60, virtualizer 180. Cocok untuk vokal jernih dan panggung lega."),
    ("bullet", "- Ketuk nama preset di rack PRESETS untuk langsung menerapkan. Preset buatan sendiri disimpan dengan tombol SAVE setelah mengisi Nama preset."),
    ("body", "Saran mendengarkan: dengarkan lagu yang sama bergantian antara FLAT, Horeg, dan Gler pada volume sedang. Pilih yang paling nyaman di telinga, lalu sesuaikan sedikit dengan fader. Telinga yang lelah akan terdengar salah menilai - istirahat sejenak sebelum menyimpulkan."),
    ("h1", "4. Rack DYNAMICS - Anti-Clip"),
    ("body", "Dynamics menjaga puncak sinyal agar tidak clipping/distorsi. Nilai bawaan global (berlaku di semua preset) adalah Multi-Band Compressor aktif (threshold -14 dB, ratio 2,5:1, attack 5 ms, release 120 ms, knee 6 dB) dan Limiter aktif (ceiling -3 dB, ratio 12:1, attack 0,5 ms, release 80 ms). Tombol ANTI-CLIP hijau di rack Dynamics mengembalikan setelan aman ini kapan pun pengaturan diubah."),
    ("h2", "Kapan perlu mengubah Dynamics?"),
    ("bullet", "- Suara pecah saat bass besar: turunkan Pre-Amp dulu, lalu periksa limiter masih ON dan ceiling tidak di atas -1 dB."),
    ("bullet", "- Suara terlalu tertekan/flat: naikkan threshold MBC sedikit (mis. -10 dB) atau turunkan ratio."),
    ("bullet", "- Punchy Dynamics: mode kompresi agresif opsional; aktifkan hanya bila tahu efeknya, matikan bila suara terasa sesak."),
    ("bullet", "- Clip Guard (opsional, default OFF): menurunkan master otomatis maksimum 3 dB bila terdeteksi puncak ekstrem."),
    ("h1", "5. Rack FX"),
    ("bullet", "- Bass Boost (0-1000): menambah energi sub/bass. Mulai dari 60-180, naikkan perlahan sambil mendengarkan titik pecah."),
    ("bullet", "- Virtualizer / Stereo Widener (0-1000): melebarakan panggung stereo. Terlalu besar membuat vokal tengah ikut melebar dan tipis."),
    ("bullet", "- Balance L/R: geser posisi suara kiri-kanan; kembalikan ke tengah untuk pemakaian normal."),
    ("bullet", "- Master Volume: volume akhir setelah DSP (-60 s.d. +12 dB). Pakai untuk menyesuaikan kenyaringan antar preset."),
    ("bullet", "- 8D Spatial: efek berputar di kepala lewat headphone dengan kecepatan SLOW/NORM/FAST. Gunakan volume sedang dan matikan bila pusing."),
    ("h1", "6. Rack PRESETS"),
    ("h2", "A/B Compare dan Morph"),
    ("body", "Tombol SET A / SET B menyimpan konfigurasi saat ini ke slot A/B. REC A / REC B memanggilnya kembali. Mode MORPH 300ms beralih halus tanpa bunyi klik; mode INSTANT langsung berganti. Berguna untuk membandingkan dua kurva pada lagu yang sama."),
    ("h2", "Device Profile"),
    ("body", "Profil per jenis perangkat output (Speaker, Wired Headset, Bluetooth) menyimpan setelan khusus tiap perangkat. SAVE TO THIS DEVICE menyimpan kurva aktif ke profil perangkat yang sedang dipakai; LOAD memanggilnya. Dengan AUTO ON, profil berganti otomatis mengikuti perangkat keluar/terhubung."),
    ("h2", "Ekspor / Impor profil .rafadsp"),
    ("bullet", "- EXPORT: menyimpan seluruh konfigurasi (EQ, MBC, Limiter, FX, Master Volume) sebagai berkas .rafadsp (format JSON) lewat dialog simpan Android."),
    ("bullet", "- IMPORT: membuka berkas .rafadsp, langsung menerapkan isinya, dan menambahkannya sebagai preset USER."),
    ("bullet", "- Berkas .rafadsp aman dibagikan untuk memindahkan setting antar ponsel."),
    ("h1", "7. Rack ANALYZER"),
    ("body", "Spektrum real-time 180 bar (90 bar pada mode ECO) dari Visualizer global. Overlay kurva EQ menunjukkan bentuk kurva 30 band terhadap garis referensi 0 dB. Sentuh/geser pada grafik untuk membaca frekuensi, dB spektrum, dan gain EQ pada posisi tersebut. Indikator frekuensi dominan dan Peak Hold membantu melihat band mana yang sedang paling kuat. Mode ECO menghemat baterai dengan mematikan LED strip fader dan memangkas grafik."),
    ("h1", "8. Notifikasi Kontrol Cepat"),
    ("bullet", "- Bypass EQ / Master ON: mematikan/menyalakan seluruh DSP satu ketuk tanpa membuka aplikasi. Label berubah mengikuti status."),
    ("bullet", "- Stop DSP: mematikan engine dan menghentikan service."),
    ("bullet", "- Horeg / Gler: langsung menerapkan preset bawaan dari panel notifikasi."),
    ("h1", "9. Aktivasi Lisensi dan Donasi"),
    ("body", "Status awal aplikasi adalah masa trial. Label di header bertuliskan AKTIVASI selama trial/habis, dan berubah menjadi AKTIF setelah lisensi diaktifkan. Aktivasi sepenuhnya offline: hubungi admin WhatsApp +6287812412047 (atau melalui tombol CHAT WA di dialog aktivasi) untuk mendapatkan kode sesuai kode perangkat di dialog. Dukung pengembangan aplikasi dengan DONASI by DANA atau QRis melalui kode QR RAFA_mart yang tampil di dialog yang sama."),
    ("h1", "10. Pemecahan Masalah"),
    ("bullet", "- Tidak ada suara sama sekali: pastikan Master ON, izin notifikasi diberikan, dan coba Stop DSP lalu nyalakan lagi."),
    ("bullet", "- Suara pecah/sember: turunkan Pre-Amp, tekan ANTI-CLIP, turunkan Bass Boost, hindari menumpuk banyak fader di atas +6 dB."),
    ("bullet", "- Spektrum kosong: izinkan RECORD_AUDIO saat diminta, lalu buka/kembali ke rack EQ atau ANALYZER."),
    ("bullet", "- Bluetooth terasa tertunda: itu karakteristik jalur Bluetooth; gunakan mode wired untuk referensi paling akurat."),
    ("bullet", "- Kurva berubah sendiri saat ganti perangkat: periksa AUTO device profile, atau matikan bila ingin satu kurva untuk semua perangkat."),
    ("bullet", "- Aplikasi tertutup sistem saat lama tidak dibuka: buka kembali RafaDSP; service akan hidup lagi dan konfigurasi terakhir dipulihkan."),
    ("h1", "11. Resep Cepat Memulai"),
    ("bullet", "- Speaker / sound system besar: preset Horeg Rafa Audio, Pre-Amp -6 dB, Bass Boost naikkan perlahan sampai nyaman, ANTI-CLIP aktif."),
    ("bullet", "- Headphone untuk vokal: preset Gler Rafa Audio, Virtualizer sekitar 180, 8D dicoba pada kecepatan NORM."),
    ("bullet", "- Mendengarkan lama tanpa lelah: kurva mendekati FLAT dengan bass +2 s.d. +4 dB dan presence +1 s.d. +2 dB saja."),
    ("bullet", "- A/B-kan dua resep di atas pada lagu favorit, simpan yang menang sebagai preset sendiri, lalu EXPORT .rafadsp sebagai cadangan."),
    ("note", "Selamat mendengarkan. Dengarkan pada volume wajar - kuping yang sehat lebih lama menikmati musik. - Rafa Audio"),
]

PAGE_W, PAGE_H = 595, 842
MARGIN = 52
TOP = PAGE_H - 56
BOTTOM = 56


def esc(s: str) -> str:
    return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")


def wrap(text: str, max_chars: int) -> list[str]:
    words = text.split()
    lines, cur = [], ""
    for word in words:
        if not cur:
            cur = word
        elif len(cur) + 1 + len(word) <= max_chars:
            cur += " " + word
        else:
            lines.append(cur)
            cur = word
    if cur:
        lines.append(cur)
    return lines


def layout() -> list[list[tuple[str, float, float, str]]]:
    """Hasilkan halaman: daftar (font, ukuran, y, teks)."""
    pages: list[list[tuple[str, float, float, str]]] = []
    page: list[tuple[str, float, float, str]] = []
    y = TOP

    def new_page_if_needed(need: float) -> None:
        nonlocal y, page
        if y - need < BOTTOM:
            pages.append(page)
            page = []
            y = TOP

    def emit(style: str, text: str) -> None:
        nonlocal y
        if style == "title":
            new_page_if_needed(40)
            page.append(("F2", 26, y, text))
            y -= 34
        elif style == "title2":
            new_page_if_needed(30)
            page.append(("F2", 17, y, text))
            y -= 30
        elif style == "h1":
            y -= 8
            new_page_if_needed(26)
            page.append(("F2", 15, y, text))
            y -= 22
        elif style == "h2":
            y -= 4
            new_page_if_needed(20)
            page.append(("F2", 12, y, text))
            y -= 18
        elif style == "bullet":
            for line in wrap(text, 88):
                new_page_if_needed(15)
                page.append(("F1", 10.5, y, line))
                y -= 15
            y -= 3
        elif style == "note":
            for line in wrap(text, 92):
                new_page_if_needed(15)
                page.append(("F1", 10.5, y, line))
                y -= 15
            y -= 6
        else:  # body
            for line in wrap(text, 92):
                new_page_if_needed(15)
                page.append(("F1", 10.5, y, line))
                y -= 15
            y -= 5

    for style, text in CONTENT:
        emit(style, text)
    if page:
        pages.append(page)
    return pages


def build_pdf(pages: list[list[tuple[str, float, float, str]]]) -> bytes:
    objects: list[str] = []

    def add(body: str) -> int:
        objects.append(body)
        return len(objects)  # 1-based

    font_regular = add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>")
    font_bold = add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>")

    page_obj_ids: list[int] = []
    content_ids: list[int] = []
    for lines in pages:
        stream_lines = []
        for font, size, y, text in lines:
            stream_lines.append(f"BT /{font} {size} Tf 1 0 0 1 {MARGIN} {y:.0f} Tm ({esc(text)}) Tj ET")
        stream = "\n".join(stream_lines)
        cid = add(f"<< /Length {len(stream.encode('latin-1'))} >>\nstream\n{stream}\nendstream")
        content_ids.append(cid)
        pid = add(
            "<< /Type /Page /Parent 0 0 R /MediaBox "
            f"[0 0 {PAGE_W} {PAGE_H}] /Contents {cid} 0 R "
            f"/Resources << /Font << /F1 {font_regular} 0 R /F2 {font_bold} 0 R >> >> >>"
        )
        page_obj_ids.append(pid)

    kids = " ".join(f"{pid} 0 R" for pid in page_obj_ids)
    pages_id = add(f"<< /Type /Pages /Kids [{kids}] /Count {len(page_obj_ids)} >>")
    catalog_id = add(f"<< /Type /Catalog /Pages {pages_id} 0 R >>")

    # Perbaiki /Parent yang placeholder (nomor halaman = pages_id).
    objects[page_obj_ids[0] - 1] = objects[page_obj_ids[0] - 1].replace("/Parent 0 0 R", f"/Parent {pages_id} 0 R")
    for pid in page_obj_ids[1:]:
        objects[pid - 1] = objects[pid - 1].replace("/Parent 0 0 R", f"/Parent {pages_id} 0 R")

    out = bytearray(b"%PDF-1.4\n")
    offsets = [0]
    for i, body in enumerate(objects, start=1):
        offsets.append(len(out))
        out += f"{i} 0 obj\n{body}\nendobj\n".encode("latin-1")
    xref_pos = len(out)
    n = len(objects) + 1
    out += f"xref\n0 {n}\n".encode()
    out += b"0000000000 65535 f \n"
    for off in offsets[1:]:
        out += f"{off:010d} 00000 n \n".encode()
    out += (
        f"trailer\n<< /Size {n} /Root {catalog_id} 0 R >>\nstartxref\n{xref_pos}\n%%EOF\n"
    ).encode()
    return bytes(out)


def main() -> None:
    pages = layout()
    pdf = build_pdf(pages)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_bytes(pdf)
    print(f"OK: {OUT} ({len(pdf)} bytes, {len(pages)} halaman)")


if __name__ == "__main__":
    main()
