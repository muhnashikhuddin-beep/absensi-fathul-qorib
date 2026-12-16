# Mengaktifkan Admin Fathul Qorib 2.0

Simpan dulu backup dari HTML Admin lama dan salinan proyek Apps Script. Uji dengan data contoh. Jangan membagikan HTML admin lama atau JSON backup kepada pengurus. APK uji tidak berisi database awal.

## Sekali oleh pemilik

1. Di spreadsheet publikasi yang sudah dipakai, buka Ekstensi → Apps Script. Salin isi **server/Code.gs** untuk mengganti Code.gs 3.2 standar. Pertahankan Index.html. Kode baru sudah termasuk API v1.2, jangan menambahkan ApiPengurus.gs lagi. Bila versi server Anda dimodifikasi sendiri, bandingkan dulu. Jangan menghapus properti yang ada.
2. Pastikan properti ADMIN_EMAIL dan SHEET_ID sudah benar. Hanya jika belum pernah setup, jalankan setup dari editor. Lalu jalankan **siapkanAdminHP**, setujui izin di akun pemilik. Fungsi ini membuat tab Admin dan spreadsheet terpisah untuk menyimpan database kerja. Jangan membagikan spreadsheet kerja, memberikan akses editor pada spreadsheet publikasi kepada pihak tak tepercaya, atau mengubah tab FQ_A dan FQ_B secara manual.
3. Di Google Cloud Console, buka Google Auth Platform. Siapkan Branding dan Audience. Jika berstatus Testing, tambahkan akun admin sebagai test users. Gunakan cakupan openid dan email. Di Clients buat OAuth client jenis **Web application**. Isikan Authorized redirect URI dengan URL deployment /exec yang sama persis dengan alamat HOME di MainActivity.java, tanpa parameter. Simpan client ID dan client secret hanya di Setelan proyek Apps Script → Properti skrip, bernama FQ_CLIENT_ID dan FQ_CLIENT_SECRET. Jangan masukkan rahasia ke GitHub, APK, atau chat.
4. Pilih Deploy → Manage deployments → pensil pada deployment lama → New version → Deploy. Pertahankan URL dan aturan akses baca. Aplikasi ini memakai endpoint yang berjalan sebagai pemilik dan dapat diminta tanpa cookie. Jika akses anonim tidak sesuai kebijakan pesantren, jangan mengaktifkannya. Akses anonim membuat laporan terbit dapat dibaca siapa saja yang memperoleh URL, meskipun database kerja tetap terpisah.
5. Pemilik pada ADMIN_EMAIL langsung menjadi Super Admin. Tambahkan pengurus yang boleh mengedit mulai baris kedua tab Admin, misalnya kolom A alamat Gmail, B Admin atau Operator, C Aktif. Ubah status menjadi Nonaktif untuk mencabut akses pusat. Operator bisa membaca dan menyimpan seluruh data kerja, namun tidak bisa menerbitkan. Admin juga bisa menerbitkan. Kelola daftar akun hanya dari spreadsheet pemilik.
6. Admin HTML lama masih bisa menerbitkan dengan PUBLISHER_KEY yang ada. Hindari publikasi bersamaan dari aplikasi lama dan baru. Jangan membagikan kunci tersebut.

## Masuk dan bekerja

Buka ⋮ → Masuk sebagai Admin → Masuk dengan Google → Pilih akun Google. Kembali ke APK dan tempel kode 16 karakter dari browser dalam dua menit. Kode hanya berlaku sekali. Login admin selalu menuju server bawaan agar kredensial tidak dikirim ke alamat khusus pengurus. Sesi server berlaku maksimal satu jam dan bisa berakhir lebih awal. Saat berganti HP, login kembali. Setelah keluar, segarkan laporan.

Pertama kali, buka Pengaturan → Pulihkan backup lalu pilih JSON database dari Admin 3.2. Gunakan backup terbaru, bukan berkas laporan pengurus. Periksa jumlah santri dan bulan, lalu ketuk **Simpan pusat**. Selanjutnya perangkat lain dapat membuka data tersebut saat masuk.

Simpan entri formulir dahulu, lalu **Simpan pusat** sebelum menutup aplikasi. Data kerja hanya ada di memori sampai disimpan atau diunduh. Jika muncul konflik, unduh backup, keluar dan masuk lagi, lalu gabungkan koreksi secara manual. Jika sesi terputus, unduh backup sebelum keluar. Gunakan Publikasi → Terbitkan bulan aktif atau Terbitkan semua hanya setelah memeriksa rekap. Penyimpanan database dan penerbitan merupakan dua operasi terpisah. Jika gagal, periksa hasil sebelum mengulangi.

## Pemeriksaan

Uji akun tidak terdaftar, akun operator, akun admin, pemulihan backup, impor Jam 1 dan Jam 2, penyimpanan dari dua HP, serta penerbitan dan penyegaran pengurus. Gunakan perangkat dengan Android System WebView mutakhir. APK uji bertanda tangan sementara memerlukan pemasangan ulang bila sertifikat berbeda.
