# Panduan Staf

Panduan ini menjelaskan dasbor staf dan **setiap layar pengaturan**: tiap opsi, fungsinya, nilai bawaan, nilai yang disarankan, dan kapan perlu diubah. Di bagian akhir ada pojok staf tersembunyi, menu cepat dan tugas staf selama acara.

> English version: [04 Staff Guide](04%20Staff%20Guide.md)

## Cara jalanin booth dari nol (1.1.0)

1. **Acara baru:** Dasbor atau Acara → **Acara baru**. Panduan **Siapkan acara** terbuka.
2. **Mulai:** pilih **Mulai baru** (pengaturan bawaan Snapsi) atau **Salin dari acara sebelumnya** (menyalin layout, frame, teks strip, paket, pembayaran, layar idle, suara, survei dan alur tamu; foto dan catatan tidak pernah ikut).
3. **Panduan:** satu langkah per layar, "langkah n dari 10". Tiap langkah menampilkan yang terpasang sekarang: **Pakai ini** untuk memakainya dan langsung ke langkah berikutnya, **Ubah** membuka editor biasa di tempat, **Lewati** hanya untuk langkah opsional. Langkah yang sudah dipakai menampilkan "Sudah dipakai" dan hanya tombol **Lanjut**. Wajib: **Nama**, **Template & frame** (minimal 1 layout), **Paket & harga** (pilih berbayar atau **Gratis**) dan **Pembayaran** bila tamu membayar (QRIS valid; coba **Tes tampilan QR**). Tiap langkah langsung tersimpan; keluar kapan saja, kartu dasbor **Setup acara n/10 → Lanjutkan setup** membawa kembali ke langkah pertama yang belum selesai.
4. **Ringkasan:** ✓ / "dilewati" / merah "belum"; ketuk baris untuk kembali ke langkah itu. **Simpan & cek kesiapan** membuka Cek kesiapan.
5. **Cek kesiapan:** dua grup, **Acara** (acara ini) dan **Perangkat** (tablet ini: printer, tes cetak, kertas, Wi-Fi, kamera, penyimpanan, baterai). Hanya hal wajib yang bisa merah: hal opsional yang dilewati berwarna hijau ("dilewati"), yang belum pernah dibuka abu-abu ("atur"). Kertas merah hanya bila sisa strip sama dengan atau di bawah batas peringatan (atau rol habis); tanpa rol cadangan hanya muncul catatan saat kertas hampir habis. Ketuk **perbaiki** di setiap baris merah.
6. **mulai booth.** Bila masih ada yang wajib berwarna merah, muncul dialog daftarnya: **Lengkapi** membawa ke sana; **Tetap mulai** bertanya sekali lagi. Layar idle dan survei (opsional) tidak pernah menghalangi.
7. **Setelah acara:** Dasbor → **Selesai acara** (ekspor, lalu tutup acara).

## Sebelum mulai: kapan PIN diminta?

- Saat booth **tidak terkunci** (Anda di layar staf, kios mati), sebagian besar tindakan staf berjalan **tanpa** PIN.
- Saat booth **terkunci** (kios aktif), setiap tindakan staf meminta PIN.
- Yang selalu meminta PIN, walaupun tidak terkunci: konfirmasi pembayaran ("Sudah bayar (staf)"), pojok staf tersembunyi, keluar dari layar istirahat, memperbaiki printer dari layar tamu, ganti PIN, ganti QRIS merchant, hapus foto, hapus catatan, reset aplikasi, keluar kios dari sisi tamu.
- Jika PIN belum dibuat, tidak ada yang terlindungi. Buat PIN di wizard atau di Kiosk & PIN.

Sebagian besar pengaturan berlaku **per acara** (ikut acara aktif dan berubah saat ganti acara). Printer, Wi-Fi, QRIS merchant, kamera, PIN, kios dan bahasa berlaku **per perangkat** (dipakai semua acara). Setiap tabel di bawah menyebutkan yang mana.

Perubahan langsung tersimpan; tidak ada tombol Simpan kecuali untuk form Wi-Fi dan beberapa dialog.

---

## Dasbor

![Dasbor (tablet)](images/tablet-s01-dashboard.png)

*Tangkapan layar dengan data contoh.*

| Bagian | Fungsi |
|---|---|
| **Acara aktif** | Nama dan tanggal acara aktif. **Ganti** membuka menu berisi semua acara dan **Acara baru**. |
| **Sesi hari ini** | Sesi selesai di acara aktif hari ini. |
| **Pendapatan hari ini** | Jumlah pembayaran berstatus lunas hari ini. Hanya QRIS yang menghasilkan uang: sesi voucher dan gratis tercatat Rp 0. |
| **Strip dicetak hari ini** | Semua strip yang dikirim ke printer hari ini, **termasuk cetak ulang staf**. |
| **Sisa kertas** | "≈ n strip" dari penghitung kertas dan stok rol cadangan. Merah kalau kertas hampir habis atau rol cadangan menipis. **Ketuk** untuk membuka **Atur kertas** (lihat Gulungan kertas di bawah). |
| Spanduk **Update x.y.z tersedia** | Hanya saat ada versi Snapsi baru (khusus layar staf, tidak pernah untuk tamu). **Update** membuka Pengaturan → Tentang → Update aplikasi. Setelah update, dasbor menampilkan "Snapsi sudah diperbarui ke x.y.z" beserta yang baru, sekali saja. |
| **mulai booth** | Menjalankan cek kesiapan, lalu menyalakan mode kios dan membuka layar idle tamu. |
| **Kartu kesiapan** | "Booth siap" atau jumlah cek yang perlu diperbaiki; **Cek** membuka layar kesiapan. |
| **Setup acara n/10** (1.1.0) | Kemajuan panduan **Siapkan acara** untuk acara aktif. Hijau bila semua langkah wajib selesai; bila belum, kartu menyebut yang masih wajib. **Lanjutkan setup** membuka langkah pertama yang belum selesai. |
| **Media acara** | Semua foto, strip dan GIF acara; bagikan, cetak atau hapus sesi. |
| **Mulai mode slideshow** | Slideshow layar penuh foto terbaru (keluar: tekan lama pojok kanan atas + PIN). |
| **Ubin** | Acara, Layout & Frame, Paket & Harga, Pembayaran, Printer, Wi-Fi & Download, Kamera, Alur Tamu, Layar Idle & Suara, Survei & Persetujuan, Galeri & Tampilan, Laporan, Backup, Kiosk & PIN, Tentang. |
| **Selesai acara** | Langkah-langkah akhir acara. |

Di tablet ada menu di kiri: **Beranda**, **Acara**, **Kesiapan**, **Pengaturan**, **Laporan**.

Ubin membuka layar pengaturan yang sesuai. Di dalam Pengaturan Anda bisa pindah ke layar lain lewat daftar tab (daftar samping di tablet, tab geser di HP). Ada 15 tab: Acara, Layar diam, Suara, Kamera, Layout, Paket & Harga, Alur Tamu, Printer, Berbagi & Wi-Fi, Pembayaran, Catatan, Survei & persetujuan, Tampilan, Kunci & kios, Tentang.

Catatan: ubin **Layar Idle & Suara** membuka pengaturan layar idle. Pengaturan suara ada di tab tersendiri, **Suara**, di sebelahnya dalam daftar tab.

---

## Acara (ubin "Acara")

Daftar acara. Ketuk kartu untuk menjadikannya acara aktif. Ikon di setiap kartu: **pensil** (Ubah), **salin** (Duplikat acara) dan **hapus**.

- **Duplikat** menyalin pengaturan, tautan ke layout dan gambar acara, serta file acara itu sendiri (video dan gambar idle, musik, suara), bukan foto atau catatan. Salinannya bernama "<nama> (salinan)" dan membuka panduan **Siapkan acara** supaya tiap langkah dicek sekali lagi (1.1.0).
- **Acara baru** membuat "Snapsi x" dan membuka panduan; nama acara adalah langkah 1 (1.1.0).
- **Hapus** bertanya "Hapus "<nama>"?". Centang **Hapus juga foto dan catatannya** untuk ikut menghapusnya. Catatan tidak dapat dihapus selama masih ada pembayaran yang terbuka.

### Editor acara (ikon pensil, atau tab "Acara" di Pengaturan) — per acara

| Opsi | Bawaan | Fungsi / kapan diubah |
|---|---|---|
| **Nama acara** | sesuai yang diketik | Tampil di dasbor, laporan, dan menjadi nama folder galeri. |
| **Tanggal acara** | belum diatur | Tampil di dasbor. Pilih lewat kalender; **Hapus** mengosongkan. |
| **Teks khusus di strip** | kosong | Dicetak di layout yang punya kolom `{custom}` (strip bawaan punya). |
| **Mulai acara** | — | Menjadikan acara ini aktif dan memulai booth. |
| **Periksa acara** → **Periksa sekarang** | — | Memeriksa ulang setiap file gambar dan layout acara. Pakai setelah menyalin acara atau jika saat mulai muncul pesan gambar hilang. |
| **Gambar latar** | tidak ada | Gambar latar layar idle. **Tampilkan latar** dan **Penuhi layar** (aktif = dipotong agar penuh, mati = seluruh gambar ditampilkan; bawaan aktif). |

Editor juga berisi bagian **Alur tamu**, **Mode pemotretan**, **Mulai tanpa sentuh**, **Waktu pemotretan**, **Berbagi** dan **Cetak**. Penjelasannya ada di bawah.

---

## Layar idle (ubin "Layar Idle & Suara", tab "Layar diam") — per acara

| Opsi | Bawaan | Saran | Fungsi / kapan diubah |
|---|---|---|---|
| **Layar idle**: Video / Gambar / Latar kamera langsung / Slideshow strip terbaru / Logo | Video | Video acara, atau slideshow setelah ada foto | Tampilan saat booth menunggu. Video tanpa file menampilkan logo snapsi. **Gambar** (1.1.0) menampilkan satu JPG/PNG layar penuh: **Pilih gambar**, lalu **Penuhi layar** (bisa terpotong) atau **Tampilkan utuh**. Gambar disalin ke dalam acara, jadi ikut saat ekspor dan backup. **Logo** hanya menampilkan logo snapsi. |
| **Detik per foto** (khusus slideshow) | 60 dtk | 5–10 dtk | Lama tiap foto. Kolom menerima 3–600 dtk, tetapi aplikasi menyimpan minimal **15 dtk**. |
| **Judul di layar idle (opsional)** | kosong | Nama acara | Teks besar di layar idle. |
| **Subjudul (opsional)** | kosong | Tanggal atau hashtag | Teks kecil di bawah judul. |
| **Tampilkan "sentuh layar untuk mulai"** | aktif | aktif | Pil ajakan untuk mengetuk. |
| **Tombol galeri di layar idle** | mati | mati untuk acara ramai | Tamu bisa melihat foto sebelumnya dan memindai QR lagi. Semua orang bisa melihat foto semua tamu. |
| **Gambar latar** | tidak ada | — | Sama dengan di editor acara. Dipakai di belakang slideshow jika belum ada foto. |
| **Video layar diam** → Pilih video MP4 / Ganti video / Hapus video | tidak ada | MP4 pendek (beberapa MB) | Video idle, tanpa suara dan diputar berulang. |

Catatan: teks bantuan di bagian video masih menyebut layar "hanya menampilkan Snapsi" tanpa video. Di V1 yang tampil adalah logo snapsi.

## Suara (tab "Suara") — per acara

| Opsi | Bawaan | Saran | Fungsi / kapan diubah |
|---|---|---|---|
| **Suara aktif** | aktif | aktif | Mati: suara hitung mundur, rana dan musik dibisukan. |
| **Volume suara dan rana** | 80 | 70–90 | Keras suara dan bunyi rana. |
| **Ucapkan hitung mundur** | aktif | aktif | "Siap? Tiga… dua… satu!" sebelum tiap foto. "Siap?" hanya diucapkan jika hitung mundur 4 dtk atau lebih. |
| Bahasa suara: Bahasa Indonesia / Bahasa Inggris | Indonesia | Indonesia | Jika tablet tidak punya suara text-to-speech Bahasa Indonesia, dipakai bahasa Inggris dan muncul peringatan. |
| **Pakai file rekaman** | text-to-speech | — | MP3/M4A/WAV sekitar 4 dtk; mulai 4 dtk sebelum foto. **Pakai text-to-speech** kembali ke suara bawaan. |
| **Uji hitung mundur** | — | — | Memutar hitung mundur. |
| **Suara rana** | aktif | aktif | Bunyi klik saat memotret. **Uji suara rana** untuk mencoba. |
| **Putar musik di layar diam** | aktif | aktif jika ada musik | Hanya berbunyi jika file musik sudah dipilih. |
| **Pilih MP3** / Ganti musik / Hapus musik | tidak ada | — | File musik idle. |
| **Volume musik** | 40 | 30–50 | Buat lebih pelan dari suara hitung mundur. |

## Kamera (ubin "Kamera") — per perangkat

| Opsi | Bawaan | Fungsi |
|---|---|---|
| Daftar lensa: Kamera depan / Kamera belakang / Kamera eksternal (dengan "lensa n" di HP berlensa banyak) | Kamera depan | Lensa untuk memotret. Ubah jika tablet dipasang menghadap arah lain atau memakai kamera USB. |

Jika tidak ada kamera: "Kamera tidak ditemukan."

## Layout (ubin "Layout & Frame") — per acara

| Opsi | Bawaan | Fungsi / kapan diubah |
|---|---|---|
| Centang di tiap layout | tidak ada | Layout yang dicentang ditawarkan ke tamu, sesuai urutan (**Naikkan / Turunkan**). Jika tidak ada yang dicentang, dipakai "Thermal strip, 3 shots" bawaan. |
| **Impor .boothlayout** | — | Impor file layout dari flashdisk, Download atau folder bersama. Lihat [06 Layouts and Frame Templates](06%20Layouts%20and%20Frame%20Templates.md). |
| **Impor gambar bingkai** | — | Membuat layout dari bingkai JPG/PNG dengan editor slot. |
| **Lihat peringatan** | — | Menampilkan peringatan layout, misalnya lebar bukan 576 px. |
| **Bagikan sebagai .boothlayout** | — | Membagikan layout impor ke tablet lain. |
| **Hapus** | — | Menghapus layout impor (layout bawaan tidak bisa dihapus). |

Setiap layout menampilkan "n foto · lebar×tinggi px · dpi". Layout bawaan ditandai "bawaan".

Teks bantuan menyebut "dengan satu layout pilihan dilewati". **Di V1 layar pilih layout selalu tampil**, walaupun hanya ada satu layout.

### Teks di strip (di layar Layout) — per acara

| Opsi | Bawaan | Fungsi |
|---|---|---|
| **Judul di strip** | kosong | Dicetak oleh kolom teks yang memakai judul acara. |
| **Nama pasangan** | kosong | mis. "Rina & Dimas". |
| **Hashtag** | kosong | mis. "#RinaDimasWedding". |
| **Teks tambahan** | kosong | Kolom `{custom}`. Sama dengan "Teks khusus di strip" di editor acara. |
| **Format tanggal** | Bawaan layout | Pilihan: dd/MM/yyyy, dd/MM/yyyy HH:mm, d MMMM yyyy, dd.MM.yy, EEEE d MMMM yyyy, atau pola sendiri. Pola tidak valid tidak disimpan. |
| **Pratinjau** | — | Menampilkan strip dengan teks Anda. |

Kolom kosong tidak mencetak apa-apa.

## Paket & Harga (ubin "Paket & Harga") — per acara

| Opsi | Bawaan | Batas | Fungsi |
|---|---|---|---|
| **Nama paket n** | "1 strip", "2 strips", "3 strips" | — | Tampil di kartu paket tamu. |
| **Harga** | Rp 15.000 / 25.000 / 35.000 | 0 – 100.000.000 | 0 = gratis (tanpa langkah bayar). |
| **Jumlah strip dicetak** | 1 / 2 / 3 | 0 – 10 | Jumlah strip yang otomatis dicetak setelah sesi. |
| **Hapus paket ini** / **Tambah paket** | 3 paket | 1–3 | Dengan satu paket, layar paket dilewati. |
| **Kembalikan paket bawaan** | — | — | Kembali ke tiga paket bawaan. |

Saran: pakai 2–3 paket agar label "paling laris" membantu tamu memilih. Harga hanya tampil ke tamu jika Pembayaran diatur ke QRIS.

## Alur tamu (ubin "Alur Tamu") — per acara

Layar ini punya dua bagian: **Alur tamu** dan **Waktu pemotretan**.

### Alur tamu

| Opsi | Bawaan | Batas | Saran | Fungsi / kapan diubah |
|---|---|---|---|---|
| **Layar tinjau / ulang foto** | mati | — | mati untuk acara ramai, nyala untuk pernikahan | Nyala: tamu melihat strip dulu, bisa memilih filter dan foto ulang. Mati: cetak langsung setelah diproses. |
| **Layar QR unduhan** | 30 dtk | 10–600 dtk | 30–45 dtk | Lama QR unduhan tampil. |
| **Layar "Main lagi?"** | 60 dtk | 10–600 dtk | 30–60 dtk | Lama "mau foto lagi?" menunggu. |
| **Tampilkan GIF dan boomerang** | mati | — | mati kecuali Anda menjualnya | Menambahkan sakelar GIF dan boomerang serta kartunya di pilihan layout. |

Persetujuan dan survei ada di **Survei & Persetujuan**.

### Waktu pemotretan

| Opsi | Bawaan | Batas | Saran | Fungsi / kapan diubah |
|---|---|---|---|---|
| **Pemicu foto**: Ketuk untuk tiap foto / Otomatis | Ketuk | — | Ketuk | Ketuk: tamu mengetuk sebelum tiap foto (mulai sendiri setelah 45 dtk). Otomatis: tanpa ketukan. |
| **Hitung mundur sebelum foto pertama** | 5 dtk | 0–30 dtk | 5 dtk | — |
| **Hitung mundur antar foto** | 5 dtk | 0–30 dtk | 3–5 dtk | — |
| **Tampilkan setiap foto selama** | 2 dtk | 0–10 dtk | 2 dtk | Menampilkan foto yang baru diambil. |
| **Simpan foto ke galeri perangkat** | aktif | — | **mati** jika privasi tamu penting | Menyalin strip, foto dan GIF ke `Pictures/Snapsi/<acara>`. Aplikasi tidak pernah menghapus salinan ini. |
| **Kilatan layar di setiap foto** | aktif | — | aktif | Kilatan putih menerangi wajah. |
| **Suara rana** | aktif | — | aktif | Juga ada di tab Suara. |
| **Tampilkan bingkai foto di pratinjau** | aktif | — | aktif | Tamu melihat persis apa yang akan dicetak. |
| **Filter foto (bawaan acara)** | Normal | — | Normal | Normal, Hitam putih, Sepia, Kontras tinggi, Film pudar. Cetakan thermal selalu hitam putih. |
| **Tamu boleh memilih filter** | mati | — | mati | Pilihan filter di layar tinjau (hanya jika layar tinjau nyala). |

### Mode pemotretan dan mulai tanpa sentuh (di editor acara)

| Opsi | Bawaan | Fungsi |
|---|---|---|
| **Foto** | aktif | Mode strip biasa. |
| **GIF** | mati | 4 foto berjarak satu detik, diputar berulang; GIF + MP4. Hanya terlihat jika "Tampilkan GIF dan boomerang" nyala. |
| **Boomerang** | mati | Rekaman 2 detik maju-mundur; GIF + MP4. Sama seperti di atas. |
| **Tombol volume memulai sesi** | aktif | Bisa dengan remote shutter Bluetooth. Pembayaran tidak pernah dilewati. |
| **Menggerakkan perangkat memulai sesi** | mati | Memakai giroskop di layar idle. **Sensitivitas** (bawaan 50 %) dan **Mode yang dimulai** (bawaan mode pertama). |

Minimal satu mode pemotretan harus aktif; jika tidak, saat mulai muncul "belum ada mode pemotretan yang aktif".

## Printer (ubin "Printer") — per perangkat

| Opsi | Bawaan | Saran | Fungsi / kapan diubah |
|---|---|---|---|
| **Preset printer** (1.1.0) | 80 mm standar | Preset printer Anda | **80 mm standar** (1024 B / 20 ms / 50 ms), **80 mm pelan (printer murah/lama)** (512 B / 40 ms / 100 ms), **58 mm** (384 titik, tanpa pemotong) atau **Kustom**. Preset hanya mengisi lebar kertas, pemotong, dan kecepatan kirim. **Simpan pengaturan sekarang sebagai preset** menyimpan nilai Anda dengan nama (mis. model printer), maks 5; **Hapus preset** menghapusnya. |
| Daftar perangkat yang dipasangkan | tidak ada | Printer 80 mm Anda | Pasangkan dulu di Bluetooth Android (**Buka pengaturan Bluetooth**). Status: "Terhubung" atau "Tidak terhubung (terhubung saat mencetak)". |
| **Uji cetak** | — | Sebelum setiap acara | Penggaris harus mencapai kedua tepi; tingkat abu-abu harus terlihat berbeda. Juga membuat baris "Tes cetak hari ini" hijau. |
| **Putuskan** | — | — | Memutus sambungan Bluetooth. |
| Sambungan printer selama acara (1.1.0) | — | — | **mulai booth** menyambungkan printer di latar belakang dan menjaga sambungannya sampai **Selesai acara** atau **Putuskan** — juga saat Anda membuka dasbor atau keluar kiosk sebentar. Kalau gagal tersambung, booth tetap mulai dan dasbor, menu cepat, serta layar ini menampilkan "Printer tidak tersambung…"; nyalakan printer, cetakan mencoba lagi sendiri. |
| **Tombol cepat: Dorong kertas / Potong** (1.1.0) | — | — | **Dorong kertas** mengeluarkan kertas sekitar 3 cm; **Potong** memotong (hanya jika pemotong aktif). Keduanya tidak bisa dipakai saat sedang mencetak. |
| Lebar kertas: **80 mm (576 titik)** / **58 mm (384 titik)** | 80 mm | Sesuai printer | Salah lebar = hasil terpotong atau sempit. |
| **Potong setiap selesai cetak** | aktif | aktif | Printer tanpa pemotong mengabaikannya. |
| **Kepekatan cetak** (1.1.0) | 0 | 0, lalu sesuaikan | −3…+3. Geser ke **+** kalau cetakan terlalu pucat, ke **−** kalau terlalu gelap. Kecerahan diatur otomatis — pakai ini dulu; slider di bawah untuk penyesuaian halus. |
| **Kecerahan** | 10 | 0–20 | −50…50. Naikkan jika terlalu gelap. |
| **Kontras** | 1,1 | 1,0–1,3 | 0,5–2,0. |
| **Gamma** | 1,6 | 1,4–1,8 | 1,0–2,2. Lebih tinggi = nada tengah (wajah) lebih terang. |
| **Dithering** | Floyd–Steinberg | Floyd–Steinberg untuk foto | Juga Atkinson (lebih terang, lebih kontras) dan **Ambang (khusus teks)**. |
| **Kembalikan ke bawaan** | — | — | Mengembalikan empat pengaturan kualitas. |
| **Pengaturan pengiriman lanjutan** | baris per pita 128, ukuran potongan 1024, jeda antar potongan 20 ms, jeda antar pita 50 ms | bawaan | Kecilkan ukuran potongan atau perpanjang jeda jika cetakan berhenti di tengah atau rusak (atau pilih preset **80 mm pelan**). |
| **Kirim pengaturan panas ke printer** (di Lanjutan, 1.1.0) | mati | mati | Mengirim perintah panas printer (ESC 7) sesuai kepekatan sebelum setiap cetakan. **Tidak semua printer mendukung** — banyak yang mengabaikannya. Matikan kalau hasilnya aneh. |
| **Pratinjau** | — | — | Contoh hasil cetak printer. |
| **Antrean cetak** | — | — | Cetakan menunggu/gagal dengan **Coba lagi** / **Batal**. |

### Gulungan kertas (di layar Printer) — per perangkat

| Opsi | Bawaan | Batas | Fungsi |
|---|---|---|---|
| **Kertas lebih per strip** | 15 mm | 0–100 mm | Kertas yang keluar sampai pemotong setelah tiap strip. |
| **Atur kertas** (1.1.0) | — | — | Membuka dialog di bawah. Juga terbuka saat kartu **Sisa kertas** di dasbor diketuk. |
| **Gulungan baru** | — | — | Ketuk saat memasang gulungan baru; hitungan mulai dari nol dan **stok rol cadangan berkurang 1** (tidak pernah di bawah 0). |

Dialog **Atur kertas** (disimpan bersama dengan **Simpan**):

| Isian | Bawaan | Fungsi |
|---|---|---|
| **Sisa strip di rol ini** | perkiraan saat ini | Ketik hasil hitungan Anda; penghitung lanjut dari angka ini (tercatat di catatan). |
| **Stok rol cadangan** | 0 | Jumlah rol penuh yang Anda bawa. **Gulungan baru** mengambil satu. Dengan 1 atau 0 rol cadangan **dan** kertas hampir habis, dasbor dan layar kesiapan memberi peringatan. |
| **Ukuran rol**: **Meter** / **Strip per rol** | Meter, 30 m | Meter = panjang rol yang tertulis di kotak. Strip per rol = berapa strip yang dihasilkan satu rol terakhir kali (mis. 120); perkiraan lalu mengikuti angka itu. |
| **Batas peringatan kertas** | 15 strip | Di bawah jumlah strip ini dasbor memberi peringatan. 0 = tidak pernah. |

Layar menampilkan "Kertas: kira-kira sisa n strip (x dari y m terpakai)" (atau "(rol berisi n strip)") dan "Rol cadangan: n". Hitungan ini **perkiraan**. Pengguna 1.0.0 tetap memakai nilai 30 m / 15 mm mereka.

### Batas cetak per sesi (di layar Printer) — per perangkat (1.1.0)

| Opsi | Bawaan | Fungsi |
|---|---|---|
| **Maks cetak tambahan per sesi** | 3 | Cetakan berbayar atau voucher di luar paket. Kalau tercapai, tamu melihat "Batas cetak tambahan untuk sesi ini sudah tercapai." 0 = tanpa batas. |
| **Maks cetak ulang staf per sesi** | 2 | Cetakan gratis oleh staf untuk satu sesi (cetak ulang di menu cepat, Media acara → Cetak). Kalau tercapai: "Batas cetak ulang staf untuk sesi ini sudah tercapai". 0 = tanpa batas. Cetak ulang staf tidak mengurangi jatah cetak tamu. |

## Wi-Fi & unduhan (ubin "Wi-Fi & Download", tab "Berbagi & Wi-Fi") — per perangkat

| Opsi | Bawaan | Fungsi |
|---|---|---|
| **Nama Wi-Fi (SSID)** | kosong | Jaringan yang harus disambung tamu. **Pakai nama Wi-Fi saat ini** mengisi nama jaringan tablet (perlu izin lokasi dan lokasi aktif). |
| **Keamanan** | WPA | WPA, WEP atau **Terbuka**. |
| **Kata sandi** | kosong | Disimpan terenkripsi di tablet. |
| **Jaringan tersembunyi** | mati | Untuk SSID tersembunyi. |
| **Simpan** | — | Menyimpan form; **Pratinjau QR Wi-Fi** menampilkan QR. |
| Status **Server unduhan** | — | "Berjalan di http://IP:port" atau "Tidak berjalan (mulai bersama acara)". |
| **QR uji** | — | Pindai dengan HP di Wi-Fi yang sama; contoh foto harus terbuka. |
| **Hentikan server** | — | Menghentikan server unduhan (menyala lagi saat booth mulai). |

Tanpa nama Wi-Fi, tamu hanya melihat QR foto dan harus sudah berada di jaringan yang sama.

### Berbagi (di editor acara) — per acara

| Opsi | Bawaan | Batas | Fungsi |
|---|---|---|---|
| **Judul layar berbagi** | kosong → "simpan fotomu" | — | Judul layar QR unduhan. |
| **Kembali ke awal setelah** | 21 dtk | 5–600 dtk | Dipakai untuk batas waktu layar tinjau (×2) dan layar masalah cetak (×4). Layar QR sendiri memakai "Layar QR unduhan". |
| **Unduh lewat QR offline** | aktif | — | Mati: tanpa QR; layar menampilkan "Terima kasih!". |
| **Tautan unduhan berlaku selama** | 24 jam | 1–336 jam | Lama tautan unduhan tamu berlaku. |
| **Izinkan foto ulang** | aktif | — | Tombol foto ulang di layar tinjau. |
| **Foto ulang per sesi** | 1 | 0–5 | — |
| **Teks tombol foto ulang** | kosong = "Foto ulang" | — | Label sendiri untuk tombol foto ulang. |
| **Posisi tombol berbagi** | Bawah | — | **Tidak berpengaruh di V1.** |

### Cetak (di editor acara) — per acara

| Opsi | Bawaan | Batas | Fungsi |
|---|---|---|---|
| **Cetak** | aktif | — | Mati: tidak ada yang dicetak, apa pun paketnya. |
| **Cetak otomatis setelah sesi** | mati | — | Mencetak 1 strip otomatis jika sesi tidak punya cetakan paket (misalnya paket 0 strip). Paket sudah mencetak strip-nya sendiri. |
| **Maksimal salinan per tamu** | 1 | 1–10 | Salinan gratis per sesi. Tamu selalu boleh mencetak minimal sejumlah strip paket; salinan di atas itu bisa dijual (lihat Pembayaran). |
| **Batasi cetakan untuk acara ini** | mati | — | Menyalakan batas untuk seluruh acara. |
| **Maksimal cetakan untuk acara ini** | 0 | — | Batas seluruh acara (berlaku juga untuk cetak ulang). |

## Pembayaran (ubin "Pembayaran") — per acara, kecuali QRIS merchant

| Opsi | Bawaan | Batas | Saran | Fungsi |
|---|---|---|---|---|
| **Pembayaran**: Gratis / QRIS (dikonfirmasi staf) / QRIS gateway (nanti) | Gratis | — | QRIS untuk acara berbayar | Opsi gateway tidak bisa dipilih di V1. Dengan QRIS muncul catatan bahwa staf harus mengonfirmasi setiap pembayaran. |
| **Harga GIF / boomerang** | Rp 25.000 | 1.000 – 100.000.000 | — | Hanya tampil jika GIF/boomerang dinyalakan. Sesi foto memakai harga paket. |
| **Harga per cetak tambahan (0 = tidak dijual)** | 0 | 0 – 100.000.000 | 0 atau mis. Rp 10.000 | Salinan di atas "Maksimal salinan per tamu" bisa dibeli dengan harga ini di layar tinjau. |
| **Batas waktu pembayaran** | 300 dtk | 60–900 dtk | 180–300 dtk | Setelah itu pembayaran kedaluwarsa dan booth kembali ke layar idle. |
| **Jendela konfirmasi cepat** | 0 dtk | 0–120 dtk | 60 dtk saat ramai | Setelah satu pembayaran dikonfirmasi dengan PIN, pembayaran berikutnya bisa dikonfirmasi tanpa PIN selama sekian detik. 0 = selalu minta PIN. |
| **Tampilkan harga di tombol mulai** | aktif | — | — | **Tidak berpengaruh di V1** (harga tampil di kartu paket jika pembayaran QRIS). |
| **Terima voucher** | mati | — | aktif jika menjual voucher | Menampilkan "Saya punya voucher" di layar bayar. |
| **Masukkan nominal ke dalam QR** | mati | — | Uji dulu | Tamu tidak perlu mengetik nominal. Beberapa aplikasi dompet menolak kode yang diubah: uji dengan GoPay, OVO, DANA, ShopeePay dan aplikasi bank. |

### QRIS merchant (perangkat ini)

**Impor dari gambar** atau **Tempel teks QRIS**. Aplikasi membaca kode, menampilkan "Pakai QRIS ini? Merchant: … Kota: …" dan menyimpannya terenkripsi. Mengganti QRIS perlu PIN dan tercatat. Jika gambar tidak terbaca: "Tidak ada kode QR pada gambar itu. Coba foto yang lebih tajam dan lurus."

### Voucher

| Opsi | Bawaan | Fungsi |
|---|---|---|
| **Jumlah kode** | 10 | Jumlah kode yang dibuat. |
| **Pemakaian per kode** | 1 | Berapa kali satu kode bisa dipakai. |
| **Cetak gratis per kode (0 = untuk satu sesi)** | 0 | 0 = kode membayar satu sesi. Lebih dari 0 = kode membayar sejumlah cetak tambahan. |
| **Berlaku selama hari (0 = tanpa batas)** | 0 | Masa berlaku dalam hari. |
| **Buat kode** | — | Kode berbentuk `ABCD-EFGH`. |
| **Ekspor CSV** / **Lembar QR (PDF)** | — | Ekspor kode, atau lembar QR siap cetak. |

Setiap kode menampilkan jenisnya, masa berlaku dan "sisa n dari m".

## Catatan (tab "Catatan") — per acara

| Bagian | Fungsi |
|---|---|
| **Akhir acara** → Laporan acara / Cadangkan acara ini | Membuka laporan dan backup. |
| **Media acara** → **Buka daftar media** | Melihat, membagikan, mencetak dan menghapus foto. |
| **Catatan berbagi dan cetak** | Setiap catatan cetak dan QR dengan statusnya (Menunggu, Mencetak, Terkirim, Gagal, Tidak pasti, Dibatalkan). Cetakan gagal punya **Coba lagi**. |
| **Pembayaran dan ringkasan harian** | Per hari: sesi, jumlah dan nilai QRIS, voucher, gratis, total, batal/kedaluwarsa, refund, konfirmasi manual. Daftar pembayaran terbuka dan terakhir. |
| **Ekspor CSV** | `shares.csv` dan `payments.csv` lewat menu bagikan. |
| **Hapus semua catatan acara ini** | Menghapus catatan berbagi dan pembayaran (PIN). Terblokir selama ada pembayaran terbuka. Ekspor dahulu. |

## Survei & Persetujuan (ubin "Survei & Persetujuan") — per acara

| Opsi | Bawaan | Fungsi |
|---|---|---|
| **Minta tamu menyetujui** | mati | Menampilkan layar persetujuan setelah foto terakhir. Foto tamu yang tidak setuju dihapus. |
| **Teks pernyataan** | kosong → teks bawaan | Teks yang disetujui tamu. |
| **Minta tanda tangan** | mati | Tanda tangan dengan jari; bisa dicetak di layout yang punya kolom tanda tangan. |
| **Tampilkan survei** | mati | Maksimal 10 pertanyaan setelah foto terakhir. |
| Pertanyaan: **Pertanyaan**, **Pilihan ganda / Teks bebas**, **Wajib**, pilihan | pertanyaan baru: pilihan Yes/No | Urutkan dengan Naikkan/Turunkan. Pilihan ganda butuh minimal satu pilihan. |
| **Ekspor jawaban (CSV)** | — | Semua jawaban acara ini. |

## Galeri & Tampilan (ubin "Galeri & Tampilan") — per acara

| Opsi | Bawaan | Fungsi |
|---|---|---|
| **Yang dilihat tamu**: Layout cetak, Foto tunggal, GIF, Boomerang, Video | semua aktif kecuali foto tunggal | Jenis yang tampil di galeri tamu dan slideshow. Minimal satu tetap aktif. |
| **Rentang waktu**: Semua / 1, 3, 6, 12, 24 jam terakhir | Semua | Hanya menampilkan yang terbaru. |
| **n dtk per slide** | 5 dtk | 2–60 dtk; untuk mode slideshow. |
| **Tombol galeri di layar sambutan** | mati | Sama dengan tombol galeri di layar Idle. |
| **Mulai mode slideshow** | — | Memulai slideshow layar penuh. Untuk keluar: tekan lama pojok kanan atas dan masukkan PIN. |

"Cast ke TV (Google Cast) belum tersedia di versi ini."

## Kiosk & PIN (ubin "Kiosk & PIN") — per perangkat

| Opsi | Bawaan | Fungsi |
|---|---|---|
| **PIN staf** → Buat PIN / Ganti PIN | belum ada | 4–8 angka. Anda mendapat kode pemulihan 8 karakter satu kali. Ganti PIN meminta PIN lama. |
| Status **Mode kios** | — | "Kios aktif", "Booth terkunci, tetapi layar tidak disematkan", atau "Kios tidak aktif". |
| **Keluar dari mode kios** | — | Meminta PIN lagi, menghentikan sematan layar dan membuka kunci. |
| **Kunci lagi** | — | Mengunci, menyematkan layar dan kembali ke layar idle. |
| **Mode uji** | **aktif di versi debug ini** | Mengunci tanpa menyematkan layar agar bisa keluar saat menguji. **Matikan untuk acara sungguhan.** |
| **Buka pengaturan sematkan layar** | — | Membuka pengaturan sematkan layar Android. Nyalakan sematan dan permintaan PIN sebelum melepas sematan. |
| **Opsi aplikasi layar utama…** | tidak ditawarkan | Opsional menjadikan Snapsi aplikasi layar utama (dengan cara membatalkannya). |

## Tentang (ubin "Tentang") — per perangkat

| Bagian | Fungsi |
|---|---|
| **Nama perangkat** | Bawaan "Booth-XXXX". Muncul di ekspor. |
| **ID perangkat** + **Salin** | ID unik yang tetap ada walau direset. |
| Versi, tanggal build, **Lisensi sumber terbuka** | — |
| **Bahasa**: Sistem / Bahasa Indonesia / English | Bawaan Bahasa Indonesia. |
| **Mulai setelah perangkat menyala ulang** | Bawaan mati. Android versi baru mungkin memblokir ini kecuali Snapsi adalah aplikasi layar utama. |
| **Penyimpanan** | Ruang kosong, layout dan gambar, dan per acara: ukuran foto, sesi, cetak menunggu, pembayaran terbuka. **Hapus foto** per acara (PIN). |
| **Ekspor acara** | File `.boothevent` berisi pengaturan, layout impor dan gambar (tanpa foto). Opsi: sertakan catatan berbagi dan pembayaran. |
| **Impor .boothevent** | Impor; jika acara sudah ada: **Ganti** atau **Impor salinan**. |
| **Ekspor diagnostik** | Zip berisi log dan info perangkat (tanpa rahasia) untuk dukungan. |
| **Kosongkan antrean cetak** | Membatalkan semua cetakan yang menunggu. |
| **Reset data aplikasi** | Menghapus semuanya kecuali ID perangkat (PIN, dua konfirmasi). Lihat [Backup and Reset](05%20Features/Backup%20and%20Reset.md). |
| **Update aplikasi** (1.1.0) | Versi sekarang, **Terakhir dicek**, status (Sudah versi terbaru / Update x.y.z tersedia + yang baru / Mengunduh… / Siap dipasang / masalah), **Cek update** dan **Update sekarang**. Sakelar **Cek update otomatis** dan **Download otomatis kalau ada update** (keduanya aktif). Lihat *Memperbarui Snapsi* di bawah. |

Baris dukungan masih placeholder: "Tautan syarat dan kebijakan privasi akan ditambahkan di sini."

---

## Pojok tersembunyi dan menu cepat

Selama acara booth berada di mode kios dan hanya menampilkan layar tamu. Untuk membuka fungsi staf:

1. Ketuk **pojok kanan atas** (sekitar 72 dp, di atas logo snapsi) **3 kali dalam 1,5 detik**.
2. Masukkan **PIN**.
3. **Menu cepat staf** terbuka.

Ini berlaku di semua layar tamu: idle, layout, paket, bayar, kamera, tinjau, cetak, QR unduhan, main lagi, galeri dan slideshow.

| Item | Fungsi |
|---|---|
| **Konfirmasi pembayaran** (n menunggu) | Daftar pembayaran yang menunggu; **Konfirmasi lunas** menandai lunas dan memulai jendela konfirmasi cepat. Layar bayar tamu lanjut dalam sekitar satu detik. |
| **Masalah printer** | Setiap cetakan terbuka dengan **Coba lagi** atau **Batalkan cetak**. "Tidak ada masalah • n cetakan terbuka" jika semua baik. |
| **Ganti rol kertas** (≈ n strip tersisa) | Mulai menghitung gulungan baru dari nol. |
| **Cetak ulang strip terakhir** | Mencetak strip terbaru sekali lagi. Gratis, tercatat sebagai "reprint". Dihitung di "strip dicetak" dan kertas terpakai, bukan di pendapatan. Batas cetak acara tetap berlaku. Pesan: "Strip terakhir dikirim ke printer", "Belum ada strip untuk dicetak ulang", "Gagal mengantre cetak ulang…". |
| **Istirahat sebentar** | Menampilkan layar istirahat. Ketuk + PIN untuk kembali ke layar idle. |
| **Buka dasbor** | Membuka layar staf. Sematan layar tetap aktif; **mulai booth** kembali ke tamu. |
| **Keluar kiosk** | Menghentikan sematan layar, membuka kunci dan membuka dasbor. |

## Tugas staf selama acara

### Mengonfirmasi pembayaran

1. Tamu memindai QRIS dan membayar di aplikasinya.
2. Periksa layar sukses di HP tamu **atau** aplikasi merchant Anda (nominal, nama merchant, waktu).
3. Ketuk **Sudah bayar (staf)** di tablet → PIN (dilewati di dalam jendela konfirmasi cepat) → opsional ketik 4 karakter terakhir referensi → **Konfirmasi lunas**.

Atau pakai menu cepat → **Konfirmasi pembayaran**.

QRIS statis tidak bisa diperiksa otomatis. Selalu periksa sebelum mengonfirmasi. Setiap konfirmasi tercatat dengan waktu dan caranya.

### Cetak ulang

Menu cepat → **Cetak ulang strip terakhir** (strip terbaru). Untuk strip lama: dasbor → **Media acara** → buka sesi → **Cetak**. Setiap sesi boleh dicetak ulang staf sebanyak **Maks cetak ulang staf per sesi** (bawaan 2, layar Printer).

### Memperbarui Snapsi (1.1.0)

1. Sebelum atau sesudah acara (jangan di tengah acara): saat dasbor menampilkan **Update x.y.z tersedia**, ketuk **Update** (atau Pengaturan → Tentang → **Cek update**). Tablet perlu internet untuk ini; di luar itu Wi-Fi booth tanpa internet tidak masalah.
2. Baca yang baru, ketuk **Update sekarang**, masukkan PIN, lalu konfirmasi.
3. **Hanya pertama kali di tablet:** Snapsi menjelaskan bahwa Android perlu mengizinkannya memasang update. Ketuk **Buka pengaturan**, nyalakan **Izinkan dari sumber ini**, tekan Kembali. Update berlanjut.
4. Android mungkin bertanya "Update aplikasi ini?" → **Update**. Snapsi tertutup sebentar lalu terbuka lagi (atau ketuk notifikasi "Snapsi diperbarui ke x.y.z"). Acara, foto, layout, catatan, dan pengaturan tetap ada.

Update ditolak kalau sesi tamu atau booth sedang berjalan, mode kios (sematkan layar) aktif, baterai di bawah 30 % tanpa charger, atau masih ada cetakan menunggu — aplikasi memberi tahu alasannya. Update juga menolak file yang bukan update Snapsi asli (ukuran, checksum, atau tanda tangan salah). Kalau pemasangan gagal, **Coba lagi** mencoba lagi tanpa mengunduh ulang.

### Istirahat

Menu cepat → **Istirahat sebentar**. Tamu melihat "istirahat sebentar ya!". Ketuk → PIN → layar idle.

### Mengganti rol kertas

- Terencana: menu cepat → **Ganti rol kertas**, atau Printer → **Gulungan baru** (mengambil satu rol dari **Stok rol cadangan**).
- Menghitung kertas sendiri? Dasbor → ketuk **Sisa kertas** → **Atur kertas** → ketik **Sisa strip di rol ini**.
- Saat penghitung mencapai 0, cetakan berikutnya berhenti dan layar cetak menanyakan staf "Ganti rol kertas?" (setelah PIN): **Rol baru dipasang** (penghitung direset, cetak lanjut), **Cetak saja** (tetap cetak, penghitung hanya perkiraan) atau **Batalkan cetak**.
- Jika printer sendiri melaporkan "Kertas printer habis", pasang gulungan baru; cetakan lanjut sendiri (aplikasi memeriksa setiap 5 detik). Ketuk Gulungan baru agar penghitung benar.

### Keluar kiosk

Menu cepat → **Keluar kiosk**, atau Kiosk & PIN → **Keluar dari mode kios**, atau langkah 3 di **Selesai acara**.

Jika gerakan lepas sematan Android dipakai (tahan Kembali + Ringkasan), Android meminta PIN perangkat jika fitur "minta PIN sebelum melepas sematan" aktif.
