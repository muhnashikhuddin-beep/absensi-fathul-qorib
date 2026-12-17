# Versi uji 2.0

Ikuti [panduan aktivasi admin](PANDUAN.md). Gunakan server/Code.gs lengkap untuk 2.0. Bagian di bawah merupakan riwayat versi pengurus.

# Absensi Fathul Qorib 1.2

Aplikasi Android 6+ untuk membuka laporan Apps Script. Sambungan /exec menyimpan URL di HP. Pilih Bawaan lalu Simpan untuk memulihkan alamat awal. Menu Ikon mengganti ikon layar utama antara Hadir, Kitab, dan Kalender.

## GitHub Actions

Dorong proyek ke main atau pilih Actions → Build Absensi FQ → Run workflow. Unduh artefak dari run yang berhasil lalu ekstrak APK. Simpan repositori privat karena kode memuat alamat laporan. Hak akses laporan mengikuti pengaturan Apps Script.

Semua APK wajib memakai sertifikat rilis Kalender Falak. Atur Actions secrets KEYSTORE_B64 dan KEYSTORE_PASSWORD di repositori ini. Alias bawaan kalender-falak, format PKCS12. Jika diperlukan gunakan KEY_ALIAS dan KEY_PASSWORD. Build memeriksa SHA-256 sertifikat sebelum dan sesudah penandatanganan. Jangan commit kunci atau kata sandi.

## Menghubungkan versi 1.2

Antarmuka berada di assets/index.html dalam APK. Android hanya meminta data JSON. Tidak ada data santri dalam paket. Gunakan WebView Android yang mutakhir.

1. Buka proyek Apps Script yang menerbitkan laporan. Simpan salinan Code.gs lama.
2. Di Code.gs, ganti hanya fungsi doGet(e) lama dengan isi server/ApiPengurus.gs. Pertahankan doPost, getBootstrap, getReport, getProfile, session_ dan Index.
3. Simpan. Pilih Deploy → Manage deployments → Edit (pensil) pada deployment lama → New version → Deploy. Pertahankan URL dan batas akses yang ada. Tidak perlu menjalankan setup.
4. Buka APK dan ketuk segarkan. Jika halaman web lama masih muncul pada respons data, cek versi deployment. Menu ⋮ memuat sambungan, ikon dan salin ringkasan.

API memakai hak akses deployment yang sama. Jika anonim, siapa pun yang memiliki URL dapat membaca laporan yang diterbitkan. APK ini tidak mengirim sesi login browser. Jangan melonggarkan hak akses laporan untuk mengatasi kesalahan login.
