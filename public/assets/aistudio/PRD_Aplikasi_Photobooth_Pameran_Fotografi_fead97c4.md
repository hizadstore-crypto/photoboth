# PRD Aplikasi Photobooth Pameran Fotografi Sekolah

Versi 1.0 · Platform: Android native (APK) · Status: Draft

## 1. Ringkasan

Aplikasi Android (APK) yang berjalan di HP atau tablet untuk pameran fotografi sekolah. Foto dari kamera (Sony A6400 atau kamera tablet) langsung tampil di layar, diproses otomatis (frame, logo, teks), lalu diunggah ke Google Drive. Pengunjung bisa mengambil hasilnya lewat QR code, dan foto bisa dicetak di tempat.

**Nilai utama:** operator cukup menekan satu tombol, seluruh proses berikutnya berjalan otomatis tanpa transfer manual dan tanpa edit manual.

## 2. Latar Belakang dan Tujuan

### Masalah
- Foto dari kamera harus dipindah manual ke komputer, diedit, lalu dibagikan; lambat dan antrean pengunjung menumpuk.
- Hasil foto sulit sampai ke pengunjung setelah acara.
- Dokumentasi pameran tidak tersimpan rapi.

### Tujuan
1. Foto tampil di layar maksimal 5 detik setelah dipotret.
2. Hasil berframe tema pameran jadi otomatis, tanpa edit manual.
3. Semua foto tersimpan otomatis di Google Drive sekolah, rapi per sesi/tanggal.
4. Pengunjung bisa mengunduh foto sendiri lewat QR code.
5. Foto bisa dicetak di tempat pada kertas A4.
6. Aplikasi tetap berjalan walau internet putus (antrean offline).

### Bukan tujuan (v1.0)
- Aplikasi iOS atau versi web.
- Edit foto manual yang kompleks.
- Pembayaran atau penjualan foto.
- Filter berbasis AI (wajah, background removal).

## 3. Pengguna

| Peran | Deskripsi | Kebutuhan utama |
|---|---|---|
| Operator (panitia/guru/siswa OSIS atau ekstrakurikuler fotografi) | Menjalankan aplikasi selama pameran | Pengaturan mudah, tombol sedikit, status jelas |
| Pengunjung (siswa, guru, orang tua, tamu) | Difoto dan menerima hasil; boleh memotret sendiri atau dibantu operator | Cepat, hasil bagus, cara ambil foto gampang |
| Admin (guru pembina/IT sekolah) | Menyiapkan akun Drive, frame, dan tema | Foto tersimpan rapi dan aman |

## 4. Skenario Penggunaan

### Alur utama
1. Operator membuka aplikasi dan memilih **Mulai Sesi** (mis. "Pameran Foto 2026 Hari 1").
2. Aplikasi memeriksa koneksi kamera, login Google, dan koneksi internet.
3. Pengunjung berpose; operator atau pengunjung memotret dengan kamera.
4. Foto masuk ke HP/tablet dan tampil langsung sebagai preview.
5. Aplikasi menempelkan frame/logo/teks secara otomatis.
6. Hasil ditampilkan, lalu otomatis masuk antrean unggah ke Google Drive. Jika cetak otomatis aktif, foto langsung dicetak.
7. Setelah unggah selesai, muncul QR code berisi tautan foto.
8. Pengunjung memindai QR untuk mengunduh; layar kembali siap untuk foto berikutnya.

### Alur alternatif
- **Internet putus:** foto tersimpan lokal, status "Menunggu upload", dikirim otomatis saat internet kembali.
- **Kamera terputus:** muncul peringatan dan tombol sambung ulang; foto yang sudah masuk tidak hilang.
- **Foto kurang bagus:** operator memilih **Ulangi** (foto dibuang atau disimpan sebagai arsip, sesuai pengaturan).

## 5. Kebutuhan Fungsional

Prioritas: **P0** wajib untuk rilis pertama, **P1** penting, **P2** opsional.

### 5.1 Koneksi kamera
| ID | Kebutuhan | Prioritas |
|---|---|---|
| F-01 | Mode **kamera tablet** (CameraX) sebagai sumber foto paling dasar | P0 |
| F-02 | Mode **pantau folder**: aplikasi memantau folder tertentu (internal/SD card) dan memproses setiap foto baru | P0 |
| F-03 | Mode **USB/OTG** untuk kamera yang mendukung PTP/MTP, mengambil foto baru otomatis | P1 |
| F-04 | Mode **Wi-Fi/FTP**: aplikasi menyediakan server FTP lokal, kamera yang mendukung FTP push mengirim foto langsung (dukungan Sony A6400 perlu diverifikasi) | P1 |
| F-05 | Mendukung SDK/remote Sony untuk A6400 bila Wi-Fi/FTP atau USB tidak cukup | P2 |
| F-06 | Indikator status kamera (terhubung/terputus) dan sambung ulang otomatis | P0 |
| F-07 | Tombol potret di aplikasi (live view + capture) untuk kamera tablet | P0 |

### 5.2 Tampilan dan preview
| ID | Kebutuhan | Prioritas |
|---|---|---|
| F-10 | Foto baru tampil layar penuh otomatis, maksimal 5 detik setelah diterima | P0 |
| F-11 | Preview hasil setelah frame ditempel; pilihan **Ulangi** atau **Lanjut** (atau otomatis lanjut setelah N detik) | P0 |
| F-12 | Galeri sesi (thumbnail semua foto, status upload tiap foto) | P1 |
| F-13 | Layar tayang slideshow hasil terbaru untuk TV/proyektor | P1 |

### 5.3 Pemrosesan otomatis
| ID | Kebutuhan | Prioritas |
|---|---|---|
| F-20 | Menempelkan **frame/overlay PNG** transparan sesuai tema | P0 |
| F-21 | Menambah logo sekolah dan teks (nama acara, tanggal) | P0 |
| F-22 | Auto-crop/resize ke rasio tertentu (mis. 3:2, 4:5, 1:1) | P0 |
| F-23 | Pilihan sekitar 20 tema/frame yang bisa diganti operator (disiapkan admin) | P1 |
| F-24 | Filter dasar (hitam-putih, hangat, cerah) | P1 |
| F-25 | Layout kolase (2–4 foto dalam satu frame, gaya photostrip) | P2 |
| F-26 | Watermark opsional | P2 |

Pemrosesan dilakukan di perangkat (tanpa internet). Foto asli selalu disimpan terpisah dari hasil olahan.

### 5.4 Upload ke Google Drive
| ID | Kebutuhan | Prioritas |
|---|---|---|
| F-30 | Login Google satu kali oleh admin dan token tersimpan aman | P0 |
| F-31 | Upload otomatis hasil olahan ke folder Drive yang dipilih | P0 |
| F-32 | Struktur folder otomatis: `Nama Acara/Tanggal/` | P1 |
| F-33 | Antrean upload di latar belakang (WorkManager), retry otomatis dengan jeda bertahap | P0 |
| F-34 | Upload foto asli ke folder terpisah (opsional di pengaturan) | P1 |
| F-35 | Indikator status per foto: Menunggu, Mengunggah, Selesai, Gagal | P0 |
| F-36 | Opsi hanya upload lewat Wi-Fi | P1 |

### 5.5 Berbagi dan cetak
| ID | Kebutuhan | Prioritas |
|---|---|---|
| F-40 | Setelah upload selesai, tampilkan **QR code** tautan foto | P0 |
| F-41 | Tautan hanya untuk foto tersebut, bukan seluruh folder | P0 |
| F-42 | Cetak ke Epson L5290 (A4) lewat Wi-Fi; cetak otomatis bisa diaktifkan atau dinonaktifkan di pengaturan | P1 |
| F-43 | Kirim tautan via WhatsApp atau email | P2 |
| F-44 | Pilihan layout cetak A4: 1, 2, atau 4 foto per lembar, dengan garis potong | P1 |

### 5.6 Pengaturan dan administrasi
| ID | Kebutuhan | Prioritas |
|---|---|---|
| F-50 | Pengaturan sumber kamera, folder, rasio, tema, jeda otomatis | P0 |
| F-51 | Pengaturan akun Google dan folder tujuan | P0 |
| F-52 | Kunci pengaturan dengan PIN agar pengunjung tidak mengubahnya | P1 |
| F-53 | Mode kiosk (layar tidak mati, pengunjung tidak bisa keluar dari aplikasi) | P1 |
| F-54 | Ekspor/impor konfigurasi dan tema | P2 |
| F-55 | Statistik sesi (jumlah foto, sukses upload, gagal) | P1 |

### 5.7 Tambahan dari studi pembanding (lihat bagian 17)
| ID | Kebutuhan | Prioritas |
|---|---|---|
| F-60 | Dua mode resmi: **Mode Operator** dan **Mode Mandiri** (pengunjung memotret sendiri dengan tombol besar dan alur otomatis) | P0 |
| F-61 | Pemicu rana jarak jauh dari HP/tablet lain | P2 |
| F-62 | Masa simpan foto dengan hitung mundur dan penghapusan otomatis di Drive; galeri web per sesi sebagai pengembangan lanjutan | P1 |
| F-63 | Peringatan printer: kertas/tinta habis atau cetak gagal, dengan antrean cetak yang bisa diulang | P2 |
| F-64 | Pengenalan otomatis kamera dan printer yang tersambung | P1 |
| F-65 | Dasbor admin web sederhana (statistik sesi, status unggah) | P2 |

## 6. Kebutuhan Non-Fungsional

| Aspek | Target |
|---|---|
| Kinerja | Foto masuk sampai tampil ≤ 5 detik; pemrosesan frame ≤ 3 detik untuk foto hingga 12 MP |
| Keandalan | Tidak ada foto hilang saat aplikasi ditutup paksa, baterai habis, atau internet putus |
| Offline | Seluruh alur sampai preview dan penyimpanan lokal berjalan tanpa internet |
| Kompatibilitas | Android 8.0 (API 26) ke atas, RAM 8 GB; layar HP dan tablet; tampilan landscape |
| Penyimpanan | Foto lokal disimpan sampai upload sukses, lalu bisa dibersihkan otomatis sesuai pengaturan |
| Keamanan | OAuth 2.0, token di Android Keystore/EncryptedSharedPreferences, tanpa menyimpan password |
| Kemudahan | Operator baru bisa menjalankan sesi dalam ≤ 5 menit tanpa pelatihan |
| Ketahanan | Aplikasi tetap stabil minimal 8 jam penggunaan terus-menerus |

## 7. Privasi dan Keamanan

Pengunjung mayoritas siswa di bawah umur, jadi perlu kehati-hatian:
- Pasang pemberitahuan di area photobooth bahwa foto akan diunggah dan dibagikan lewat tautan.
- Tautan berbagi hanya untuk foto individu (tanpa membuka akses ke seluruh folder).
- Folder utama Drive tetap privat; hanya admin yang punya akses.
- Tentukan kebijakan penghapusan foto (mis. dihapus dari Drive setelah N hari atau setelah pameran selesai).
- Foto tidak dipakai untuk publikasi di luar kegiatan tanpa izin.

## 8. Arsitektur dan Teknologi

Aplikasi dibuat Android native penuh (rincian keputusan di bagian 18).

### Stack
- **Bahasa/UI:** Kotlin dengan Jetpack Compose, arsitektur MVVM.
- **Kamera tablet:** CameraX.
- **Pantau folder:** FileObserver atau Storage Access Framework.
- **Kamera A6400:** server FTP lokal tertanam, USB (PTP/MTP), atau SDK Sony, sesuai hasil uji kelayakan.
- **Pemrosesan gambar:** Android Canvas/Bitmap.
- **Antrean upload:** WorkManager dan database lokal Room.
- **Google Drive:** Credential Manager dan Drive API v3 dengan scope `drive.file`.
- **QR code:** ZXing.
- **Cetak:** Android Print Framework (Epson L5290, A4).
- **Build:** Gradle menghasilkan APK bertanda tangan.

### Alur data
Kamera → Penerima foto (folder / USB / FTP / kamera tablet) → Penyimpanan lokal (foto asli) → Prosesor gambar (frame, logo, crop) → Penyimpanan lokal (hasil) → Antrean upload (Room + WorkManager) → Google Drive → Tautan → QR code di layar dan/atau cetak

### Model data (ringkas)
- **Sesi:** id, nama acara, tanggal mulai, tema aktif, folder Drive.
- **Foto:** id, sesi, path asli, path hasil, status (diterima / diproses / menunggu upload / mengunggah / selesai / gagal), id file Drive, tautan, waktu, jumlah percobaan.
- **Tema:** id, nama, file frame, rasio, teks, logo.
- **Pengaturan:** sumber kamera, folder pantau, PIN, preferensi upload dan cetak.

## 9. Rancangan Layar

1. **Beranda/Mulai sesi:** nama sesi, pilih tema, pilih mode (Operator/Mandiri), status kamera, status internet, tombol *Mulai*.
2. **Layar utama (kiosk):** live view atau foto terakhir besar, tombol potret, indikator upload di sudut.
3. **Preview hasil:** foto berframe, tombol *Ulangi*, *Lanjut*, dan *Cetak*.
4. **Hasil dan QR:** QR code besar, petunjuk "Pindai untuk unduh", hitung mundur kembali ke layar utama.
5. **Galeri sesi:** grid thumbnail dengan status upload.
6. **Layar tayang:** slideshow hasil terbaru untuk TV/proyektor.
7. **Pengaturan (dikunci PIN):** kamera, tema, Drive, cetak, penyimpanan, kiosk.
8. **Pengelola tema:** impor frame PNG, atur posisi logo dan teks.

Tata letak landscape dan adaptif untuk layar HP maupun tablet, tombol besar, teks mudah dibaca dari jarak 1 meter.

## 10. Kasus Khusus

| Situasi | Perilaku yang diharapkan |
|---|---|
| Internet putus | Simpan lokal, antre, kirim otomatis nanti; QR ditampilkan setelah upload sukses (atau tombol "kirim nanti") |
| Kamera terputus mendadak | Peringatan jelas, coba sambung ulang, foto yang sudah masuk aman |
| Dua foto masuk bersamaan | Diproses berurutan lewat antrean |
| Penyimpanan hampir penuh | Peringatan ke operator, opsi hapus foto yang sudah terunggah |
| Token Google kedaluwarsa | Pemberitahuan login ulang tanpa menghentikan pemotretan |
| Kuota Drive habis | Peringatan jelas; foto tetap tersimpan lokal |
| Printer tidak tersedia | Peringatan jelas; foto tetap tersimpan dan terunggah, cetak bisa diulang |
| Aplikasi tertutup paksa | Saat dibuka lagi, antrean dilanjutkan dari status terakhir |
| Nama file bentrok | Nama file memakai penanda waktu dan nomor urut unik |

## 11. Metrik Keberhasilan

- ≥ 95% foto tampil di layar dalam ≤ 5 detik.
- ≥ 98% foto berhasil terunggah dalam 10 menit setelah koneksi tersedia.
- 0 foto hilang selama pameran.
- Rata-rata waktu dari jepret sampai QR muncul ≤ 30 detik (dengan internet).
- Operator baru bisa menyiapkan sesi tanpa bantuan.

## 12. Rencana Rilis

| Fase | Isi | Perkiraan |
|---|---|---|
| MVP | Kamera tablet + pantau folder, frame/logo/teks, upload Drive dengan antrean, QR code, Mode Operator/Mandiri dasar | 3–4 minggu |
| v1.0 | Jalur kamera A6400, cetak Epson dengan layout 1/2/4 foto, sekitar 20 tema, mode kiosk, PIN, galeri sesi, slideshow, masa simpan foto | +2–3 minggu |
| v1.1 (opsional) | Rana jarak jauh, peringatan printer, dasbor admin web, kolase, kirim WhatsApp | Setelah pameran |

Perkiraan waktu bergantung pada jumlah pengembang dan hasil uji kelayakan. Tahapan lengkap ada di bagian 18.

## 13. Pengujian

- **Fungsional:** tiap alur utama dan alternatif di bagian 4.
- **Perangkat:** uji di minimal 2 perangkat berbeda (ukuran layar dan versi Android), termasuk HP dan tablet.
- **Kamera dan printer:** uji dengan Sony A6400 dan Epson L5290 asli, termasuk cabut-colok kabel.
- **Jaringan:** uji internet mati, lemah, dan pulih kembali.
- **Beban:** simulasi foto beruntun dan penggunaan 8 jam.
- **Gladi resik** di sekolah minimal sehari sebelum pameran.

## 14. Risiko dan Mitigasi

| Risiko | Dampak | Mitigasi |
|---|---|---|
| Sony A6400 tidak kompatibel dengan jalur FTP/USB yang dipilih | Tinggi | Uji kelayakan lebih dulu; siapkan cadangan pantau folder, SDK Sony, atau kamera tablet |
| Internet sekolah tidak stabil | Sedang | Antrean offline; siapkan hotspot cadangan |
| Kuota atau batasan Google Drive API | Sedang | Kompres hasil secara wajar; pantau kuota; siapkan akun cadangan |
| Printer tidak terbaca dari Android | Sedang | Uji cetak sejak awal; cadangan cetak manual dari Drive |
| Baterai perangkat habis | Sedang | Charger tetap tersambung; peringatan baterai rendah |
| Pengunjung mengubah pengaturan | Rendah | Mode kiosk dan PIN |
| Masalah privasi foto siswa | Tinggi | Pemberitahuan, tautan per foto, kebijakan penghapusan |

## 15. Keputusan yang Sudah Diambil

| Hal | Keputusan | Dampak ke PRD |
|---|---|---|
| Kamera | Sony A6400 (ada Wi-Fi) | Jalur kirim foto ke Android perlu diverifikasi (lihat di bawah) |
| Perangkat | Android terbaru, RAM 8 GB, layar HP atau tablet | Tata letak adaptif untuk HP dan tablet |
| Akun Google Drive | Dipegang admin | Admin login sekali saat persiapan dan mengecek kuota Drive |
| Jumlah foto | Sekitar 50 foto | Beban kecil; fokus ke keandalan, bukan skala |
| Pemotretan | Pengunjung sendiri atau dibantu operator | Mode Mandiri dan Mode Operator (F-60) |
| Printer | Epson L5290, kertas A4 | Cetak lewat layanan cetak Android; diuji dengan perangkat asli |
| Cetak otomatis | Bisa diaktifkan atau dinonaktifkan | Aktif: setiap foto dicetak; nonaktif: cetak lewat tombol Cetak |
| Layout cetak | 1, 2, atau 4 foto per lembar A4 | Aplikasi menyusun foto dan menambah garis potong (F-44) |
| Tema | Sekitar 20, disiapkan admin, tanpa tema khusus per hari atau kelas | Satu daftar tema yang dipilih operator |
| Tanggal pameran | Masih lama | Jadwal bisa bertahap; ada waktu uji dengan kamera asli |
| Teknologi | Android native penuh (Kotlin) | Lihat bagian 18 |

**Perlu diverifikasi: koneksi Sony A6400 ke Android.** Belum dipastikan A6400 punya fitur FTP Transfer. Cek di kamera: MENU → Network → Transfer/Remote. Jika menu FTP ada, pakai mode FTP (F-04). Jika tidak ada, jalur cadangannya: kabel USB-C ke Android (mode penyimpanan/PTP), pantau folder, atau SDK/remote Sony (F-05). Satu uji dengan kamera dan perangkat Android asli menentukan jalur mana yang dipakai.

## 16. Lampiran: Daftar Periksa Hari Pameran

- Perangkat terisi penuh, charger tersambung, mode kiosk aktif.
- Login Google dan folder Drive sudah diuji.
- Frame dan tema aktif sudah benar.
- Kamera terhubung dan uji foto berhasil sampai QR dan cetak.
- Printer Epson L5290 menyala, kertas A4 dan tinta cukup.
- Hotspot cadangan siap.
- Pemberitahuan privasi terpasang.

## 17. Studi Pembanding: LabApps

LabApps (labapps.id) adalah layanan photobooth komersial berlangganan dari PT Pemuda Suka Acara. Berdasarkan tangkapan layar Wappalyzer, situsnya dibangun dengan Next.js 15, Tailwind CSS, dan Nginx. Bagian ini merangkum apa yang bisa dipelajari dan diterapkan pada PRD ini.

### Fitur LabApps menurut halaman resminya
- Dukungan kamera DSLR/mirrorless **Canon dan Nikon** lewat SDK (Sony tidak disebut).
- Editor template multi-layer di browser (CreationLab) atau unggah frame PNG transparan.
- Mode kiosk mandiri (self-service) dan mode operator; pembayaran QRIS dan voucher.
- Cetak ke dua printer sekaligus dengan pelacak sisa kertas.
- Filter kecantikan dan color grading berbasis GPU.
- QR code dan kirim otomatis lewat WhatsApp.
- Galeri web per sesi dengan tautan pendek dan hitung mundur masa simpan.
- Layar tayang slide untuk proyektor/LED dan pemicu rana jarak jauh dari HP atau tablet.
- Offline-first: sesi tetap jalan tanpa internet dan disinkronkan saat koneksi pulih.
- Paket Member dan Enterprise (multi-perangkat, white-label).

### Catatan penting
- **Kamera Sony A6400 tidak disebut** dalam daftar dukungan LabApps (hanya Canon dan Nikon), jadi LabApps tidak bisa dianggap otomatis cocok dengan kamera sekolah. Jalur koneksi A6400 tetap perlu diuji (lihat bagian 15).
- Teknologi web (Next.js) mengurus tampilan dan server. Sambungan ke kamera dan printer tetap butuh SDK atau perangkat pendukung; halaman LabApps tidak menjelaskan caranya.

### Yang diadopsi ke PRD ini
| ID | Kebutuhan | Prioritas | Asal ide |
|---|---|---|---|
| F-60 | Mode Operator dan Mode Mandiri | P0 | Mode self-service dan operator |
| F-13 | Layar tayang slideshow untuk TV/proyektor (naik dari P2 ke P1) | P1 | Live view screen |
| F-61 | Pemicu rana jarak jauh dari HP/tablet lain | P2 | Remote shutter |
| F-62 | Masa simpan foto dengan hitung mundur dan penghapusan otomatis di Drive | P1 | Cloud gallery dan masa simpan |
| F-63 | Peringatan printer dan cetak ulang | P2 | Paper tracker |
| F-64 | Pengenalan otomatis kamera dan printer | P1 | Auto-detect hardware |
| F-65 | Dasbor admin web sederhana | P2 | Admin dashboard |

### Yang tidak diadopsi (di luar kebutuhan sekolah)
- Pembayaran QRIS, voucher, dan kasir tunai: pameran sekolah tidak menjual foto.
- Multi-perangkat Enterprise, white-label, dan paket berlangganan.
- Editor template di dalam aplikasi: admin cukup menyiapkan sekitar 20 frame PNG transparan dengan alat desain biasa (mis. Canva atau Photoshop) lalu mengimpornya (F-54).
- Filter kecantikan GPU: hanya opsional di versi lanjutan.
- Cetak dua printer sekaligus: cukup satu Epson L5290.

## 18. Keputusan Teknologi dan Rencana Tugas Pengembangan

### Keputusan
Aplikasi dibuat **Android native penuh (Kotlin)** dan dibagikan sebagai APK bertanda tangan yang dipasang langsung ke perangkat (tanpa Play Store). Opsi lain, yaitu tampilan web (Next.js + Tailwind) yang dibungkus APK, tidak dipilih. Dasbor admin web (F-65) tetap opsional dan terpisah.

| Komponen | Teknologi |
|---|---|
| Bahasa dan tampilan | Kotlin, Jetpack Compose, arsitektur MVVM |
| Kamera tablet | CameraX |
| Pantau folder | FileObserver / Storage Access Framework |
| Kamera A6400 | FTP server lokal, USB (PTP/MTP), atau SDK Sony, sesuai hasil uji Tahap 0 |
| Pengolah gambar | Android Canvas/Bitmap |
| Data dan antrean | Room dan WorkManager |
| Google Drive | Credential Manager dan Drive API v3 (scope `drive.file`) |
| QR code | ZXing |
| Cetak | Android Print Framework (Epson L5290, A4) |

### Tahap 0: Uji kelayakan (sekitar 1 minggu)
Tujuan: memastikan jalur kamera dan printer sebelum pengembangan penuh.
- Cek menu FTP di Sony A6400 (MENU → Network → Transfer/Remote) dan uji kirim foto ke Android.
- Uji kabel USB-C A6400 ke Android (mode penyimpanan/PTP).
- Uji cetak A4 dari Android ke Epson L5290 lewat layanan cetak.
- Uji login Google dan unggah satu foto ke Drive lewat Drive API.
- **Keluaran:** keputusan jalur kamera (FTP, USB, atau SDK Sony) dan catatan hasil uji cetak.

### Tahap 1: MVP (sekitar 3–4 minggu)
- Proyek Kotlin + Compose, struktur MVVM, database Room, navigasi, tema tampilan.
- Sesi (mulai, selesai, nama acara) dan pengaturan dasar.
- Sumber foto: kamera tablet (CameraX) dan pantau folder.
- Pengolah gambar: frame PNG, logo, teks, auto-crop.
- Preview hasil dengan tombol Ulangi/Lanjut.
- Login Google, unggah ke Drive, antrean WorkManager dengan percobaan ulang, status per foto.
- QR code tautan foto.
- Mode Operator dan Mode Mandiri dasar (F-60).
- **Selesai bila:** foto dari folder atau kamera tablet bisa menjadi foto berframe, terunggah ke Drive, dan menampilkan QR, termasuk saat internet dimatikan lalu dinyalakan kembali.

### Tahap 2: Versi 1.0 (sekitar 2–3 minggu setelah MVP)
- Jalur kamera Sony A6400 sesuai hasil Tahap 0, dengan status kamera, sambung ulang, dan deteksi otomatis (F-06, F-64).
- Cetak ke Epson L5290: tombol Cetak, opsi cetak otomatis on/off, layout 1, 2, atau 4 foto per lembar A4 dengan garis potong (F-42, F-44).
- Pengelola tema: impor sekitar 20 frame PNG, pilih tema aktif (F-23).
- Mode kiosk dan kunci PIN, galeri sesi, statistik sesi.
- Layar tayang slideshow untuk TV/proyektor (F-13).
- Masa simpan foto dan penghapusan otomatis di Drive (F-62).
- **Selesai bila:** alur lengkap berjalan dengan kamera A6400 dan printer Epson asli.

### Tahap 3: Pengujian dan gladi resik (sekitar 1–2 minggu)
- Uji perangkat, jaringan, beban foto beruntun, dan pemakaian 8 jam.
- Gladi resik di sekolah minimal sehari sebelum pameran.
- Rilis APK bertanda tangan dan panduan singkat untuk operator.

### Tahap 4: Pengembangan lanjutan (opsional, setelah pameran)
- Pemicu rana jarak jauh dari HP lain (F-61).
- Peringatan printer: kertas atau tinta habis dan cetak ulang (F-63).
- Dasbor admin web (F-65) dan galeri web per sesi.
- Kolase, filter tambahan, dan tombol kirim WhatsApp.

Perkiraan waktu bergantung pada jumlah pengembang. Karena tanggal pameran masih lama, tahapan bisa dijalankan berurutan tanpa terburu-buru.
