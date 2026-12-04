# Workout API Contract v1 (final dari mobile)

## 0. Status mobile

- Fitur workout di Android sudah selesai secara **offline**: tracking langkah + GPS, foreground service, perhitungan kalori, penyimpanan lokal, dan UI.
- Yang belum ada hanya **sync ke server**. Sesi yang sudah tercatat di HP akan otomatis ter-upload begitu endpoint tersedia, karena tiap sesi punya `client_id`.
- Backend bisa mulai dari prioritas P0 (bagian 9).

## 1. Prinsip

- **Hybrid.** Mobile merekam sensor dan menghitung kalori saat Stop. Backend menyimpan, memvalidasi, dan menghitung estimasi pembanding. **Di MVP, angka kalori yang tampil adalah angka dari mobile.**
- **Satu sesi = satu upload** setelah Stop. Tidak ada data live, dan rute GPS tidak dikirim.
- **Kalori workout tidak menambah target kalori harian.** `activity_level` sudah termasuk di TDEE.
- Konvensi: `snake_case`, timestamp epoch **millis**, error envelope `{ "error": { "code", "message", "retryable" } }`.

## 2. Rumus `met_v1` (wajib identik di mobile dan backend)

```
active_kcal = (MET − 1) × weight_kg × active_duration_s / 3600
```

Pembulatan hanya di akhir: `active_kcal` 1 desimal (half-up), `met_used` 3 desimal.

**Pemilihan MET:**

| Kondisi | MET |
|---|---|
| `speed_formula = walking` **dan** sumber jarak `gps` | `(0.1 × v + 3.5) / 3.5` |
| `speed_formula = running` **dan** sumber jarak `gps` | `(0.2 × v + 3.5) / 3.5` |
| Selain itu | `met` dari katalog |

- `v` (m/menit) = `distance_m / (gps_covered_s / 60)`. Kecepatan dihitung dari waktu yang tercakup GPS, bukan dari total durasi aktif.
- `v` di atas batas atas `valid_speed_kmh` dibatasi ke batas atas (flag `speed_out_of_range`).
- `v` di bawah batas bawah dipakai apa adanya, tanpa dinaikkan (flag `speed_below_range`).
- `v = 0` menghasilkan MET 1.0 dan kalori 0 (flag `no_movement_detected`).
- Sumber jarak `gps` hanya sah jika `gps_covered_s ≥ 0.8 × active_duration_s`.

## 3. Katalog `GET /api/v1/workout-types` (P1)

Nilai MET sudah **diverifikasi mobile** terhadap *2024 Adult Compendium of Physical Activities* (Herrmann dkk., J Sport Health Sci 2024, pacompendium.com). Mobile memakai katalog ini sebagai data bawaan dengan `version: "compendium-2024.1"`.

| key | nama | tracking | speed_formula | MET | valid_speed_kmh | speed_limit_kmh | kode Compendium |
|---|---|---|---|---|---|---|---|
| walking | Jalan Kaki | steps_gps | walking | 3.8 | 3–8 | 12 | 17190 |
| brisk_walking | Jalan Cepat | steps_gps | walking | 4.8 | 3–8 | 12 | 17200 |
| jogging | Jogging | steps_gps | running | 7.5 | 6–12 | 20 | 12020 |
| running | Lari | steps_gps | running | 9.3 | 8–24 | 30 | 12050 |
| cycling | Bersepeda | gps | – | 7.0 | – | 60 | 01014 |
| treadmill | Treadmill | steps | – | 3.8 | – | – | 17355 |
| yoga | Yoga | timed | – | 2.3 | – | – | 02150 |
| hiit | HIIT | timed | – | 7.0 | – | – | 02210 |
| weight_training | Angkat Beban | timed | – | 3.5 | – | – | 02054 |
| aerobics | Senam Aerobik | timed | – | 7.3 | – | – | 02000 |
| swimming | Renang | timed | – | 6.0 | – | – | 18310 |
| badminton | Bulu Tangkis | timed | – | 5.5 | – | – | 15030 |
| futsal | Futsal | timed | – | 7.8 | – | – | 15195 |
| soccer | Sepak Bola | timed | – | 7.0 | – | – | 15610 |

Format respons (sama dengan file katalog di mobile, `composeApp/src/commonMain/composeResources/files/workout_catalog.json`):

```json
{
  "version": "compendium-2024.1",
  "items": [
    {
      "key": "walking",
      "name": "Jalan Kaki",
      "tracking": "steps_gps",
      "speed_formula": "walking",
      "met": 3.8,
      "valid_speed_kmh": { "min": 3.0, "max": 8.0 },
      "speed_limit_kmh": 12.0,
      "compendium_code": "17190"
    }
  ]
}
```

- `key` tidak boleh diganti.
- `tracking` bernilai `steps_gps`, `gps`, `steps`, atau `timed`.
- `speed_formula` bernilai `walking`, `running`, atau `none` (boleh dihilangkan).
- Versi katalog dan `calc_version` **tidak boleh diubah setelah dirilis**. Perubahan nilai berarti versi baru, dan backend menyimpan nilai MET per versi.

## 4. Test vector

Berat 70 kg, `active_duration_s` 1800, `gps_covered_s` 1800 kecuali disebut lain.

| # | type | jarak / sumber | MET | active_kcal | flag |
|---|---|---|---|---|---|
| 1 | walking | 2500 m / gps | 3.381 | 83.3 | – |
| 2 | brisk_walking | 3250 m / gps | 4.095 | 108.3 | – |
| 3 | jogging | 4000 m / gps | 8.619 | 266.7 | – |
| 4 | running | 5000 m / gps | 10.524 | 333.3 | – |
| 5 | walking | 4500 m / gps | 4.810 | 133.3 | speed_out_of_range |
| 6 | walking | null / none | 3.8 | 98.0 | – |
| 7 | jogging | 3000 m / estimated | 7.5 | 227.5 | – |
| 8 | yoga | null / none | 2.3 | 45.5 | – |
| 9 | walking | 600 m / gps | 1.571 | 20.0 | speed_below_range |
| 10 | walking | 0 m / gps | 1.000 | 0.0 | no_movement_detected |
| 11 | walking | 2000 m / gps, `gps_covered_s` 1500 | 3.286 | 80.0 | – |
| 12 | walking | 2000 m / gps, `gps_covered_s` 1400 | – | – | ditolak `422 invalid_metric_source` (cakupan < 80%) |

Vector 1–11 sudah lolos sebagai unit test di mobile (`CalorieBurnCalculatorTest`). Mohon dijadikan unit test juga di backend.

## 5. `POST /api/v1/me/workouts` (P0)

Contoh payload (persis seperti yang akan dikirim mobile):

```json
{
  "client_id": "6f1c2b9e-3a7d-4c1e-9b2f-8d0e5a4c7b11",
  "workout_type": "jogging",
  "started_at": 1764660000000,
  "ended_at": 1764662100000,
  "active_duration_s": 1800,
  "paused_duration_s": 300,
  "timezone": "Asia/Jakarta",
  "steps": 5400,
  "distance_m": 4000.0,
  "gps_covered_s": 1800,
  "peak_speed_kmh": 11.4,
  "metric_sources": { "steps": "step_counter", "distance": "gps" },
  "weight_kg": 70.0,
  "met_used": 8.619,
  "active_kcal": 266.7,
  "calc_version": "met_v1",
  "catalog_version": "compendium-2024.1",
  "platform": "android"
}
```

| Field | Aturan |
|---|---|
| Wajib | `client_id`, `workout_type`, `started_at`, `ended_at`, `active_duration_s`, `timezone` (IANA), `weight_kg`, `met_used`, `active_kcal`, `calc_version`, `catalog_version`, `metric_sources` |
| Opsional | `paused_duration_s` (default 0), `platform` |
| Nullable (`null` = tidak diukur, beda dengan `0`) | `steps`, `distance_m`, `gps_covered_s`, `peak_speed_kmh` |
| `metric_sources.steps` | `step_counter` / `pedometer` (iOS): `steps` wajib ada. `none`: `steps` wajib `null` |
| `metric_sources.distance` | `gps`: `distance_m` ≥ 0 dan `gps_covered_s` wajib ada. `estimated`: `distance_m` > 0. `none`: `distance_m` wajib `null` |
| `local_date` | Dihitung backend dari `started_at` dan `timezone` sesi, **bukan** header `X-Timezone` |
| Kecepatan rata-rata dan cadence | Tidak dikirim, dihitung backend dari data mentah |

Respons:

```json
{
  "id": "wk_01J...",
  "client_id": "6f1c2b9e-...",
  "active_kcal": 266.7,
  "kcal_source": "client",
  "server_estimate_kcal": 266.7,
  "calc_version": "met_v1",
  "local_date": "2026-12-02",
  "validation": { "status": "ok", "flags": [] },
  "created_at": 1764662105000
}
```

| Kondisi | Respons |
|---|---|
| `client_id` baru | `201` |
| `client_id` ada, payload identik | `200` + record yang sudah ada |
| `client_id` ada, payload berbeda | `409 idempotency_conflict` |
| `client_id` milik record atau tombstone yang sudah dihapus | `410 workout_deleted` |

Sesi di MVP **tidak bisa diedit** setelah disimpan, hanya bisa dihapus.

## 6. Validasi

**Ditolak dengan `422`** (`retryable: false`):

| Kondisi | `error.code` |
|---|---|
| `ended_at ≤ started_at`, atau `started_at` lebih dari 5 menit di masa depan | `invalid_time_range` |
| Elapsed (`ended_at − started_at`) > 12 jam | `session_too_long` |
| `active_duration_s ≤ 0`, `paused_duration_s < 0` atau > 6 jam, atau `active + paused > elapsed + 5 detik` | `invalid_duration` |
| `workout_type` tidak dikenal | `unknown_workout_type` |
| `weight_kg` di luar 30–300 | `invalid_weight` |
| Metrik negatif, `steps` > 100.000, `distance_m` > 300.000, `peak_speed_kmh` > 150, `active_kcal` di luar 0–10.000, `met_used` di luar 1.0–25.0 | `invalid_metric` |
| `metric_sources` tidak konsisten dengan nilai, atau `gps_covered_s` < 80% / > `active_duration_s + 5` | `invalid_metric_source` |

**Disimpan + diberi flag** (`validation.status = "flagged"`):

| Flag | Kondisi |
|---|---|
| `speed_out_of_range` / `speed_below_range` / `no_movement_detected` | Lihat bagian 2 |
| `peak_speed_exceeds_limit` | `peak_speed_kmh` > `speed_limit_kmh` |
| `cadence_implausible` | `steps / menit aktif` > 250 |
| `kcal_rate_high` | > 1.500 kkal per jam aktif |
| `kcal_mismatch` | Selisih dengan `server_estimate_kcal` > 1.0 kkal **dan** > 2% |
| `met_mismatch` | Selisih `met_used` dengan MET hitungan backend > 0.01 |
| `untracked_time_high` | `elapsed − active − paused` > 30 menit |
| `unsupported_calc_version` / `unknown_catalog_version` | Data tetap disimpan, `server_estimate_kcal = null` |

Prinsipnya: data yang mencurigakan tetap disimpan. Mobile bekerja offline-first, jadi data yang ditolak akan hilang permanen dari server.

## 7. `DELETE /api/v1/me/workouts/{client_id}` (P0)

- **Selalu `204`.** Jika `client_id` belum dikenal, backend membuat **tombstone**. Tidak ada respons `404`.
- Sesi yang sudah dihapus tidak boleh hidup kembali lewat POST susulan.

Usulan implementasi atomik dengan unique constraint `(user_id, client_id)` dan kolom `payload_hash`:

```sql
-- POST
INSERT INTO workouts (...) VALUES (...) ON CONFLICT (user_id, client_id) DO NOTHING RETURNING id;
-- jika tidak ada baris: SELECT deleted_at, payload_hash → 410 / 200 / 409

-- DELETE
INSERT INTO workouts (user_id, client_id, deleted_at) VALUES (..., now())
ON CONFLICT (user_id, client_id) DO UPDATE SET deleted_at = COALESCE(workouts.deleted_at, EXCLUDED.deleted_at);
```

Di sisi mobile, sync berjalan serial dan penghapusan dikirim sebelum upload.

## 8. Endpoint lain

| Endpoint | Prioritas | Isi |
|---|---|---|
| `GET /api/v1/insights/daily` | P1 | Tambah query opsional `burned_kcal` (0–10.000) dan `workout_minutes` (0–1.440), sebagai konteks dari client yang sudah termasuk sesi belum tersinkron. Teks insight memakai kata "perkiraan" |
| `GET /api/v1/me/workouts?from=&to=&limit=&cursor=` | P2 | Pemulihan riwayat setelah instal ulang |
| `GET /api/v1/recommendations/workouts` | P2 | Input: `goal`, `available_minutes`, riwayat 7–14 hari (fallback `activity_level` secara konservatif). Bukan untuk "menebus" kelebihan makan. `estimated_kcal` hanya informasi |

## 9. Prioritas

| Prioritas | Item |
|---|---|
| **P0 (blocker)** | Penyimpanan persisten users/auth + workouts (menggantikan `InMemoryUserRepository`) dan `AUTH_SECRET` yang stabil |
| **P0** | Tabel `workouts`, `POST /me/workouts`, `DELETE /me/workouts/{client_id}`, validasi, unit test vector 1–12 |
| **P1** | `GET /workout-types`, parameter workout di insights |
| **P2** | `GET /me/workouts`, rekomendasi workout |

Usulan kolom tabel `workouts`:

- **Identitas dan waktu:** `id`, `user_id`, `client_id` (unique per user), `workout_type`, `started_at`, `ended_at`, `active_duration_s`, `paused_duration_s`, `timezone`, `local_date`
- **Metrik:** `steps`, `distance_m`, `gps_covered_s`, `peak_speed_kmh`, `metric_sources` (jsonb), `weight_kg`
- **Kalori:** `met_used`, `client_active_kcal`, `active_kcal`, `server_estimate_kcal`, `kcal_source`, `calc_version`, `catalog_version`
- **Validasi dan meta:** `validation_status`, `validation_flags` (jsonb), `payload_hash`, `platform`, `created_at`, `deleted_at`

## 10. Addendum `met_v2` + katalog `compendium-2024.2` (aktif di mobile dan backend)

- Rumus kalori sama dengan v1. MET = interpolasi linier pada `speed_mets` (`[[km/j, MET], ...]`) dengan titik awal implisit (0, 1.0). Di atas titik terakhir, MET ditahan di titik terakhir. `v` di atas `valid_speed_kmh.max` dipotong ke batas atas.
- Sumber `v`: `gps` (cakupan ≥ 80%) → `distance_m × 3.6 / gps_covered_s`; `manual` (khusus treadmill, jarak dari layar treadmill saat Stop) → `distance_m × 3.6 / active_duration_s`, maksimal 25 km/j. Selain itu, atau jika jenis olahraga tidak punya `speed_mets`, dipakai MET katalog.
- `manual` hanya sah untuk `treadmill` dengan `met_v2` dan `compendium-2024.2`; `gps_covered_s` wajib `null`.
- Batas `active_duration_s` > 6 jam dihapus. Yang berlaku: elapsed ≤ 12 jam dan `paused_duration_s` ≤ 6 jam.
- Sesi lama tetap `met_v1` (immutable).

Test vector (70 kg kecuali disebut lain, `active_duration_s` 1800, `gps_covered_s` 1800 kecuali disebut lain):

| # | type | jarak / sumber | MET | active_kcal |
|---|---|---|---|---|
| 1 | walking | 2500 / gps | 3.800 | 98.0 |
| 2 | brisk_walking | 3100 / gps | 4.975 | 139.1 |
| 3 | walking | 1000 / gps | 2.083 | 37.9 |
| 4 | walking, 60 kg | 4500 / gps | 7.750 | 202.5 |
| 5 | jogging | 4000 / gps | 8.344 | 257.1 |
| 6 | running | 5000 / gps | 9.433 | 295.2 |
| 7 | cycling | 7200 / gps | 5.540 | 158.9 |
| 8 | cycling | 15000 / gps | 13.543 | 439.0 |
| 9 | treadmill | 2700 / manual | 4.200 | 112.0 |
| 10 | treadmill | 4350 / manual | 8.714 | 270.0 |
| 11 | walking | 2000 / gps, covered 1500 | 3.640 | 92.4 |
| 12 | treadmill | null / none | 3.800 | 98.0 |

Di mobile, vector ini diuji terhadap file katalog asli (`MetV2VectorsTest`).

## 11. Tiket terpisah: idempotensi water log

Saat ini mobile mengirim `{ "client_id": "<uuid>", "amount_ml": 250, "logged_at": <ms> }` per gelas dan mengirim ulang bila gagal. `WaterLogCreate` di backend belum membaca `client_id`, sehingga retry bisa menggandakan jumlah air.

Usulan: `client_id` opsional, unik per user. Jika `client_id` sudah ada, kembalikan `200` tanpa menambah jumlah. Mobile tidak perlu diubah.
