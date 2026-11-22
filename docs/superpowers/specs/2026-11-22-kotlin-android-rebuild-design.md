# Fintrack Android (Kotlin) Rebuild — Design Spec

**Date:** 2026-11-22  
**Status:** Draft for Review  
**Target Platform:** Android APK (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`)

---

## 1. Purpose & Scope

Rebuild **Fintrack** from a Nuxt 4 + Neon Postgres web app into a **100% offline-first native Android application in Kotlin** so the user can install and use it directly as an APK on their phone without any server, internet connection, or backend maintenance.

### Key Decisions
- **Storage:** 100% local on-device storage using **Room (SQLite)**. No backend API, no authentication, no cloud sync.
- **Repository:** Replace the Nuxt codebase at the root of `/home/reyfuu/fintrack` with the native Android Gradle project. The previous Nuxt web implementation remains preserved in git history.
- **Feature Scope:** 1:1 feature parity with the existing Nuxt app:
  - **Dashboard:** Dual-wallet summary (`Cash` & `Digital`), 3 KPI cards (`Total Saldo`, `Total Pemasukan`, `Total Pengeluaran`), 12-month monthly bar chart, category expense doughnut chart + progress-bar breakdown, and recent activity (7 latest transactions).
  - **Transaction Management:** Create, edit, and delete transactions (`type`, `wallet`, `amount` in IDR, `category`, `date`, optional `description`).
  - **Transaction History:** Multi-criteria filtering by type, wallet, category, plus case-insensitive text search across description and category.
  - **Theme:** Flat, crisp Dark & Light themes matching the existing Fintrack color tokens, persisted locally across restarts.

---

## 2. Architecture & Package Structure

Single-module Android application (`com.fintrack.app`) using **Jetpack Compose + Material 3**, **Room**, **Kotlin Flow / StateFlow**, **Custom Canvas Charts**, and **Manual DI (`AppContainer`)**. No Hilt/Koin and no external chart libraries.

```
fintrack/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── res/
│       │   └── java/com/fintrack/app/
│       │       ├── FintrackApp.kt                  # Application + AppContainer (manual DI)
│       │       ├── MainActivity.kt                 # Single-Activity Compose host
│       │       ├── data/
│       │       │   ├── FintrackDatabase.kt         # Room database (version 1)
│       │       │   ├── TransactionEntity.kt        # Room @Entity("transactions")
│       │       │   ├── TransactionDao.kt           # CRUD + reactive Flow queries
│       │       │   ├── TransactionRepository.kt    # Entity <-> Domain mapping + CRUD
│       │       │   └── ThemePreferences.kt         # SharedPreferences theme storage
│       │       ├── domain/
│       │       │   ├── Models.kt                   # Domain types, enums, category presets
│       │       │   ├── FintrackAggregator.kt       # Pure aggregation & filtering functions
│       │       │   ├── TransactionValidator.kt     # Pure input validation
│       │       │   └── Formatters.kt               # IDR, compact axis, and id-ID date formatting
│       │       └── ui/
│       │           ├── theme/
│       │           │   ├── FintrackColors.kt       # Dark & Light token palettes + CompositionLocal
│       │           │   └── Theme.kt                # FintrackTheme composable
│       │           ├── FintrackViewModel.kt        # Single StateFlow + filter/CRUD intents
│       │           ├── FintrackScreen.kt           # Scaffold: TopBar, BottomNav, FAB, Sheet, Dialog
│       │           ├── dashboard/
│       │           │   ├── DashboardScreen.kt      # Wallet cards, KPIs, charts, breakdown, recent tx
│       │           │   ├── MonthlyBarChart.kt      # Custom Compose Canvas 12-month bar chart
│       │           │   └── CategoryDoughnutChart.kt# Custom Compose Canvas doughnut chart
│       │           ├── history/
│       │           │   └── HistoryScreen.kt        # Search, filters, transaction list, edit/delete
│       │           └── form/
│       │               └── TransactionSheet.kt     # Add / Edit modal bottom sheet
│       └── test/java/com/fintrack/app/
│           ├── FintrackAggregatorTest.kt
│           ├── FormattersTest.kt
│           └── TransactionValidatorTest.kt
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── docs/superpowers/specs/
```

---

## 3. Data Layer

### 3.1 Room Schema (`transactions`)
Mirrors `db/schema.sql` 1:1, adapted for SQLite and exact integer IDR accounting:

| Column | Kotlin Type | SQLite / Constraints | Notes |
|---|---|---|---|
| `id` | `Long` | `PRIMARY KEY AUTOINCREMENT` | Unique transaction ID |
| `type` | `String` | `NOT NULL` | `"income"` or `"expense"` |
| `amount` | `Long` | `NOT NULL` | Whole Rupiah (`> 0`), avoids floating-point rounding errors |
| `category` | `String` | `NOT NULL` | Non-empty category name |
| `date` | `String` | `NOT NULL` | Plain ISO calendar date `"YYYY-MM-DD"` (no timezone drift) |
| `description` | `String` | `NOT NULL DEFAULT ''` | Optional user note |
| `wallet` | `String` | `NOT NULL DEFAULT 'cash'` | `"cash"` or `"digital"` |
| `created_at` | `Long` | `NOT NULL` | Creation epoch millis (`System.currentTimeMillis()`) |

**Indices:** `date` (for descending chronological sort), `type`, `wallet`.

### 3.2 Reactive Data Flow
- `TransactionDao.observeAll(): Flow<List<TransactionEntity>>` queries `SELECT * FROM transactions ORDER BY date DESC, id DESC`.
- `TransactionRepository` maps entities to domain `Transaction` objects and exposes suspend functions `insert`, `update`, and `deleteById`.
- `FintrackAggregator` is a pure Kotlin object (zero Android dependencies) that derives from the transaction list:
  - `computeSummary(transactions)`: `Summary(totalIncome, totalExpense, balance)`
  - `computeWalletSummary(transactions)`: `WalletSummary(cash, digital)`
  - `computeMonthlySummary(transactions, maxMonths = 12)`: groups by `date.take(7)` (`YYYY-MM`), takes the latest 12 months that have data, and returns them in **ascending chronological order** for the bar chart.
  - `computeCategoryBreakdown(transactions)`: filters `expense` transactions, sums by category, sorts descending by amount, and calculates percentage (`0f..100f`).
  - `filterTransactions(transactions, filter)`: applies type filter, wallet filter, category filter, and case-insensitive substring search against `category` and `description`.
- `FintrackViewModel` combines `repository.observeAll()` with `MutableStateFlow<HistoryFilter>` into a single `StateFlow<FintrackUiState>`. Any insert/update/delete automatically updates Dashboard, Wallet balances, Charts, and History.

### 3.3 Theme Persistence
- `ThemePreferences` wraps `SharedPreferences` (`fintrack_prefs`, key `theme_mode`) storing `ThemeMode`: `SYSTEM` (default), `DARK`, or `LIGHT`.
- Clicking the TopAppBar theme toggle resolves the current effective theme and explicitly switches to the opposite (`DARK` <-> `LIGHT`) and saves it.

---

## 4. UI, Navigation & Visual System

### 4.1 Design Tokens (1:1 from `app/assets/css/main.css`)
- **Card Style:** Flat surface (`1.dp` border with `border` token, `8.dp` corner radius, generous inner padding). In Light mode, cards add subtle `1.dp` tonal/shadow separation.
- **Typography:** Clean sans-serif with `fontFeatureSettings = "tnum"` on all currency figures for aligned columns.
- **Color Tokens (`FintrackColors`):**

| Token | Dark | Light |
|---|---|---|
| `bg` | `#090A0F` | `#F5F6F8` |
| `surface` | `#11131C` | `#FFFFFF` |
| `elevated` | `#171A26` | `#F1F3F6` |
| `border` | `#222533` | `#E2E5EC` |
| `fg` | `#F3F4F6` | `#111827` |
| `muted` | `#9CA3AF` | `#586072` |
| `subtle` | `#6B7280` | `#868E9E` |
| `brand` | `#6366F1` | `#4F46E5` |
| `income` | `#10B981` | `#047857` |
| `expense` | `#F43F5E` | `#BE123C` |
| `cash` | `#F59E0B` | `#B45309` |
| `digital` | `#06B6D4` | `#0E7490` |
| `cat1..cat8` | `#6366F1`, `#10B981`, `#F59E0B`, `#F43F5E`, `#06B6D4`, `#8B5CF6`, `#EC4899`, `#14B8A6` | `#4F46E5`, `#047857`, `#B45309`, `#BE123C`, `#0E7490`, `#6D28D9`, `#BE185D`, `#0F766E` |

### 4.2 Navigation & Screens
- **TopAppBar:** Displays `"Fintrack"` + active tab subtitle (`Dashboard` / `Riwayat`) and the Dark/Light theme toggle icon button.
- **Bottom Navigation Bar (2 tabs):**
  1. **Dashboard** (`LazyColumn`):
     - **Wallet Cards:** `Dompet Biasa` (`Cash / Tunai`, amber accent) and `Dompet Digital` (`E-Wallet / QRIS`, cyan accent) showing balance, total Masuk, and total Keluar.
     - **KPI Row:** `Total Saldo`, `Total Pemasukan`, `Total Pengeluaran`.
     - **Laporan Bulanan (Custom Canvas Bar Chart):** Paired bars (income vs expense) for up to 12 months, horizontal gridlines, compact Y-axis ticks (`jt`/`rb`), abbreviated month labels on X-axis, and tap-to-inspect tooltip showing exact IDR figures for the tapped month.
     - **Distribusi Kategori (Custom Canvas Doughnut Chart):** 70% cutout ring using `cat1..cat8` palette with legend.
     - **Rincian Pengeluaran:** Sorted category list with amount, percentage, and horizontal progress bar.
     - **Aktivitas Terkini:** Up to 7 latest transactions with empty state when none exist.
  2. **Riwayat** (`LazyColumn`):
     - **Search Bar:** Live text filter (`Cari transaksi…`) with clear button.
     - **Filter Row:** Segmented/chip filters for Type (`Semua`, `Pemasukan`, `Pengeluaran`), Wallet (`Semua`, `Cash`, `Digital`), and Category dropdown (`Semua Kategori` + distinct categories present in data).
     - **Transaction List:** Each row shows type indicator dot, description (or `—`), category chip, wallet badge (`Cash`/`Digital`), formatted date (`id-ID`), signed IDR amount, and visible **Edit** & **Delete** icon buttons. Deleting opens an `AlertDialog` confirmation (`Hapus permanen catatan transaksi ini?`).
- **Floating Action Button (`+`):** Opens `TransactionSheet` in Create mode.

### 4.3 Transaction Form (`TransactionSheet`) & Validation
- ModalBottomSheet used for both **Transaksi Baru** and **Edit Transaksi**.
- Fields:
  - **Tipe Transaksi:** Segmented toggle (`Pemasukan` / `Pengeluaran`). Changing type clears `category` if it does not belong to the new type's category list.
  - **Dompet:** Segmented toggle (`Cash` / `Digital`).
  - **Jumlah:** Numeric-only input with `Rp` prefix (whole Rupiah `> 0`).
  - **Kategori:** Dropdown / chip selector backed by exact preset lists:
    - Income: `Gaji`, `Freelance`, `Investasi`, `Bonus`, `Lainnya`
    - Expense: `Makanan`, `Transportasi`, `Utilitas`, `Hiburan`, `Belanja`, `Kesehatan`, `Lainnya`
  - **Tanggal:** Defaults to today (`LocalDate.now()`), opens Material 3 `DatePickerDialog`, stored as `YYYY-MM-DD`.
  - **Catatan:** Optional single-line text input.
- **Validation (`TransactionValidator`):**
  - Amount must parse to a positive `Long > 0`.
  - Category must be non-blank.
  - Date must match valid `YYYY-MM-DD` (`LocalDate.parse`).
  - Inline error message shown inside the sheet on validation failure; unexpected DB exceptions are caught in `FintrackViewModel` and surfaced via `Snackbar`.

---

## 5. Build, Toolchain & Testing

### 5.1 Gradle & Android Configuration
- **Build System:** Gradle Kotlin DSL (`build.gradle.kts`) with version catalog (`gradle/libs.versions.toml`) and checked-in Gradle wrapper.
- **SDK:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`.
- **Dependencies:** Compose BOM, Material 3, Material Icons Extended, Activity Compose, Lifecycle Runtime/ViewModel Compose, Room (`runtime`, `ktx`, `ksp` compiler), Kotlin Coroutines, JUnit 4 for unit tests.
- **Local Toolchain Requirement:** Local machine has `/home/reyfuu/Android/Sdk` (`platforms/android-36`, `build-tools/35.0.0..37.0.0`) but currently only JRE 25 (no `javac`). Implementation will ensure a compatible JDK (JDK 17 or JDK 21) is available for Gradle before running verification builds.

### 5.2 Verification & Testing
1. **Unit Tests (`./gradlew testDebugUnitTest`):**
   - `FintrackAggregatorTest`: summary math, wallet split, 12-month grouping/ordering, category breakdown percentages & empty states, multi-filter + search behavior.
   - `FormattersTest`: Indonesian Rupiah formatting (`Rp...`), compact chart axis ticks (`rb`/`jt`), and `YYYY-MM-DD` to `id-ID` display dates.
   - `TransactionValidatorTest`: invalid/zero/negative amounts, blank category, invalid date format, and valid payloads.
2. **APK Build (`./gradlew assembleDebug`):**
   - Must compile cleanly and output an installable APK at `app/build/outputs/apk/debug/app-debug.apk`.
