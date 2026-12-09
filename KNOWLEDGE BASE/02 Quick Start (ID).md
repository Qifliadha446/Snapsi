# Panduan Cepat

Panduan ini membawa Anda dari tablet baru sampai booth berjalan, lalu sampai acara selesai. Tidak perlu pengetahuan teknis. Ikuti langkah-langkahnya berurutan untuk pertama kali.

Aplikasi memakai **Bahasa Indonesia** secara bawaan. Nama tombol di bawah ditulis persis seperti di layar.

> English version: [02 Quick Start](02%20Quick%20Start.md)

## Yang dibutuhkan

- Tablet Android (Android 8.0 atau lebih baru) di atas stand, posisi **tegak** (portrait).
- **Printer thermal Bluetooth 80 mm** berisi kertas, menyala dan baterainya terisi.
- **Jaringan Wi-Fi** (router atau hotspot HP) yang bisa dipakai tablet dan HP tamu. Tidak perlu internet.
- Jika tamu membayar: foto atau tangkapan layar **stiker QRIS merchant** Anda (misalnya GoPay Merchant).
- File APK Snapsi (`app-debug.apk`).

## 1. Pasang aplikasi

1. Salin `app-debug.apk` ke tablet (kabel USB, Google Drive atau flashdisk).
2. Buka file tersebut di tablet. Jika Android meminta, izinkan "Instal aplikasi tidak dikenal" untuk aplikasi yang dipakai membuka file.
3. Ketuk **Instal**, lalu **Buka**.

Jika memasang versi baru di atas versi lama, acara, foto dan pengaturan tetap ada.

## 2. Pasangkan printer (di Android, sebelum wizard)

1. Nyalakan printer.
2. Di tablet buka **Setelan Android → Bluetooth** dan pasangkan printer. Jika diminta PIN, coba **0000** atau **1234**.

## 3. Wizard pertama kali

Saat Snapsi pertama kali dibuka, muncul layar merah dengan logo snapsi, lalu wizard persiapan. Di atas tertulis "persiapan • langkah n dari 6". Setiap langkah punya tombol **Kembali**, **Lewati** dan **Lanjut**. Langkah yang dilewati bisa diselesaikan nanti dari dasbor.

| Langkah | Yang dilakukan |
|---|---|
| 1. Bahasa | Pilih **Bahasa Indonesia** atau English. |
| 2. Izin | Ketuk **Izinkan semua**. Kamera untuk memotret; "Perangkat di sekitar" untuk printer; Lokasi hanya untuk membaca nama Wi-Fi; Notifikasi untuk menunjukkan proses cetak. |
| 3. PIN staf | Ketuk **Buat PIN**. Pilih 4 sampai 8 angka dan masukkan dua kali. **Kode pemulihan** (8 karakter) tampil satu kali saja: **catat** dan simpan baik-baik, lalu ketuk **Sudah saya catat**. |
| 4. Printer | Pilih printer dari daftar perangkat yang dipasangkan, lalu ketuk **Uji cetak**. Halaman uji tercetak: penggaris harus mencapai kedua tepi dan tingkat abu-abu harus terlihat berbeda. |
| 5. Wi-Fi untuk unduhan | Ketuk **Pakai nama Wi-Fi saat ini** atau ketik namanya, pilih keamanan, ketik kata sandi, ketuk **Simpan**. Tamu akan memindai QR untuk tersambung ke jaringan ini. |
| 6. Pembayaran QRIS | Ketuk **Impor dari gambar** dan pilih foto stiker QRIS. Periksa nama merchant lalu ketuk **Simpan**. Lewati langkah ini jika acara gratis. |

Ketuk **Buka dasbor**. Jika belum ada acara, wizard membuat acara bernama **"Acara pertama"**.

## 4. Dasbor staf

![Dasbor staf di HP](images/phone-s01-dashboard.png)

*Tangkapan layar dengan data contoh.*

Ini layar utama Anda. Dari atas ke bawah:

- **Acara aktif**: nama dan tanggal acara. **Ganti** membuka menu berisi acara lain dan **Acara baru**.
- **Angka hari ini**: Sesi hari ini, Pendapatan hari ini, Strip dicetak hari ini, Sisa kertas.
- **mulai booth**: tombol merah besar.
- **Kartu kesiapan**: "Booth siap" atau jumlah cek yang perlu diperbaiki, dengan tombol **Cek**.
- **Ubin** untuk semua pengaturan: Acara, Layout & Frame, Paket & Harga, Pembayaran, Printer, Wi-Fi & Download, Kamera, Alur Tamu, Layar Idle & Suara, Survei & Persetujuan, Galeri & Tampilan, Laporan, Backup, Kiosk & PIN, Tentang.
- **Selesai acara** di bagian bawah.

Di tablet ada juga menu di kiri: Beranda, Acara, Kesiapan, Pengaturan, Laporan.

## 5. Siapkan acara

1. Ketuk ubin **Acara** lalu **ikon pensil** (Ubah) pada acara Anda. (Mengetuk kartu acara menjadikannya acara aktif dan kembali ke dasbor.) Isi **Nama acara**, **Tanggal acara** dan, jika mau, **Teks khusus di strip**.
2. **Paket & Harga**: periksa paket. Bawaan: "1 strip" Rp 15.000, "2 strips" Rp 25.000, "3 strips" Rp 35.000. Harga 0 berarti gratis.
3. **Pembayaran**: pilih **QRIS (dikonfirmasi staf)** jika tamu membayar, atau **Gratis**. Bawaannya **gratis**.
4. **Layout & Frame**: centang layout yang boleh dipilih tamu. Jika tidak ada yang dicentang, strip thermal 3 foto bawaan dipakai. Di **Teks di strip** Anda bisa menambahkan nama pasangan, hashtag dan lainnya.
5. **Layar Idle & Suara**: pilih tampilan saat menunggu (video, kamera langsung atau slideshow) dan pilih video jika ada.
6. **Alur Tamu**: nyalakan layar tinjau/ulang foto jika mau (bawaan mati), atur hitung mundur dan apakah tamu mengetuk untuk tiap foto (bawaan) atau otomatis.

Pengaturan lain boleh dibiarkan bawaan untuk acara pertama. Semua opsi dijelaskan di [Panduan Staf](04%20Staff%20Guide%20%28ID%29.md).

## 6. Matikan Mode uji (penting)

Versi aplikasi ini adalah versi uji (debug). Pada versi ini **Mode uji** aktif secara bawaan, artinya layar **tidak** disematkan dan tamu bisa keluar dari aplikasi.

Buka ubin **Kiosk & PIN** dan **matikan** **Mode uji** sebelum acara sungguhan.

Sekalian, ketuk **Buka pengaturan sematkan layar** dan di Android nyalakan sematkan layar (pin aplikasi) serta permintaan PIN sebelum melepas sematan (di Android berbahasa Inggris: "Ask for PIN before unpinning"; nama menu berbeda per merek tablet).

## 7. Cek kesiapan

![Cek kesiapan di HP](images/phone-s02-readiness.png)

*Tangkapan layar dengan data contoh.*

Ketuk **Cek** di kartu kesiapan. Aplikasi memeriksa tujuh hal. Setiap baris hijau (OK) atau merah dengan tombol **perbaiki**:

| Baris | Hijau jika | "perbaiki" melakukan |
|---|---|---|
| Printer terhubung | Printer sudah diatur dan menjawab dalam 10 detik | Membuka pengaturan Printer |
| Tes cetak hari ini | Uji cetak berhasil hari ini | Langsung mencetak halaman uji |
| Sisa kertas | Penghitung menunjukkan minimal 1 strip | Menanyakan "Ganti rol kertas?" |
| Wi-Fi dan tes unduh | Tablet tersambung Wi-Fi dan halaman unduhannya sendiri terbuka | Membuka Wi-Fi & Download |
| Kamera | Izin kamera diberikan dan kamera ada | Meminta izin atau membuka setelan aplikasi di Android |
| Penyimpanan kosong (minimal 1 GB) | Minimal 1 GB kosong | Membuka daftar media acara untuk menghapus foto |
| Baterai 30 % atau sedang mengisi | 30 % ke atas, atau sedang diisi | "cek lagi" |

Ketuk panah bulat di atas untuk memeriksa ulang semuanya.

## 8. Mulai booth

Ketuk **mulai booth**.

- Jika masih ada yang merah, muncul kotak "Belum semuanya siap". **Tetap mulai** menjalankan booth; **Cek dulu** membuka layar kesiapan. Aplikasi tidak pernah memblokir Anda.
- Pertama kali, muncul catatan tentang mode kios; ketuk **Aktifkan kios**.
- Android meminta izin menyematkan layar: setujui (hanya jika Mode uji mati).
- Layar idle tamu tampil. Booth berjalan.

## 9. Selama acara

- **Pembayaran**: setelah tamu membayar, periksa layar sukses di HP tamu (atau aplikasi merchant Anda), ketuk **Sudah bayar (staf)** di tablet dan masukkan PIN.
- **Menu staf**: di layar tamu mana pun, ketuk **pojok kanan atas** (di atas logo snapsi) **3 kali dengan cepat**, lalu masukkan PIN. Menu cepat berisi: konfirmasi pembayaran, masalah printer, ganti rol kertas, cetak ulang strip terakhir, istirahat sebentar, buka dasbor, keluar kiosk.
- **Kertas**: saat penghitung mencapai 0 strip, cetakan berikutnya menunggu dan staf ditanya "Ganti rol kertas?". Ketuk **Rol baru dipasang** setelah mengganti rol, atau **Cetak saja** jika kertas masih ada.
- **Istirahat**: menu cepat → **Istirahat sebentar**. Tamu melihat "istirahat sebentar ya!". Ketuk layar dan masukkan PIN untuk melanjutkan.

Lebih lanjut: [04 Panduan Staf](04%20Staff%20Guide%20%28ID%29.md), [09 Pemecahan Masalah](09%20Troubleshooting%20and%20FAQ%20%28ID%29.md).

## 10. Mengakhiri acara

![Selesai acara di HP](images/phone-s03-end-event.png)

*Tangkapan layar dengan data contoh.*

1. Buka dasbor (menu cepat → **Buka dasbor**).
2. Ketuk **Selesai acara**. Kerjakan langkah-langkahnya; setiap langkah diberi centang setelah selesai:
    1. **Laporan acara**: periksa angkanya; ekspor PDF atau CSV.
    2. **Backup**: ketuk **Simpan ke…** dan pilih flashdisk USB, Google Drive atau folder. Tunggu sampai "Cadangan tersimpan".
    3. **Keluar kiosk**: menghentikan sematan layar.
    4. **Hapus foto acara** (opsional): hanya setelah backup tersimpan. Perlu PIN.
3. Ketuk **Tutup acara**. Anda kembali ke dasbor tanpa acara aktif.

Catatan: foto juga tersimpan di **Galeri** tablet (folder `Pictures/Snapsi/<nama acara>`) kecuali fitur itu dimatikan. "Hapus foto acara" **tidak** menghapus salinan di galeri. Hapus sendiri lewat aplikasi Galeri bila perlu.
