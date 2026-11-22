# Fintrack (Android Kotlin)

Aplikasi manajemen keuangan pribadi offline-first untuk Android: mencatat, memantau, dan menganalisis pemasukan serta pengeluaran dalam Rupiah dengan dua dompet (`Cash` dan `Digital`).

## Fitur

- **100% Offline (Room / SQLite)** — seluruh data tersimpan lokal di perangkat tanpa server atau internet.
- **Dashboard Overview** — saldo per dompet (`Cash` & `Digital`), KPI (Total Saldo, Pemasukan, Pengeluaran), grafik batang bulanan (12 bulan terakhir, bisa di-tap untuk detail), doughnut chart + rincian pengeluaran per kategori, dan 7 aktivitas terkini.
- **Tambah / Edit / Hapus Transaksi** — modal bottom sheet untuk tipe, dompet, jumlah (IDR), kategori, date picker, dan catatan opsional.
- **Riwayat Transaksi** — filter tipe, dompet, kategori, serta pencarian teks real-time.
- **Tema Gelap & Terang** — mengikuti sistem secara default dan dapat diubah lewat tombol di topbar (tersimpan lokal).

## Tech Stack

| Layer | Teknologi |
|---|---|
| Bahasa | Kotlin 2.1 |
| UI | Jetpack Compose + Material 3 |
| Grafik | Custom Compose `Canvas` (Bar Chart & Doughnut Chart) |
| Database | Room (SQLite) + KSP + Kotlin Flow |
| Min / Target SDK | Android 8.0 (`minSdk 26`) / Android 16 (`targetSdk 36`) |

## Build APK & Test

Prasyarat: **JDK 17** dan **Android SDK 36** (`local.properties` berisi `sdk.dir=/path/to/Android/Sdk`).

```bash
# Menjalankan unit test
./gradlew testDebugUnitTest

# Build APK debug
./gradlew assembleDebug
```

Hasil APK tersedia di:
`app/build/outputs/apk/debug/app-debug.apk`
