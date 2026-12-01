# Dokumentasi Aplikasi Calories (Mobile)

Android & iOS · Kotlin Multiplatform + Compose Multiplatform · 30 November 2026 · Bahauddinnafis

Penanda status yang dipakai di dokumen ini:

- **Saat ini**: perilaku yang sudah berjalan di aplikasi.
- **Batasan**: perilaku saat ini yang punya keterbatasan integrasi dengan backend.
- **Rencana**: belum diimplementasikan.

## Overview

Calories adalah aplikasi pencatat asupan gizi harian untuk pengguna Indonesia. Pengguna cukup memotret makanan; AI di backend mengenali makanan, memperkirakan porsi, lalu menghitung kalori dan makronutrisi dari sumber berikut:

- **Bahan pangan:** TKPI 2020 (Tabel Komposisi Pangan Indonesia), lalu USDA FoodData Central bila tidak ada di TKPI.
- **Produk kemasan:** Open Food Facts, database produk yang datanya dikontribusikan pengguna (lisensi ODbL), bukan sumber resmi.
- **Estimasi AI:** dipakai terakhir bila tidak ada data yang cocok, dan selalu ditandai sebagai estimasi.

Fitur utama:

| Fitur | Ringkasan | Status |
| --- | --- | --- |
| Onboarding & profiling | 6 langkah: tujuan berat badan, data tubuh, aktivitas, preferensi diet & alergi, jadwal makan, ringkasan target | Saat ini |
| Scan makanan | Kamera (mode Otomatis 3 detik atau Manual) dan galeri; foto dikirim ke AI untuk dianalisis | Saat ini |
| Hasil gizi | Kalori, karbohidrat, protein, lemak, rincian bahan, sumber data, tingkat keyakinan AI, catatan gizi personal | Saat ini |
| Koreksi | Ubah porsi yang dimakan, berat bahan, atau tambah kalori tersembunyi (kuah santan, kerupuk, kecap, dll.) lalu dihitung ulang | Saat ini |
| Beranda | Ringkasan hari ini, sisa kalori, progres makro, air minum, insight harian, rekomendasi menu, catatan asupan | Saat ini |
| Produk kemasan | Cari produk berdasarkan nama atau barcode (Open Food Facts), lalu catat sebagai asupan | Saat ini |
| Rekomendasi menu | Menu berbasis TKPI yang sesuai sisa kalori, waktu makan, tujuan, preferensi, dan alergi | Saat ini |
| Air minum | Catat per gelas (250 ml), target default 8 gelas | Saat ini |
| Riwayat | Semua catatan asupan di perangkat, konsistensi 7 hari terakhir dan rata-rata kalori dihitung lokal, hapus catatan | Saat ini |
| Target & Profil | Anggaran kalori harian, TDEE, distribusi makro, berat saat ini vs target, hitung ulang profiling | Saat ini |
| Sinkronisasi cloud | Akun anonim; data utama tersimpan di perangkat dan diunggah ke backend. Backend saat ini menyimpan profil, meal log, dan air di memori sehingga salinan server belum permanen | Batasan |
| Pulihkan riwayat dari server (pindah/instal ulang perangkat) | Aplikasi belum mengambil meal log dari server | Rencana |

## Business Requirement

- Pengguna dapat mencatat makanan cukup dengan memotretnya, tanpa mengetik nama dan berat satu per satu.
- Nilai gizi harus dapat dipercaya: utamakan TKPI 2020 dan USDA untuk bahan pangan, Open Food Facts hanya untuk produk kemasan, tandai jelas bila nilai berasal dari estimasi AI, dan jangan menampilkan nilai kosong sebagai 0.
- Pengguna mendapat target kalori dan makro harian yang dipersonalisasi dari profilnya (BMR, TDEE, tujuan, laju perubahan berat).
- Pengguna bisa mengoreksi hasil AI (porsi, bahan, kalori tersembunyi) agar catatan sesuai kenyataan.
- Aplikasi membantu pengguna tetap di jalur target lewat insight harian, rekomendasi menu, dan pengingat air minum.
- Aplikasi tetap bisa dipakai saat offline; data di perangkat tidak hilang dan diunggah saat koneksi kembali. Penyimpanan permanen di server masih menunggu database backend (lihat Status Integrasi dengan Backend).
- Pengguna tidak perlu membuat akun untuk mulai memakai aplikasi (akun anonim otomatis).
- Satu basis kode untuk Android dan iOS agar fitur dan perilaku konsisten di kedua platform.

## User Flow

### Pertama kali membuka aplikasi

```
User membuka app
↓
Onboarding (6 langkah)
  1. Tujuan: turun / jaga / naik berat badan, target berat, laju per minggu
  2. Data tubuh: nama, jenis kelamin, usia, tinggi, berat
  3. Tingkat aktivitas
  4. Preferensi diet & alergi
  5. Jadwal makan, target hidrasi & peringatan kalori
  6. Ringkasan target kalori & makro
↓
Masuk ke Beranda (akun anonim dibuat otomatis di latar belakang)
```

### Scan makanan

```
User tap tombol Scan di bottom bar
↓
Izin kamera (jika belum diberikan)
↓
Scanner: mode Otomatis (hitung mundur 3 detik) / Manual / pilih dari galeri
↓
Layar "Menganalisis makanan" (bisa dibatalkan)
↓
Hasil analisis
├── Lengkap      → Layar Hasil: pilih porsi yang dimakan → "Catat Gizi"
├── Sebagian     → Layar Hasil + peringatan data gizi belum lengkap
├── Gizi tidak tersedia → Layar khusus: Coba Lagi / Koreksi Makanan / Scan Makanan Lain
└── Gagal        → Layar error: Coba Lagi (dengan hitung mundur bila layanan sibuk) / Kembali ke Beranda
↓
(opsional) Koreksi porsi & bahan → estimasi live → terapkan → hasil dihitung ulang
↓
Catatan tersimpan di riwayat dan disinkronkan ke cloud
```

### Pencatatan tanpa foto

```
Beranda
├── Tap rekomendasi menu → catat 1 porsi
├── Cari Produk Kemasan → ketik nama / barcode → pilih produk → catat
└── Tap "+ 250ml" → tambah 1 gelas air
```

### Navigasi utama

Bottom bar: **Beranda · Riwayat · [Scan] · Target · Profil**. Tombol back sistem menutup alur scan/koreksi terlebih dahulu, lalu kembali ke tab Beranda.

## Technical Solution

### Struktur modul

| Modul | Isi |
| --- | --- |
| `composeApp` | Library KMP berisi seluruh kode bersama: `ui/`, `domain/`, `data/`, `di/`, `core/` (`commonMain`, `androidMain`, `iosMain`) |
| `androidApp` | Aplikasi Android: `Application`, `MainActivity`, ikon, `BuildConfig.BACKEND_BASE_URL` |
| `iosApp` | Proyek Xcode untuk iOS, konfigurasi di `Config.xcconfig` |

### Arsitektur

Aplikasi memakai MVVM + Repository dengan Clean Architecture ringan. UI hanya bergantung pada interface di `domain`.

```
UI (Compose Multiplatform screens)
↓
ViewModel (ScanViewModel, HomeViewModel, HistoryViewModel, ProfileViewModel)
↓
Use Case (LogMealUseCase, GetScanDailyContextUseCase)
↓
Repository interface (domain/repository)
↓
Repository implementation (data/repository)
├── Remote: CaloriesApi (Ktor) → Backend Calories /api/v1
└── Local : Room (riwayat scan), Key-Value Store (profil, air, status sync),
            Secure Storage (token sesi), ImageStore (foto makanan)
↓
CloudSyncManager (sinkronisasi latar belakang)
```

### Keputusan teknis utama

| Area | Solusi |
| --- | --- |
| Navigasi | State machine sederhana: `AppTab` untuk tab dan `ScanUiState` untuk alur scan (Home, Scanner, Loading, Success, Warning, NutritionUnavailable, Error, Editing) |
| Dependency Injection | Koin (`di/Koin.kt`): modul core, platform, data, sync, domain, viewmodel |
| Jaringan | Ktor Client (OkHttp di Android, Darwin di iOS); timeout connect 30 dtk, request 60 dtk; header `X-Timezone` dan `Authorization: Bearer` otomatis |
| Autentikasi | Akun anonim (`POST /auth/anonymous`); refresh token otomatis saat 401; token disimpan di Android Keystore / iOS Keychain |
| Data lokal | Room (database versi 11, dengan migrasi) untuk riwayat; multiplatform-settings untuk profil, air minum, dan status sync |
| Offline-first | Room dan key-value store adalah sumber data UI. `CloudSyncManager` mengunggah profil, penghapusan, catatan makan, dan air minum saat aplikasi dibuka dan 1,5 detik setelah setiap perubahan lokal. Gagal = tetap pending |
| Idempotensi meal log | `scanId` dikirim sebagai `client_log_id`; backend mengembalikan log yang sudah ada bila dikirim ulang, sehingga tidak terjadi duplikasi |
| Idempotensi air | Aplikasi mengirim `client_id` per gelas, tetapi backend belum memakainya (lihat Status Integrasi dengan Backend) |
| Target harian | Mifflin-St Jeor × faktor aktivitas, disesuaikan dengan tujuan; makro 45% karbohidrat / 30% protein / 25% lemak; `calculated_targets` dari server menggantikan perhitungan lokal setelah profil berhasil diunggah |
| Foto scan | Diubah ke JPEG kualitas 85 dengan sisi terpanjang maksimal 1024 px sebelum upload (CameraX di Android, UIKit di iOS) |
| Error API | Error envelope backend (`code`, `message`, `retryable`) dibaca dan ditampilkan; `ai_rate_limited` menghormati header `Retry-After` |
| Logging | Kermit; tag `ScanBenchmark`, `CloudSync`, `ScanViewModel`, termasuk header `Server-Timing` backend |

### Status Integrasi dengan Backend

| Topik | Perilaku mobile | Status |
| --- | --- | --- |
| Penyimpanan data di server | Perangkat adalah sumber data utama. Backend menyimpan profil, meal log, dan air di memori, jadi data server hilang saat backend restart. Data di perangkat tidak terpengaruh | Batasan |
| Meal log setelah backend restart | Log yang sudah ditandai tersinkron tidak diunggah ulang. Bila log itu nanti diubah (porsi, jenis makan, atau koreksi), aplikasi mengirim `PATCH /me/meal-logs/{log_id}`; jika server membalas 404, aplikasi langsung mengirim `POST /me/meal-logs` dengan body yang sama (`client_log_id` = `scanId`) dan menyimpan `log_id` baru dari respons. Jika `POST` gagal, log tetap pending dan dicoba lagi pada sync berikutnya | Batasan |
| Profil setelah backend restart | Profil hanya diunggah ulang bila pengguna mengubahnya. Respons `GET /me/profile` 404 belum memicu upload ulang | Batasan |
| Air minum setelah backend restart | Tampilan memakai nilai terbesar antara perangkat dan server, jadi jumlah gelas di perangkat tidak berkurang | Saat ini |
| Duplikasi air minum | Gelas dihapus dari antrean hanya setelah server membalas 2xx. Kalau server sudah mencatat tetapi respons hilang (timeout), gelas itu dikirim ulang dan server menghitungnya dua kali. Karena tampilan memakai nilai terbesar, jumlah ganda dari server bisa ikut tampil di perangkat | Batasan |
| Isi `PATCH /me/meal-logs/{log_id}` | Aplikasi mengirim seluruh isi log (nama, nutrisi, berat, waktu). Backend hanya memakai `consumed_weight_g`, `meal_type`, dan `logged_at`, lalu menskalakan nutrisi linear. Perubahan nama atau nutrisi hasil koreksi tidak tercermin di server | Batasan |
| Target sebelum sync | Target dihitung lokal sampai `calculated_targets` dari server diterima. Rumus lokal untuk tujuan **naik** berat memakai +700 kkal per kg/minggu, sedangkan backend memakai 7700/7 ≈ 1100, jadi angka bisa berbeda sampai sync berhasil | Batasan |
| Upload ulang profil saat server membalas 404 | Belum ada | Rencana |
| Idempotensi air dengan `client_id` di backend | Mobile sudah mengirim `client_id`; menunggu backend menerimanya | Rencana |
| Ambil meal log dan ringkasan mingguan dari server (`GET /me/meal-logs`, `GET /me/summary/weekly`) | Belum dipakai; riwayat dan konsistensi dihitung dari data lokal | Rencana |
| Menyamakan rumus target lokal dengan backend | Belum ada | Rencana |

## API / Dependency

### Endpoint backend yang dipakai

Base URL diatur lewat `BACKEND_BASE_URL` (Android: `local.properties`, default emulator `http://10.0.2.2:8000/`; iOS: `Config.xcconfig`).

Daftar lengkap endpoint backend ada di `API_CONTRACT.md` (backend `tkpi-extractor`). Tabel ini hanya endpoint yang dipanggil aplikasi.

| Method | Endpoint | Kegunaan | Status |
| --- | --- | --- | --- |
| POST | `/api/v1/auth/anonymous` | Membuat akun anonim dan token | Saat ini |
| POST | `/api/v1/auth/refresh` | Memperbarui access token | Saat ini |
| POST | `/api/v1/scans` | Analisis foto makanan (multipart `image` + `remaining_kcal`, `remaining_protein_g`, `goal`) | Saat ini |
| POST | `/api/v1/scans/{scan_id}/recalculate` | Hitung ulang setelah koreksi bahan dan add-on | Saat ini |
| POST | `/api/v1/nutrition/estimate` | Estimasi live di layar koreksi (tidak disimpan) | Saat ini |
| GET | `/api/v1/insights/daily` | Insight dan saran harian untuk kartu beranda | Saat ini |
| GET | `/api/v1/recommendations/meals` | Rekomendasi menu berbasis TKPI | Saat ini |
| GET | `/api/v1/products/search` | Cari produk kemasan (Open Food Facts) berdasarkan nama, parameter `query` | Saat ini |
| GET | `/api/v1/products/barcode/{barcode}` | Detail produk kemasan berdasarkan barcode | Saat ini |
| GET | `/api/v1/me/profile` | Ambil `calculated_targets` dari server saat aplikasi dibuka | Saat ini |
| PUT | `/api/v1/me/profile` | Unggah profil setelah onboarding atau perubahan profil | Saat ini |
| POST | `/api/v1/me/meal-logs` | Unggah catatan makan baru (`client_log_id` = `scanId`) | Saat ini |
| PATCH | `/api/v1/me/meal-logs/{log_id}` | Unggah perubahan catatan makan (`log_id` dari respons POST) | Batasan |
| DELETE | `/api/v1/me/meal-logs/{log_id}` | Hapus catatan makan; 404 dianggap sudah terhapus | Saat ini |
| POST | `/api/v1/me/water-logs` | Unggah 1 gelas (`amount_ml` 250, `logged_at`, `client_id`) | Batasan |
| GET | `/api/v1/me/water-logs/today` | Total air hari ini dari server | Saat ini |
| GET | `/api/v1/me/meal-logs`, `/api/v1/me/summary/weekly`, `/api/v1/reference/options` | Belum dipanggil aplikasi | Rencana |

### Library

| Library | Versi | Kegunaan |
| --- | --- | --- |
| Kotlin / Kotlin Multiplatform | 2.4.21 | Bahasa dan target Android + iOS |
| Compose Multiplatform | 1.12.2 (Material3 1.9.0) | UI bersama |
| AndroidX Lifecycle (KMP) | 2.11.0 | ViewModel dan lifecycle di Compose |
| AndroidX NavigationEvent | 1.1.0 | Penanganan tombol/gesture back |
| Ktor Client | 3.6.1 | HTTP, auth bearer, logging, JSON |
| kotlinx.serialization | 1.13.0 | Parsing JSON |
| kotlinx.coroutines | 1.11.0 | Asinkron dan Flow |
| kotlinx.datetime | 0.8.0 | Tanggal dan zona waktu |
| Koin | 4.2.2 | Dependency injection |
| Room + SQLite bundled | 2.8.5 / 2.7.1 | Database lokal riwayat |
| multiplatform-settings | 1.3.0 | Key-value store |
| Kermit | 2.2.0 | Logging |
| CameraX | 1.3.1 | Kamera di Android |
| Accompanist Permissions | 0.34.0 | Izin kamera di Android |
| Android Gradle Plugin | 9.5.2 | Build Android |

### Platform API

- Android: CameraX, `ImageDecoder` (galeri), Android Keystore (token).
- iOS: AVFoundation (kamera), PHPicker (galeri), UIKit (resize JPEG), Keychain (token).

### Konfigurasi build Android

`applicationId` `com.nafis.calories`, `minSdk` 33, `targetSdk` 36, `compileSdk` 37, `versionName` 1.0. Cleartext HTTP hanya diizinkan di build debug.

## Edge Cases

| Kondisi | Perilaku aplikasi |
| --- | --- |
| Izin kamera ditolak | Layar izin kamera dengan penjelasan; pengguna tetap bisa memilih foto dari galeri |
| Cahaya kurang saat memindai | Hint untuk menyalakan lampu atau pindah ke tempat lebih terang |
| Foto bukan makanan / tidak terdeteksi | Pesan dari backend (`no_food_detected`); pengguna kembali ke beranda atau mengambil foto lain |
| Foto lebih dari 5 MB | Ditolak sebelum upload dengan pesan ukuran terlalu besar |
| Layanan AI sibuk (503 `ai_rate_limited`) | Pesan "layanan sedang sibuk"; tombol Coba Lagi dikunci sesuai `Retry-After`; tidak ada retry otomatis |
| Timeout analisis | Pesan analisis terlalu lama; bisa coba lagi |
| Tidak ada internet saat scan | Pesan periksa koneksi; bisa coba lagi |
| Sebagian bahan tidak punya data gizi | Hasil tetap tampil dengan peringatan total mungkin lebih rendah |
| Makanan dikenali tapi gizi tidak tersedia | Layar khusus; hasil tidak masuk riwayat; pengguna bisa koreksi nama bahan |
| Nilai gizi berasal dari estimasi AI | Disclaimer AI ditampilkan; nilai kosong tampil "-" bukan 0 |
| Backend restart (data server di memori hilang) | Data di perangkat tetap utuh; salinan server tidak otomatis dipulihkan (lihat Status Integrasi dengan Backend) |
| Pengguna menutup scan saat analisis berjalan | Request dibatalkan, kembali ke beranda |
| Offline saat mencatat makanan / air | Data tersimpan di perangkat dan diunggah saat online |
| Access token kedaluwarsa | Refresh otomatis; bila refresh ditolak, sesi dihapus dan akun anonim baru dibuat, data lokal diunggah ulang |
| Catatan dihapus saat offline | Penghapusan diantrikan dan dikirim saat online; 404 dari server dianggap selesai |
| Produk kemasan tidak ditemukan | Daftar hasil kosong, bukan error |
| Belum ada profil | Nilai sementara 1.790 kkal dan 8 gelas air (ditandai belum dipersonalisasi). Karena onboarding wajib, nilai ini praktis tidak tampil di layar utama. Setelah onboarding, target dihitung lokal lalu diganti `calculated_targets` dari server setelah profil berhasil diunggah |
| Pergantian hari | Ringkasan harian dan air minum dihitung ulang memakai zona waktu perangkat |
| Update dari versi lama aplikasi | Riwayat, profil, air minum, foto, dan sesi tetap ada (nama storage dan migrasi database dipertahankan) |

## Testing

Unit test berada di `composeApp/src/commonTest` (mis. `ScanMapperTest`) dan dijalankan dengan `./gradlew :composeApp:allTests`. Skenario manual di bawah dijalankan di perangkat Android dan iOS.

| Scenario | Expected |
| --- | --- |
| Install baru, isi onboarding lengkap | Target kalori & makro tampil di ringkasan; masuk ke Beranda |
| Input onboarding tidak valid (nama/usia/tinggi/berat di luar batas) | Tombol lanjut nonaktif |
| Scan makanan dengan mode Otomatis | Foto diambil setelah hitung mundur 3 detik, layar analisis tampil |
| Scan dengan mode Manual dan dari galeri | Foto dianalisis seperti mode Otomatis |
| Hasil scan lengkap | Kalori, makro, bahan, sumber data, dan confidence tampil; "Catat Gizi" menyimpan ke riwayat |
| Ubah porsi yang dimakan di layar Hasil | Kalori dan makro berubah proporsional |
| Koreksi bahan dan tambah add-on | Estimasi live muncul; setelah diterapkan, hasil dihitung ulang dan riwayat diperbarui |
| Scan saat backend membalas `ai_rate_limited` | Pesan layanan sibuk, tombol Coba Lagi menghitung mundur |
| Scan tanpa internet | Pesan koneksi, tombol Coba Lagi tersedia |
| Catat rekomendasi menu | Masuk ke catatan hari ini; sisa kalori berkurang |
| Cari produk kemasan dengan nama dan dengan barcode | Daftar produk tampil; produk dapat dicatat |
| Tambah air minum | Jumlah gelas bertambah; tersinkron ke server saat online |
| Hapus catatan di Riwayat | Dialog konfirmasi; catatan hilang dan terhapus di server |
| Gunakan app offline lalu online kembali | Semua catatan, air, dan profil terunggah; catatan makan tidak terduplikasi (air: lihat batasan idempotensi) |
| Ubah profil dari tab Profil / Target | Target harian dihitung ulang dan tampil di Beranda |
| Tombol back di tengah alur scan | Kembali ke beranda tanpa keluar dari aplikasi |
| Upgrade dari versi sebelumnya | Riwayat, profil, dan foto lama tetap tampil |

## Release Plan

1. **Persiapan:** set `BACKEND_BASE_URL` produksi (HTTPS) di `local.properties` (Android) dan `Config.xcconfig` (iOS); naikkan `versionCode` / `versionName`.
2. **Internal testing:** Android lewat Play Console Internal Testing, iOS lewat TestFlight; jalankan seluruh skenario Testing.
3. **Closed testing / beta:** grup pengguna terbatas untuk memvalidasi akurasi scan pada makanan Indonesia.
4. **Rollout bertahap Android:** staged rollout 10% → 50% → 100%; pantau crash rate, ANR, tingkat error scan, dan latensi `Server-Timing` di tiap tahap.
5. **Rilis iOS:** setelah build dan pengujian di perangkat iOS terverifikasi (build iOS belum pernah diverifikasi di Mac).

Catatan: build release saat ini belum memakai minify/R8 (`isMinifyEnabled = false`); pertimbangkan diaktifkan sebelum rilis produksi.

## Related Links

- **GitLab:** repo Calories — tautan belum ditambahkan
- **Sumber pendukung:** `API_CONTRACT.md` backend `tkpi-extractor` (kontrak API v1, daftar endpoint lengkap); TKPI 2020 (Tabel Komposisi Pangan Indonesia) dan USDA FoodData Central untuk bahan pangan; Open Food Facts untuk produk kemasan (data kontribusi pengguna, lisensi ODbL)
- **Figma:** tautan desain belum ditambahkan
