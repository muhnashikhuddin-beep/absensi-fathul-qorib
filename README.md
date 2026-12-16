# Absensi Fathul Qorib 1.1

Aplikasi Android 6+ untuk membuka laporan Apps Script. Sambungan /exec menyimpan URL di HP. Pilih Bawaan lalu Simpan untuk memulihkan alamat awal. Menu Ikon mengganti ikon layar utama antara Hadir, Kitab, dan Kalender.

## GitHub Actions

Dorong proyek ke main atau pilih Actions → Build Absensi FQ → Run workflow. Unduh artefak dari run yang berhasil lalu ekstrak APK. Simpan repositori privat karena kode memuat alamat laporan. Hak akses laporan mengikuti pengaturan Apps Script.

Tanpa secrets, APK uji menggunakan kunci sementara baru setiap kali build. Android memerlukan tanda tangan yang sama untuk memasang pembaruan. Jika tanda tangan berubah, pemasangan ulang menghapus preferensi lokal.

Untuk pembaruan berkelanjutan, atur Actions secrets FQ_KEYSTORE (PKCS12 dalam base64), FQ_PASSWORD (kata sandi yang sama untuk berkas dan kunci), dan FQ_ALIAS. Jangan commit kunci atau data santri. Naikkan versionCode di AndroidManifest.xml untuk rilis selanjutnya.
