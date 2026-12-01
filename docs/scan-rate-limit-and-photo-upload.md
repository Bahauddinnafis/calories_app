# Dokumentasi Fitur: Penanganan Rate Limit AI & Optimasi Upload Foto Scan

Aplikasi Calories (Android & iOS, KMP) · 30 November 2026 · Bahauddinnafis

## Overview

Aplikasi kini menangani error baru `ai_rate_limited` (HTTP 503) dari backend dan mengecilkan foto scan ke maksimal 1024 px sebelum upload. Format request dan response sukses `POST /api/v1/scans` tidak berubah.

- **Penanganan rate limit AI:** saat Gemini terkena limit, pengguna melihat pesan bahwa layanan sedang sibuk. Tombol "Coba Lagi" dikunci dengan hitung mundur sesuai header `Retry-After`. Aplikasi tidak mengulang request secara otomatis.
- **Optimasi upload foto:** sisi terpanjang foto diturunkan dari 1536 px ke 1024 px (JPEG kualitas 85) di Android dan iOS, sesuai ukuran yang dipakai backend untuk analisis AI.
- **Pesan error dari backend:** untuk error scan lain, aplikasi menampilkan pesan Indonesia dari error envelope backend dan mengikuti flag `retryable`.

## Business Requirement

- Pengguna mendapat pesan yang jelas saat layanan AI sedang sibuk, bukan pesan gangguan umum.
- Aplikasi tidak membanjiri backend dengan request ulang saat kuota AI habis; pengguna menunggu sesuai `Retry-After` atau mencoba lagi secara manual.
- Waktu upload scan dan pemakaian data seluler berkurang, tanpa menurunkan kualitas pengenalan makanan.
- Pesan error yang tampil konsisten dengan backend (teks Indonesia dari server), sehingga tim tidak perlu merilis aplikasi untuk mengubah wording error.

## User Flow

```
User buka scanner
↓
User ambil / pilih foto
↓
Foto di-resize ≤ 1024 px (JPEG 85)
↓
Upload ke POST /api/v1/scans
↓
Respons 2xx?
├── Ya → Tampilkan hasil scan
└── Tidak → ai_rate_limited?
    ├── Ya → Pesan "Layanan analisis sedang sibuk"
    │        ↓
    │        Tombol "Coba Lagi (N)" menghitung mundur sesuai Retry-After
    │        ↓
    │        User tap "Coba Lagi" → kirim ulang 1x ke /scans
    └── Error lain → Pesan dari backend
             ↓
             Jika retryable → User tap "Coba Lagi" → kirim ulang 1x ke /scans
             Jika tidak     → Hanya "Kembali ke Beranda"
```

Request hanya dikirim ulang saat pengguna menekan "Coba Lagi"; di setiap layar error pengguna juga bisa memilih "Kembali ke Beranda".

## Technical Solution

Perubahan mengikuti arsitektur MVVM + Repository yang sudah ada di modul KMP `composeApp`; logika error ada di `commonMain`, sehingga Android dan iOS berperilaku sama.

```
JpegEncoder (Android & iOS)          → resize ≤ 1024 px, JPEG 85
↓ ByteArray JPEG
UI (ScanFlow / ErrorContent)         → pesan error + tombol "Coba Lagi (N)" dengan hitung mundur
↓ scanFood / retryScan
ScanViewModel                        → ScanUiState.Error(message, canRetry, retryAfterSeconds), tanpa auto-retry
↓ scan(jpeg)
FoodAnalysisRepositoryImpl           → baca ApiErrorEnvelopeDto + header Retry-After,
                                       hasilkan ScanRequestException (code, retryable, retryAfterSeconds)
↓ HTTP
CaloriesApi (Ktor)                   → POST /api/v1/scans; bisa membalas 503 ai_rate_limited + Retry-After
```

| File | Perubahan |
| --- | --- |
| `domain/model/ScanRequestException.kt` | Baru: exception berisi `code`, `retryable`, `retryAfterSeconds` |
| `data/repository/FoodAnalysisRepositoryImpl.kt` | Parsing error envelope dan `Retry-After`; pesan khusus `ai_rate_limited`; pesan backend untuk error lain |
| `ui/scan/ScanViewModel.kt` | `ScanUiState.Error` membawa `retryAfterSeconds`; `canRetry` mengikuti `retryable` |
| `ui/scan/ScanFlow.kt` | Tombol "Coba Lagi (N)" nonaktif selama hitung mundur |
| `ui/platform/JpegEncoder.kt` (Android), `JpegEncoder.ios.kt` | `MAX_DIMENSION` 1536 → 1024 |
| `ui/platform/Camera.android.kt` | `GALLERY_MIN_DIMENSION` 1536 → 1024 untuk decode foto galeri |

## API / Dependency

Tidak ada library baru. Perubahan memakai dependency yang sudah ada di proyek KMP.

| Item | Jenis | Pemakaian |
| --- | --- | --- |
| `POST /api/v1/scans` | Backend API | Upload foto scan (multipart, field `image`); request & response sukses tidak berubah |
| Error envelope `{error: {code, message, retryable}}` | Kontrak backend | Dibaca untuk semua respons non-2xx; parsing lewat `ApiErrorEnvelopeDto` yang sudah ada |
| `503 ai_rate_limited` | Kode error baru | Gemini terkena rate limit saat mengenali gambar |
| Header `Retry-After` | HTTP header | Lama tunggu dalam detik; dibatasi maksimal 300 detik, format tanggal HTTP diabaikan |
| Ktor Client | Library (existing) | HTTP request dan pembacaan header |
| kotlinx.serialization | Library (existing) | Parsing error envelope |
| `Bitmap` (Android), `UIGraphicsImageRenderer` (iOS) | Platform API | Resize foto ke maksimal 1024 px sebelum kompres JPEG |
| Kermit | Library (existing) | Log `[NETWORK_ERROR]` dengan kode error dan `Retry-After`, serta `[PHOTO_PREPARATION]` untuk ukuran foto |

## Edge Cases

| Kondisi | Perilaku aplikasi |
| --- | --- |
| 503 `ai_rate_limited` dengan `Retry-After: 30` | Pesan "Coba lagi dalam 30 detik"; tombol "Coba Lagi (30)" nonaktif sampai hitungan habis |
| 503 `ai_rate_limited` tanpa `Retry-After` | Pesan "Tunggu sebentar, lalu coba lagi"; tombol langsung aktif, retry manual |
| `Retry-After` berformat tanggal HTTP atau tidak valid | Header diabaikan; perilaku sama seperti tanpa header |
| `Retry-After` sangat besar (mis. 3600) | Dibatasi menjadi 300 detik agar pengguna tidak terkunci terlalu lama |
| Backend mengirim `retryable: false` | Tombol "Coba Lagi" disembunyikan; hanya "Kembali ke Beranda" |
| Body error kosong atau bukan JSON | Pesan fallback per status HTTP (perilaku lama); retry diizinkan |
| Error 422 di layar koreksi | Pesan dari backend tampil, menggantikan teks lama "Data belum lengkap…" |
| Layar dibuat ulang (rotasi) saat hitung mundur | Hitung mundur mulai lagi dari nilai awal (keterbatasan yang diketahui) |
| Pengguna kembali ke beranda saat hitung mundur | Tidak ada request yang dikirim; state error dibuang |
| Scan `partial` karena estimasi nutrisi terkena limit | Tetap respons sukses; tampil sebagai Warning seperti sebelumnya, tanpa perubahan |
| Foto lebih kecil dari 1024 px | Tidak di-upscale; dikirim dengan ukuran aslinya |

## Testing

Build `:androidApp:assembleDebug` dan unit test `:composeApp:allTests` lulus. Skenario di bawah perlu dijalankan manual di perangkat Android dan iOS (iOS belum diverifikasi di Mac).

| Scenario | Expected |
| --- | --- |
| Scan foto makanan normal | Hasil scan tampil seperti sebelumnya |
| Backend 503 `ai_rate_limited` + `Retry-After: 30` | Pesan "Layanan analisis sedang sibuk. Coba lagi dalam 30 detik."; tombol "Coba Lagi (N)" menghitung mundur lalu aktif |
| Backend 503 `ai_rate_limited` tanpa `Retry-After` | Pesan "Tunggu sebentar, lalu coba lagi"; tombol "Coba Lagi" langsung aktif |
| Tunggu hitung mundur habis, tap "Coba Lagi" | Foto yang sama dikirim ulang satu kali |
| Tidak tap apa pun setelah error | Tidak ada request otomatis (cek log `[NETWORK_SCAN]`) |
| Error dengan `retryable: false` (mis. 422 `no_food_detected`) | Pesan backend tampil; hanya tombol "Kembali ke Beranda" |
| Error tanpa body JSON (mis. 502 dari proxy) | Pesan fallback "Layanan sedang mengalami gangguan…"; retry diizinkan |
| Koneksi internet mati | Pesan "Tidak dapat terhubung…" seperti sebelumnya |
| Ambil foto dari kamera | Log `[PHOTO_PREPARATION]` menunjukkan sisi terpanjang ≤ 1024 px |
| Pilih foto besar dari galeri | Foto dikecilkan ke ≤ 1024 px; ukuran upload lebih kecil dari versi sebelumnya |
| Bandingkan hasil 10–20 scan makanan nyata (1536 vs 1024 px) | Nama makanan dan bahan yang dikenali setara; tidak ada penurunan kualitas yang berarti |

## Release Plan

Perubahan ini aman dirilis kapan saja: backend sudah aktif dan versi aplikasi lama tetap berfungsi dengan pesan error umum.

1. **Internal testing:** distribusi build ke tim QA (Play Console internal testing / TestFlight) dan jalankan skenario Testing.
2. **Validasi kualitas 1024 px:** bandingkan hasil pengenalan sebelum dan sesudah pada sampel makanan nyata. Bila turun, kembalikan konstanta `MAX_DIMENSION` ke 1536 tanpa perubahan lain.
3. **Rollout bertahap Android:** Play Console staged rollout 10% → 50% → 100%, pantau crash rate dan log error scan di tiap tahap.
4. **iOS:** rilis setelah build dan skenario diverifikasi di Mac.

Rollback: tidak ada perubahan skema data lokal atau API, jadi rollback cukup dengan menghentikan rollout atau merilis versi sebelumnya.

## Related Links

- **GitLab:** branch `feature/revamp-ui` (repo Calories) — tautan merge request belum ditambahkan
- **Sumber pendukung:** `API_CONTRACT.md` backend `tkpi-extractor`, bagian "Error envelope" dan "Scan performance and Real-Time Scan"
- **Figma:** belum ada desain khusus; layar error memakai komponen `ErrorContent` yang sudah ada
