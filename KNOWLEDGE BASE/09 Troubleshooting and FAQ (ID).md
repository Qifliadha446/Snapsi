# Pemecahan Masalah dan FAQ

Setiap masalah ditulis sebagai **gejala → penyebab → solusi**. Pesan layar dikutip persis seperti di aplikasi. Untuk membuka layar staf selama acara: ketuk pojok kanan atas 3 kali dengan cepat → PIN → menu cepat.

> English version: [09 Troubleshooting and FAQ](09%20Troubleshooting%20and%20FAQ.md)

**Pertolongan pertama untuk semua masalah:** jalankan cek kesiapan (dasbor → **Cek**), perbaiki baris yang merah, dan jika masalah tetap ada, ekspor diagnostik (Tentang → **Ekspor diagnostik**) lalu kirim zip-nya ke tim dukungan.

## Printer

### Printer tidak tersambung

| Gejala | Penyebab | Solusi |
|---|---|---|
| "Printer tidak terhubung — apakah sudah menyala dan dalam jangkauan?" | Printer mati, baterai habis, terlalu jauh, atau tersambung ke HP lain | Nyalakan printer, isi daya, dekatkan (1–2 m), matikan Bluetooth di HP lain yang pernah dipasangkan. Lalu **Coba lagi** (menu cepat → Masalah printer). |
| "Bluetooth mati" | Bluetooth tablet mati | Layar Printer → **Nyalakan Bluetooth**. |
| "Printer belum diatur (atau tidak lagi dipasangkan)" | Printer belum dipilih, atau pemasangan dihapus | Setelan Android → Bluetooth → pasangkan lagi (PIN 0000 atau 1234) → Snapsi Printer → pilih printernya. |
| "Izinkan akses Bluetooth" / "Perangkat di sekitar" | Izin belum diberikan | Ketuk **Izinkan akses Bluetooth**, atau Setelan Android → Aplikasi → Snapsi → Izin → Perangkat di sekitar. |
| Printer tidak ada di daftar | Belum dipasangkan di Android | **Buka pengaturan Bluetooth** dan pasangkan dulu. |
| Baris kesiapan "Printer terhubung" tetap merah | Printer tidak menjawab dalam 10 detik | Matikan lalu nyalakan printer; cek lagi. |

### Cetakan rusak atau terpotong di tengah

| Gejala | Penyebab | Solusi |
|---|---|---|
| Cetakan berhenti di tengah, atau muncul garis/karakter acak | Data dikirim lebih cepat dari kemampuan printer | Printer → **Pengaturan pengiriman lanjutan**: **Ukuran potongan** 512 (atau 256), **Jeda antar potongan** 50 ms, **Jeda antar pita** 100–200 ms. Uji cetak lagi. |
| Gambar bergeser atau terpotong di kanan | Lebar kertas salah | Pilih **80 mm (576 titik)** atau **58 mm (384 titik)** sesuai printer. |
| Cetakan sangat sempit | 58 mm dipilih untuk printer 80 mm | Pilih 80 mm. |
| Terlalu gelap, wajah hitam | Pengaturan kualitas | Naikkan **Kecerahan** (mis. 20) atau **Gamma** (1,8); coba **Atkinson**. |
| Terlalu pucat | Pengaturan, kertas lama, baterai lemah | Turunkan kecerahan, naikkan kontras; kertas baru; isi daya printer. |
| Kertas tidak terpotong | Tidak ada pemotong, atau pemotong dimatikan | Nyalakan **Potong setiap selesai cetak**; printer tanpa pemotong: sobek manual. |
| "Printer tidak merespons — periksa hasil cetaknya" | Data terkirim tapi tidak ada jawaban (status "Tidak pasti") | Lihat apakah sudah tercetak sebelum mencoba lagi, agar tidak tercetak dua kali. |

### Kertas habis

| Gejala | Penyebab | Solusi |
|---|---|---|
| "Kertas printer habis" | Printer melaporkan kertas habis | Pasang gulungan baru. Cetakan lanjut sendiri dalam ±5 detik. Lalu menu cepat → **Ganti rol kertas** agar penghitung mulai dari nol. |
| Layar cetak menanyakan staf "Ganti rol kertas?" | Penghitung aplikasi mencapai 0 strip | Sudah pasang rol baru → **Rol baru dipasang**. Kertas masih ada → **Cetak saja** (penghitung hanya perkiraan). |
| Penghitung habis terlalu cepat/lambat | Panjang gulungan atau kertas lebih salah | Printer → Gulungan kertas: atur **Panjang gulungan** (mis. 30 m) dan **Kertas lebih per strip**. |
| Baris kesiapan "Sisa kertas" merah | Penghitung di 0 | **perbaiki** → Rol baru dipasang, atau atur panjang gulungan. |

## Unduhan dan Wi-Fi

### Halaman unduhan QR tidak terbuka

| Gejala | Penyebab | Solusi |
|---|---|---|
| HP menampilkan "situs tidak dapat dijangkau" / waktu habis | HP tidak di Wi-Fi booth (memakai data seluler atau Wi-Fi lain) | Tamu memindai **QR Wi-Fi** dulu, tunggu tersambung, lalu pindai QR foto. Matikan data seluler jika HP terus memakainya. |
| Bisa di sebagian HP saja | HP keluar dari Wi-Fi karena "tidak ada internet" | Di HP, pilih "Tetap tersambung" / "Pertahankan Wi-Fi". |
| Tidak pernah bisa, termasuk **QR uji** | Router memblokir perangkat saling terhubung ("AP/client isolation", "jaringan tamu") | Matikan isolasi, atau pakai jaringan biasa (bukan jaringan tamu) atau hotspot HP. |
| Layar QR menampilkan "Booth tidak terhubung ke Wi-Fi…" | Tablet tidak tersambung Wi-Fi | Sambungkan tablet ke Wi-Fi booth. |
| "Server unduhan tidak dapat dijalankan" | Server gagal mulai | Mulai ulang aplikasi. Periksa Wi-Fi & Download → status "Berjalan di http://…". |
| Halaman menyebut tautan kedaluwarsa | Tautan lebih lama dari masa berlaku | Naikkan **Tautan unduhan berlaku selama**; tautan lama tidak bisa diperbarui. |
| Tautan tidak berfungsi setelah acara | Server berhenti saat acara ditutup atau aplikasi di latar belakang 10 menit | Wajar. Serahkan foto dari backup. |

### HP tamu tidak bisa tersambung ke Wi-Fi

| Gejala | Penyebab | Solusi |
|---|---|---|
| Tidak ada QR Wi-Fi di layar | Nama Wi-Fi belum disimpan | Wi-Fi & Download → isi nama (dan kata sandi) → **Simpan**. |
| HP menyebut kata sandi salah | Kata sandi atau jenis keamanan salah | Periksa kata sandi dan **Keamanan** (WPA/WEP/Terbuka). Lihat **Pratinjau QR Wi-Fi**. |
| Kamera HP tidak menawarkan tersambung | HP lama tanpa dukungan QR Wi-Fi | Tamu mengetik nama jaringan dan kata sandi yang tertulis di bawah QR. |
| Jaringan tersembunyi tidak ditemukan | SSID tersembunyi | Nyalakan **Jaringan tersembunyi**. |
| "Nama Wi-Fi tidak dapat dibaca" | Izin lokasi atau lokasi mati | Ketik namanya, atau izinkan lokasi. |

## Kamera

| Gejala | Penyebab | Solusi |
|---|---|---|
| "Perlu akses kamera" | Izin belum diberikan | **Izinkan kamera**. Jika "Akses kamera dimatikan" → **Buka pengaturan aplikasi** → Izin → Kamera → Izinkan. |
| "Masalah kamera" | Kamera dipakai aplikasi lain atau gagal | **Coba lagi**. Tutup aplikasi kamera lain. Mulai ulang tablet. |
| "Foto tidak dapat diambil" | Gagal memotret dua kali | **Coba lagi**; mulai ulang jika terus terjadi. |
| Kamera salah (belakang, bukan depan) | Pengaturan lensa | Ubin **Kamera** → pilih lensa. |
| "Sesi dijeda" | Aplikasi terganggu | **Lanjutkan**, **Mulai lagi** atau **Batal**. |
| "Sesi terputus" saat aplikasi dibuka | Aplikasi berhenti saat sesi berjalan | Staf: **Lanjutkan** atau **Buang**. |
| Foto gelap | Cahaya kurang | Tambah lampu di depan tamu; biarkan **Kilatan layar** aktif. |
| Wajah terpotong di strip | Bentuk slot beda dengan kamera 4:3 | Pakai slot mendekati 4:3 (lihat 06). |

## Kios dan PIN

### Terjebak di mode kios

| Gejala | Penyebab | Solusi |
|---|---|---|
| Tidak bisa keluar dari layar tamu | Kios aktif (memang begitu) | Pojok kanan atas 3× cepat → PIN → **Keluar kiosk**. |
| Pojok tidak bereaksi | Ketukan terlalu lambat atau tidak tepat di pojok | 3 ketukan dalam 1,5 detik di pojok kanan atas (di atas logo snapsi). |
| Layar masih tersemat setelah aplikasi tertutup | Sematan Android | Tahan **Kembali + Ringkasan** (atau ikuti petunjuk Android) dan masukkan PIN tablet. |
| Tidak bisa keluar dari slideshow | — | Tekan lama pojok kanan atas → PIN. |
| Layar istirahat | — | Ketuk → PIN. |

### Tamu bisa keluar dari aplikasi

| Penyebab | Solusi |
|---|---|
| **Mode uji** aktif — bawaan di versi debug ini | Kiosk & PIN → matikan Mode uji; mulai booth lagi. |
| Sematan ditolak | Mulai booth lagi dan setujui sematan. |
| Gerakan lepas sematan Android tanpa PIN | Setelan Android → Keamanan → Sematkan aplikasi → nyalakan permintaan PIN sebelum melepas sematan. |

### Lupa PIN

1. Di papan PIN ketuk **Lupa PIN?**.
2. Masukkan **kode pemulihan** (8 karakter, tampil satu kali saat PIN dibuat).
3. Buat PIN baru; Anda mendapat kode pemulihan baru.

Keduanya hilang: satu-satunya cara adalah Setelan Android → Aplikasi → Snapsi → Penyimpanan → **Hapus penyimpanan**. Ini menghapus **semua** acara, foto dan catatan (salinan di galeri tetap ada). Buat backup dulu jika masih bisa membuka layar staf.

Terlalu banyak PIN salah: setelah 5 kali salah papan PIN terkunci 30 detik, lalu makin lama setiap kali (maksimal 5 menit). Tunggu.

## Suara

### Suara Bahasa Indonesia tidak ada

| Gejala | Penyebab | Solusi |
|---|---|---|
| Hitung mundur diucapkan dalam bahasa Inggris; layar Suara menyebut "Tablet ini tidak punya suara text-to-speech Bahasa Indonesia" | Suara TTS Indonesia belum terpasang | Setelan Android → Sistem → Bahasa → Text-to-speech → Google Speech Services → pasang **Bahasa Indonesia**. Atau Suara → **Pakai file rekaman** berisi "Siap? Tiga, dua, satu!" (±4 detik). |
| Tidak ada suara sama sekali | Suara mati, tablet dibisukan | Suara → nyalakan **Suara aktif** dan **Ucapkan hitung mundur**; naikkan volume tablet. **Uji hitung mundur**. |
| "Siap?" tidak diucapkan | Hitung mundur kurang dari 4 detik | Wajar; atur 4 detik atau lebih. |
| Musik idle tidak berbunyi | MP3 belum dipilih atau musik mati | Suara → **Pilih MP3** dan nyalakan musik. |

## Penyimpanan penuh

| Gejala | Penyebab | Solusi |
|---|---|---|
| Saat mulai: "Penyimpanan hampir penuh (kurang dari 200 MB tersisa)" | Ruang tinggal sedikit | Backup acara yang sudah selesai, lalu hapus fotonya. |
| Tamu melihat "Penyimpanan tidak cukup" | Kurang dari 50 MB kosong | Staf: Tentang → Penyimpanan → **Hapus foto** acara lama (setelah backup). |
| Baris kesiapan "Penyimpanan kosong" merah | Kurang dari 1 GB kosong | **perbaiki** membuka daftar media; hapus sesi atau acara lama. |
| Ruang tidak bertambah setelah menghapus | Salinan galeri di `Pictures/Snapsi` dan video idle tetap ada | Hapus folder `Pictures/Snapsi/<acara>` di aplikasi Galeri; hapus video idle yang tidak dipakai. |
| "Masalah penyimpanan — Snapsi tidak dapat membuka datanya" | Database tidak bisa dibuka | **Ekspor diagnostik** untuk dukungan, **Coba lagi**, atau **Reset data aplikasi** (PIN; menghapus semuanya). |

## Pembayaran

| Gejala | Penyebab | Solusi |
|---|---|---|
| Tamu sudah bayar tapi booth masih menunggu | QRIS statis tidak bisa diperiksa otomatis | Periksa layar sukses tamu/aplikasi merchant → **Sudah bayar (staf)** atau menu cepat → **Konfirmasi pembayaran**. |
| "QR pembayaran belum diatur" | QRIS merchant belum ada | Pembayaran → **Impor dari gambar**. |
| Aplikasi dompet menolak QR | Nominal di QR tidak diterima | Matikan **Masukkan nominal ke dalam QR**. |
| Layar bayar kembali ke layar idle | Batas waktu habis (bawaan 5 menit) | Naikkan **Batas waktu pembayaran**. |
| Konfirmasi tiap pembayaran dengan PIN terlalu lambat | — | Atur **Jendela konfirmasi cepat** ke 60 detik. |

## Lainnya

| Gejala | Penyebab | Solusi |
|---|---|---|
| "Jam perangkat tampaknya salah" | Tanggal/jam tablet salah | Setelan Android → Tanggal & waktu → otomatis. |
| "Acara belum lengkap: ada gambar yang hilang" | File gambar hilang | Editor acara → **Periksa acara**; impor ulang gambarnya. |
| "layout tidak dapat dimuat" | Layout rusak | Impor ulang layoutnya. |
| "Diperbarui ke …" setelah pembaruan | Versi baru terpasang | Lakukan uji cetak. |
| Pengaturan menyebut "Tidak ada acara yang berjalan" | Tidak ada acara aktif | Pilih atau buat acara. |
| Aplikasi tidak terbuka setelah tablet menyala ulang | Mulai otomatis mati atau diblokir | Tentang → **Mulai setelah perangkat menyala ulang**; Android versi baru mungkin mengharuskan Snapsi menjadi aplikasi layar utama. |

## FAQ

**Apakah booth perlu internet?** Tidak. Semuanya berjalan offline. Tamu cukup tersambung ke Wi-Fi booth untuk mengunduh; Wi-Fi itu tidak perlu internet.

**Bisakah tablet memeriksa pembayaran QRIS sendiri?** Belum di V1. QRIS statis tidak bisa melaporkan pembayaran; staf yang mengonfirmasi. Pemeriksaan otomatis (QRIS dinamis lewat gateway seperti Midtrans) direncanakan di Tahap 3.

**Apakah cetak ulang dihitung sebagai penjualan?** Tidak. Cetak ulang staf gratis dan tercatat; dihitung di "strip dicetak" dan kertas terpakai, bukan di pendapatan.

**Berapa lama tautan unduhan berlaku?** Bawaan 24 jam (1–336 jam), dan hanya selama aplikasi booth berjalan di jaringan yang sama.

**Bisakah memakai dua printer atau printer foto?** Belum di V1. Hanya satu printer thermal Bluetooth. Printer foto Wi-Fi direncanakan di Tahap 2.

**Di mana foto setelah acara?** Di tablet (di aplikasi dan, secara bawaan, di Galeri pada `Pictures/Snapsi/<acara>`) dan di zip backup yang Anda simpan.

**Apakah menghapus foto di Snapsi juga menghapusnya dari Galeri?** Tidak. Hapus folder `Pictures/Snapsi/<acara>` sendiri di aplikasi Galeri.

**Bisakah tamu memilih bahasa Inggris?** Tidak; staf memilih bahasa aplikasi untuk seluruh booth.

**Bisakah sesi dimulai tanpa bayar dengan menekan tombol volume?** Tidak. Tombol volume hanya memulai alur; pembayaran tidak pernah dilewati.

**Bagaimana jika tablet menyala ulang saat acara?** Jika booth sedang terkunci, aplikasi kembali ke layar idle; sesi yang terputus bisa dilanjutkan atau dibuang oleh staf.
