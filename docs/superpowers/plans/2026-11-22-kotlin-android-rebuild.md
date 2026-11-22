# Fintrack Kotlin Android Rebuild Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild Fintrack as a 100% offline-first native Android Kotlin application (APK) at the repository root, replacing the Nuxt web app with 1:1 feature parity.

**Architecture:** Single-module Android app (`com.fintrack.app`) using Jetpack Compose + Material 3, Room (SQLite) with reactive `Flow`, pure Kotlin aggregation/validation/formatting in `domain/`, custom Compose `Canvas` charts (12-month bar chart + category doughnut chart), and manual DI via `AppContainer`.

**Tech Stack:** Kotlin 2.1.20, AGP 8.10.1, Gradle 8.14.3, KSP 2.1.20-1.0.32, Jetpack Compose BOM 2025.05.00, Material 3, Room 2.7.1, Coroutines, JUnit 4. Local JDK: `/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`, Android SDK: `/home/reyfuu/Android/Sdk`.

**Spec:** `docs/superpowers/specs/2026-11-22-kotlin-android-rebuild-design.md`

## Global Constraints

- `applicationId = "com.fintrack.app"`, `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`.
- 100% offline-first Room (SQLite) storage; zero network permissions, zero backend/API dependencies, zero external chart libraries, zero Hilt/Koin.
- Monetary amounts stored as whole Rupiah `Long` (`> 0`); dates stored as plain ISO strings `"YYYY-MM-DD"`.
- Visual style: flat, crisp cards (`8.dp` corner radius, `1.dp` border), tabular numerals (`tnum`), exact Dark and Light color tokens from the spec.
- Preset categories:
  - Income: `Gaji`, `Freelance`, `Investasi`, `Bonus`, `Lainnya`
  - Expense: `Makanan`, `Transportasi`, `Utilitas`, `Hiburan`, `Belanja`, `Kesehatan`, `Lainnya`
- All Gradle commands run with `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2` and `ANDROID_HOME=/home/reyfuu/Android/Sdk`.

## Review Focus

- **Empty database state:** `computeSummary`, `computeWalletSummary`, `computeMonthlySummary`, and `computeCategoryBreakdown` must return zeroed balances / empty lists without division-by-zero (`NaN` percentages) when there are 0 transactions or only income transactions.
- **Large IDR amounts (`Long` overflow / formatting):** Multi-billion Rupiah transactions (e.g., `2_500_000_000L`) must aggregate without `Int` overflow and format cleanly in both full IDR and compact chart axis ticks (`M`/`jt`/`rb`).
- **More than 12 distinct months of data:** `computeMonthlySummary` must take only the 12 most recent months and return them in ascending chronological order (`YYYY-MM`).
- **Invalid / edge-case transaction inputs:** Zero, negative, non-numeric, or overflowing amounts, blank categories, whitespace-only categories, and impossible calendar dates (`2026-02-30`) must be rejected by `TransactionValidator`.
- **Category mismatch when toggling transaction type in edit/create form:** Switching between `INCOME` and `EXPENSE` must clear an incompatible category so users cannot submit an income transaction under an expense-only category (or vice versa).

---

### Task 1: Replace Nuxt Web App with Android Gradle Scaffold

**Files:**
- Delete: `app/`, `server/`, `shared/`, `db/`, `public/`, `nuxt.config.ts`, `package.json`, `package-lock.json`, `tsconfig.json`, `.env`, `.env.example`, `.env.pre-nuxt.bak`, `prd.md`, `.nuxt/`, `.output/`, `.vercel/`, `node_modules/`
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`, `gradlew` (via Gradle 8.14.3 wrapper), `local.properties` (gitignored), `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/drawable/ic_launcher_foreground.xml`, `app/src/main/res/drawable/ic_launcher_background.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- Modify: `.gitignore`

**Interfaces:**
- Produces: Buildable Android Gradle root project (`com.fintrack.app`) with Compose, Room + KSP, and JUnit 4 configured.

- [ ] **Step 1: Remove Nuxt web files while preserving `.git`, `docs/`, and `.gemini/`**

Remove all Nuxt/Node artifacts and source directories listed above so the root is clean for the Android project.

- [ ] **Step 2: Create Gradle build configuration, version catalog, and wrapper**

Create `gradle/libs.versions.toml`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `local.properties` (`sdk.dir=/home/reyfuu/Android/Sdk`), and update `.gitignore` for Android/Gradle (`local.properties`, `.gradle/`, `build/`, `app/build/`, `*.iml`, `.idea/`). Bootstrap `gradlew` and `gradle/wrapper/` using the cached Gradle 8.14.3 distribution.

- [ ] **Step 3: Create `AndroidManifest.xml`, launcher adaptive icon, strings, and base theme resources**

Declare `.FintrackApp` as `android:name` and `.MainActivity` as `MAIN/LAUNCHER` with `Theme.Fintrack` (`Theme.Material3.DayNight.NoActionBar` or `android:Theme.Material.NoActionBar` so Compose draws edge-to-edge cleanly). No internet permission.

- [ ] **Step 4: Verify Gradle configuration**

Run: `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2 ANDROID_HOME=/home/reyfuu/Android/Sdk ./gradlew tasks --group="verification"`
Expected: `BUILD SUCCESSFUL` listing `testDebugUnitTest`.

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "chore: replace Nuxt app with Android Kotlin Gradle scaffold"
```

---

### Task 2: Domain Models, Formatters & Input Validator (TDD)

**Files:**
- Create: `app/src/main/java/com/fintrack/app/domain/Models.kt`
- Create: `app/src/main/java/com/fintrack/app/domain/Formatters.kt`
- Create: `app/src/main/java/com/fintrack/app/domain/TransactionValidator.kt`
- Test: `app/src/test/java/com/fintrack/app/FormattersTest.kt`
- Test: `app/src/test/java/com/fintrack/app/TransactionValidatorTest.kt`

**Interfaces:**
- Produces:
  - `enum class TransactionType(val dbValue: String, val label: String)` (`INCOME("income", "Pemasukan")`, `EXPENSE("expense", "Pengeluaran")`) with `companion object { fun fromDb(value: String): TransactionType }`
  - `enum class Wallet(val dbValue: String, val label: String)` (`CASH("cash", "Cash")`, `DIGITAL("digital", "Digital")`) with `companion object { fun fromDb(value: String): Wallet }`
  - `object Categories { val income: List<String>; val expense: List<String>; fun forType(type: TransactionType): List<String> }`
  - `data class Transaction(val id: Long = 0L, val type: TransactionType, val amount: Long, val category: String, val date: String, val description: String = "", val wallet: Wallet = Wallet.CASH, val createdAt: Long = 0L)`
  - `data class Summary(val totalIncome: Long = 0L, val totalExpense: Long = 0L, val balance: Long = 0L)`
  - `data class WalletSummary(val cash: Summary = Summary(), val digital: Summary = Summary())`
  - `data class MonthlySummary(val month: String, val income: Long, val expense: Long, val balance: Long)`
  - `data class CategoryBreakdown(val name: String, val amount: Long, val percentage: Float)`
  - `data class HistoryFilter(val type: TransactionType? = null, val wallet: Wallet? = null, val category: String? = null, val query: String = "")`
  - `object Formatters { fun formatIdr(amount: Long): String; fun formatCompactIdr(amount: Long): String; fun formatShortDate(isoDate: String): String; fun formatFullDate(isoDate: String): String; fun formatMonthLabel(yearMonth: String): String }`
  - `sealed interface ValidationResult { data class Valid(val amount: Long, val category: String, val date: String, val description: String) : ValidationResult; data class Invalid(val message: String) : ValidationResult }`
  - `object TransactionValidator { fun validate(amountInput: String, category: String, date: String, description: String): ValidationResult }`

- [ ] **Step 1: Write failing tests in `FormattersTest.kt` and `TransactionValidatorTest.kt`**

Cover:
- `Formatters.formatIdr`: `0L` -> `"Rp0"`, `1500000L` -> `"Rp1.500.000"`, `-50000L` -> `"-Rp50.000"`, `2_500_000_000L` -> `"Rp2.500.000.000"`.
- `Formatters.formatCompactIdr`: `0L` -> `"0"`, `500_000L` -> `"500rb"`, `1_500_000L` -> `"1,5jt"`, `2_000_000_000L` -> `"2M"`.
- `Formatters.formatShortDate("2026-10-03")`, `formatFullDate("2026-10-03")`, `formatMonthLabel("2026-10")`, and graceful fallback on malformed date string.
- `TransactionValidator.validate`: rejects empty/zero/negative/non-numeric/overflow amount, blank/whitespace category, invalid date (`"2026-02-30"`, `"not-a-date"`), and accepts valid trimmed inputs.

- [ ] **Step 2: Run unit tests to verify they fail**

Run: `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2 ANDROID_HOME=/home/reyfuu/Android/Sdk ./gradlew testDebugUnitTest`
Expected: FAIL (unresolved symbols).

- [ ] **Step 3: Implement `Models.kt`, `Formatters.kt`, and `TransactionValidator.kt`**

Use `java.time.LocalDate` and `java.time.YearMonth` with Indonesian locale (`Locale("id", "ID")`), and explicit dot-separated grouping for deterministic `formatIdr` formatting across JVM/Android ICU versions.

- [ ] **Step 4: Run unit tests to verify they pass**

Run: `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2 ANDROID_HOME=/home/reyfuu/Android/Sdk ./gradlew testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fintrack/app/domain/ app/src/test/java/com/fintrack/app/
git commit -m "feat(domain): add models, IDR/date formatters, and transaction validator"
```

---

### Task 3: Pure Aggregation & Filtering Engine (TDD)

**Files:**
- Create: `app/src/main/java/com/fintrack/app/domain/FintrackAggregator.kt`
- Test: `app/src/test/java/com/fintrack/app/FintrackAggregatorTest.kt`

**Interfaces:**
- Consumes: `Transaction`, `TransactionType`, `Wallet`, `Summary`, `WalletSummary`, `MonthlySummary`, `CategoryBreakdown`, `HistoryFilter` from Task 2.
- Produces:
  - `object FintrackAggregator`:
    - `fun computeSummary(transactions: List<Transaction>): Summary`
    - `fun computeWalletSummary(transactions: List<Transaction>): WalletSummary`
    - `fun computeMonthlySummary(transactions: List<Transaction>, maxMonths: Int = 12): List<MonthlySummary>`
    - `fun computeCategoryBreakdown(transactions: List<Transaction>): List<CategoryBreakdown>`
    - `fun availableCategories(transactions: List<Transaction>): List<String>`
    - `fun filterTransactions(transactions: List<Transaction>, filter: HistoryFilter): List<Transaction>`

- [ ] **Step 1: Write failing tests in `FintrackAggregatorTest.kt`**

Cover:
- Empty list -> zeroed `Summary`, zeroed `WalletSummary`, empty `monthlySummary`, empty `categoryBreakdown` (no `NaN`).
- Income-only list -> `categoryBreakdown` is empty.
- Multi-billion `Long` sums without overflow.
- Wallet split (`CASH` vs `DIGITAL`) with independent income/expense/balance.
- 14 distinct months -> `computeMonthlySummary` returns exactly the 12 most recent months sorted ascending (`YYYY-MM`).
- Category breakdown sorted descending by amount with percentages summing to `100f`.
- `filterTransactions` combining type, wallet, category, and case-insensitive substring match on description & category.

- [ ] **Step 2: Run unit tests to verify they fail**

Run: `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2 ANDROID_HOME=/home/reyfuu/Android/Sdk ./gradlew testDebugUnitTest`
Expected: FAIL (`Unresolved reference: FintrackAggregator`).

- [ ] **Step 3: Implement `FintrackAggregator.kt`**

Pure stateless functions operating on `List<Transaction>`.

- [ ] **Step 4: Run unit tests to verify they pass**

Run: `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2 ANDROID_HOME=/home/reyfuu/Android/Sdk ./gradlew testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fintrack/app/domain/FintrackAggregator.kt app/src/test/java/com/fintrack/app/FintrackAggregatorTest.kt
git commit -m "feat(domain): add pure FintrackAggregator with unit tests"
```

---

### Task 4: Room Database, Repository, Theme Preferences & AppContainer

**Files:**
- Create: `app/src/main/java/com/fintrack/app/data/TransactionEntity.kt`
- Create: `app/src/main/java/com/fintrack/app/data/TransactionDao.kt`
- Create: `app/src/main/java/com/fintrack/app/data/FintrackDatabase.kt`
- Create: `app/src/main/java/com/fintrack/app/data/TransactionRepository.kt`
- Create: `app/src/main/java/com/fintrack/app/data/ThemePreferences.kt`
- Create: `app/src/main/java/com/fintrack/app/FintrackApp.kt`

**Interfaces:**
- Consumes: `Transaction`, `TransactionType`, `Wallet` from Task 2.
- Produces:
  - `enum class ThemeMode { SYSTEM, DARK, LIGHT }`
  - `interface TransactionStore { fun observeAll(): Flow<List<Transaction>>; suspend fun insert(transaction: Transaction): Long; suspend fun update(transaction: Transaction); suspend fun deleteById(id: Long) }`
  - `class TransactionRepository(private val dao: TransactionDao) : TransactionStore`
  - `class ThemePreferences(context: Context)` with `val themeMode: StateFlow<ThemeMode>` and `fun setThemeMode(mode: ThemeMode)`
  - `class AppContainer(context: Context)` exposing `transactionRepository: TransactionRepository` and `themePreferences: ThemePreferences`
  - `class FintrackApp : Application()` exposing `lateinit var container: AppContainer`

- [ ] **Step 1: Implement Room entity, DAO, and database**

`TransactionEntity` maps to table `"transactions"` with indices on `date`, `type`, and `wallet`. `TransactionDao` provides `observeAll()` ordered by `date DESC, id DESC`, `insert`, `update`, and `deleteById`.

- [ ] **Step 2: Implement `TransactionRepository`, `ThemePreferences`, and `FintrackApp`**

Define `TransactionStore` interface (so `FintrackViewModel` can be unit-tested cleanly with an in-memory fake) and wire `AppContainer` in `FintrackApp.onCreate()`.

- [ ] **Step 3: Verify KSP + Room compilation**

Run: `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2 ANDROID_HOME=/home/reyfuu/Android/Sdk ./gradlew compileDebugKotlin`
Expected: `BUILD SUCCESSFUL` (Room KSP generates `FintrackDatabase_Impl` and `TransactionDao_Impl` with zero errors).

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/fintrack/app/data/ app/src/main/java/com/fintrack/app/FintrackApp.kt
git commit -m "feat(data): add Room database, repository, theme preferences, and AppContainer"
```

---

### Task 5: Theme Design System & ViewModel (TDD)

**Files:**
- Create: `app/src/main/java/com/fintrack/app/ui/theme/FintrackColors.kt`
- Create: `app/src/main/java/com/fintrack/app/ui/theme/Theme.kt`
- Create: `app/src/main/java/com/fintrack/app/ui/FintrackViewModel.kt`
- Test: `app/src/test/java/com/fintrack/app/FintrackViewModelTest.kt`

**Interfaces:**
- Consumes: `FintrackAggregator`, `TransactionValidator`, `TransactionStore`, `ThemeMode`, `Models` from Tasks 2–4.
- Produces:
  - `LocalFintrackColors` + `FintrackTheme(darkTheme: Boolean, content: @Composable () -> Unit)`
  - `data class FintrackUiState(val transactions: List<Transaction> = emptyList(), val filteredTransactions: List<Transaction> = emptyList(), val summary: Summary = Summary(), val walletSummary: WalletSummary = WalletSummary(), val monthlySummary: List<MonthlySummary> = emptyList(), val categoryBreakdown: List<CategoryBreakdown> = emptyList(), val availableCategories: List<String> = emptyList(), val filter: HistoryFilter = HistoryFilter(), val snackbarMessage: String? = null)`
  - `class FintrackViewModel(private val store: TransactionStore)` with `val uiState: StateFlow<FintrackUiState>`, filter mutators (`setTypeFilter`, `setWalletFilter`, `setCategoryFilter`, `setSearchQuery`, `clearSnackbar`), and CRUD methods (`saveTransaction`, `deleteTransaction`) plus `ViewModelProvider.Factory`.

- [ ] **Step 1: Write failing `FintrackViewModelTest.kt`**

Use an in-memory fake `TransactionStore` and `StandardTestDispatcher` / `UnconfinedTestDispatcher` to verify:
- Inserting a transaction updates `summary`, `walletSummary`, `monthlySummary`, `categoryBreakdown`, and `filteredTransactions`.
- Updating and deleting a transaction updates state reactively.
- Filter changes narrow `filteredTransactions` without mutating `summary`.
- Store exceptions during save/delete populate `snackbarMessage` instead of crashing.

- [ ] **Step 2: Run unit tests to verify they fail**

Run: `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2 ANDROID_HOME=/home/reyfuu/Android/Sdk ./gradlew testDebugUnitTest`
Expected: FAIL.

- [ ] **Step 3: Implement `FintrackColors.kt`, `Theme.kt`, and `FintrackViewModel.kt`**

Copy exact Dark & Light hex tokens from the spec into `FintrackColors.kt`. Map them into Material 3 `darkColorScheme`/`lightColorScheme` and expose `LocalFintrackColors`. Implement `FintrackViewModel` combining `store.observeAll()`, filter state, and snackbar state.

- [ ] **Step 4: Run unit tests to verify they pass**

Run: `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2 ANDROID_HOME=/home/reyfuu/Android/Sdk ./gradlew testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fintrack/app/ui/theme/ app/src/main/java/com/fintrack/app/ui/FintrackViewModel.kt app/src/test/java/com/fintrack/app/FintrackViewModelTest.kt
git commit -m "feat(ui): add Dark/Light theme tokens and FintrackViewModel"
```

---

### Task 6: Custom Canvas Charts & Dashboard Screen

**Files:**
- Create: `app/src/main/java/com/fintrack/app/ui/components/FintrackCard.kt`
- Create: `app/src/main/java/com/fintrack/app/ui/dashboard/MonthlyBarChart.kt`
- Create: `app/src/main/java/com/fintrack/app/ui/dashboard/CategoryDoughnutChart.kt`
- Create: `app/src/main/java/com/fintrack/app/ui/dashboard/DashboardScreen.kt`

**Interfaces:**
- Consumes: `FintrackUiState`, `LocalFintrackColors`, `Formatters`, `MonthlySummary`, `CategoryBreakdown`, `Transaction` from Tasks 2 & 5.
- Produces:
  - `@Composable fun FintrackCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit)`
  - `@Composable fun DashboardScreen(state: FintrackUiState, onAddClick: () -> Unit, modifier: Modifier = Modifier)`

- [ ] **Step 1: Implement `FintrackCard.kt`, `MonthlyBarChart.kt`, and `CategoryDoughnutChart.kt`**

- `FintrackCard`: `8.dp` rounded corners, `1.dp` border (`colors.border`), `colors.surface` background, subtle elevation in light mode.
- `MonthlyBarChart`: Compose `Canvas` rendering horizontal gridlines, compact Y-axis labels, paired rounded bars (`income` + `expense`), X-axis month labels, legend, and tap gesture (`detectTapGestures`) showing an inline tooltip banner for the selected month's exact income/expense IDR.
- `CategoryDoughnutChart`: Compose `Canvas` rendering a 70% cutout ring using `colors.categoryPalette` (`cat1..cat8`) + legend items with color dots.

- [ ] **Step 2: Implement `DashboardScreen.kt`**

`LazyColumn` containing:
1. Quick action button (`Tambah Transaksi`)
2. 2 Wallet cards (`Dompet Biasa` / `Cash`, `Dompet Digital` / `E-Wallet`) with balance, Masuk, Keluar
3. 3 KPI cards (`Total Saldo`, `Total Pemasukan`, `Total Pengeluaran`)
4. `Laporan Bulanan` card with `MonthlyBarChart` + empty state (`Belum ada data bulanan.`)
5. `Distribusi Kategori` card with `CategoryDoughnutChart` + empty state (`Belum ada data pengeluaran.`)
6. `Rincian Pengeluaran` card with category progress bars (`amount` + `pct%`)
7. `Aktivitas Terkini` card showing up to 7 latest transactions + total badge + empty state (`Belum ada aktivitas tercatat.`)

- [ ] **Step 3: Verify compilation**

Run: `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2 ANDROID_HOME=/home/reyfuu/Android/Sdk ./gradlew compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/fintrack/app/ui/components/ app/src/main/java/com/fintrack/app/ui/dashboard/
git commit -m "feat(ui): add DashboardScreen and custom Canvas bar/doughnut charts"
```

---

### Task 7: History Screen, Transaction Sheet, Main Shell & APK Verification

**Files:**
- Create: `app/src/main/java/com/fintrack/app/ui/history/HistoryScreen.kt`
- Create: `app/src/main/java/com/fintrack/app/ui/form/TransactionSheet.kt`
- Create: `app/src/main/java/com/fintrack/app/ui/FintrackScreen.kt`
- Create: `app/src/main/java/com/fintrack/app/MainActivity.kt`
- Modify: `README.md`

**Interfaces:**
- Consumes: `FintrackViewModel`, `FintrackUiState`, `DashboardScreen`, `FintrackCard`, `ThemePreferences`, `TransactionValidator`, `Categories`, `Formatters` from Tasks 2–6.
- Produces: Complete runnable Android app and installable debug APK at `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 1: Implement `HistoryScreen.kt`**

`LazyColumn` with:
- Header (`Semua Transaksi` + total badge)
- Search input (`Cari transaksi…`)
- Type filter chips (`Semua`, `Pemasukan`, `Pengeluaran`)
- Wallet filter chips (`Semua`, `Cash`, `Digital`)
- Category dropdown (`Semua Kategori` + `state.availableCategories`)
- Transaction rows showing indicator dot, description/fallback `—`, category chip, wallet badge (`Cash`/`Digital`), formatted date, signed IDR amount, and visible Edit / Delete icon buttons.
- Empty state (`Tidak ada catatan yang ditemukan.`).

- [ ] **Step 2: Implement `TransactionSheet.kt`**

`ModalBottomSheet` supporting both Create (`editData == null`) and Edit (`editData != null`):
- Segmented toggle for Type (`Pemasukan` / `Pengeluaran`) — switching type clears `category` if not in `Categories.forType(newType)`.
- Segmented toggle for Wallet (`Cash` / `Digital`).
- Numeric amount input (`Rp` prefix, digits only).
- Category selector dropdown (`Categories.forType(type)`).
- Date field opening Material 3 `DatePickerDialog` (default `LocalDate.now()`, stored as `YYYY-MM-DD`).
- Optional note input (`Catatan`).
- Inline error banner from `TransactionValidator.validate(...)`.
- Submit button (`Simpan Pemasukan` / `Simpan Pengeluaran` / `Simpan Perubahan`).

- [ ] **Step 3: Implement `FintrackScreen.kt`, `MainActivity.kt`, and update `README.md`**

- `FintrackScreen`: `Scaffold` with TopAppBar (title + Dark/Light toggle button), 2-tab `NavigationBar` (`Dashboard`, `Riwayat`), `FloatingActionButton` (`+`), `SnackbarHost`, `TransactionSheet` modal state, and Delete confirmation `AlertDialog` (`Hapus permanen catatan transaksi ini?`).
- `MainActivity`: Edge-to-edge `ComponentActivity` reading `themeMode` from `ThemePreferences`, resolving `darkTheme`, syncing system bar appearance, and hosting `FintrackTheme` + `FintrackScreen`.
- `README.md`: Rewrite concisely for the Kotlin Android APK project (features, build commands, APK output path).

- [ ] **Step 4: Run full unit test suite and build debug APK**

Run: `JAVA_HOME=/home/reyfuu/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2 ANDROID_HOME=/home/reyfuu/Android/Sdk ./gradlew testDebugUnitTest assembleDebug && ls -lh app/build/outputs/apk/debug/app-debug.apk`
Expected: `BUILD SUCCESSFUL`, all unit tests pass, and `app/build/outputs/apk/debug/app-debug.apk` exists and is non-empty.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fintrack/app/ README.md
git commit -m "feat(app): add HistoryScreen, TransactionSheet, MainActivity, and APK docs"
```
