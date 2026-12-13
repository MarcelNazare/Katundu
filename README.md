# Katundu — Shop Stock, Sales & Personal Finance Manager

![Snapshot](public/snapshot/image.jpeg)

**Katundu** is a local-first Android application combining an offline **Shop Inventory, POS & Digital Receipt/Invoice** workspace with a **Personal Finance & 50/30/20 Budgeting** workspace (complete with optional Google-authenticated Firebase Cloud Sync).

Built with **Kotlin**, **Jetpack Compose**, and **Material Design 3 (M3)**, Katundu uses exact integer-based cent arithmetic to eliminate floating-point rounding errors, zero-permission local file/PDF exports, reactive analytics, and unit + Robolectric test coverage.

---

## Core Features & Modules

### 1. Shop & Inventory Management
- **SKU Catalog**: Track item names, SKUs, categories, quantities, reorder thresholds, cost prices, and selling prices.
- **Stock Health Triage**: Real-time filters for Healthy, Low Stock, and Out of Stock alerts with quick restock workflows.
- **Batch Restocking**: Log restock events with updated supplier unit costs and optional reference cost updates.
- **Stock Movements Ledger**: Complete immutable history of all inventory movements (`Purchase`, `Sale`, `Adjustment`, `Return`, `Damage`).

### 2. POS Register ("Sell") & Digital Receipt / Invoice Generator
- **Cart & Checkout**: Multi-item cart calculation, quantity steppers, exact quantity dialog, sale-level discounts, and subtotal/total/margin previews.
- **Payment Methods & Cash Calculator**: Record sales across **Cash**, **Mobile Money**, **Card**, and **Bank Transfer**, with a live **Cash Tendered**, quick-amount chips, and **Change Due** calculator for cash payments.
- **Optional Customer Capture**: Attach optional Customer Name and Phone/Email details directly at checkout.
- **Digital Receipt & Commercial Invoice Generator**:
  - Automatically opens on sale completion and can be reopened anytime from **History** (including `VOIDED` records).
  - Switch live between a thermal-style **Digital Receipt** (`RCP-...`) and an A4-style **Digital Invoice** (`INV-...`) with inline customer and store header customization.
  - Real native exports with zero broad storage permissions: **Share PDF** (via `FileProvider`), **Save PDF** (`CreateDocument`), **Print** (`PrintManager`), **Share Text**, and **Copy Text**.
- **Configurable Business Profile**: Set Store Name, Phone, Address, Tax ID / TPIN, and Receipt/Invoice Footer in **Settings** (persisted in DataStore and included in JSON backups).
- **Locked COGS & One-Tap Void/Refund**: Sales lock unit costs at sale time and support instant `Undo` / `Void Sale` to restore inventory units.

### 3. Interactive Pricing & Margin Calculator
- **Margin & Markup Engine**: Calculate recommended selling prices from target margin/markup percentages, landed unit costs, batch overheads, payment processing fees (bps + fixed fee), rounding rules, and tax settings.
- **Catalog Linking**: Load any existing inventory item into the calculator to model price changes and apply updates in one tap.

### 4. Personal Finance & 50/30/20 Budget Tracker
- **Budget Allocator (50/30/20 Rule)**: Set monthly income targets and track Needs (50%), Wants (30%), and Savings/Debt (20%) allocations with customizable percentages.
- **Multi-Account Ledger**: Manage accounts (`Cash Wallet`, `Mobile Money`, `Bank Checking`, `Savings Vault`, `Credit Card`) with atomic balance updates across income, expenses, and transfers.
- **Transaction & Receipt Photo Logging**: Quick-entry dialog across buckets and accounts with zero-permission `PickVisualMedia` receipt photo attachments.
- **Recurring Schedules**: Auto-posting recurring bills and income (`Weekly`, `Bi-Weekly`, `Monthly`, `Yearly`) with idempotent occurrence tracking.
- **Canvas Visualizations**: Interactive Donut/Pie breakdowns alongside 6-month historical cash flow bar charts.

### 5. Analytics, Portability & Cloud Sync
- **Overview Dashboard**: Gross profit, revenue, COGS, inventory valuation at cost & retail, payment method mix, and top-performing items.
- **CSV & JSON Backups**: Export and restore full JSON backups (including business profile, inventory, sales, customer/tendered fields, and movements) or spreadsheet-ready CSVs via Android's document picker.
- **Optional Cloud Sync**: Secure Google Sign-In via Jetpack Credential Manager with scoped bidirectional Firebase Firestore sync for personal finance records.
- **In-App Update Checker**: Check the latest GitHub Release directly from **Settings → App Updates & Version**, view release notes & APK size, back up local data in one tap, and download the latest release APK in your browser.

---

## Technology Stack & Architecture

- **Language**: 100% Kotlin (Coroutines & `StateFlow`)
- **UI Toolkit**: Jetpack Compose & Material Design 3 (M3) with adaptive Navigation Bar / Rail and dynamic color support
- **Architecture**: MVVM with unidirectional data flow (`StockSaleViewModel` & `FinanceViewModel`)
- **Local Persistence**: **Room v3** (`MIGRATION_1_2`, `MIGRATION_2_3`) & **DataStore Preferences**
- **PDF & Printing**: Native `android.graphics.pdf.PdfDocument`, Android `PrintManager`, and `FileProvider`
- **Cloud & Auth**: Firebase Firestore & Firebase Auth (via Jetpack Credential Manager)
- **Typography**: Bundled Inter & JetBrains Mono fonts with tabular numerals (`tnum`)
- **Testing**: JUnit 4, Robolectric (JVM database, migration, repository, and UI tests), and Compose UI testing

---

## Project Structure

```text
app/
├── src/
│   ├── main/
│   │   ├── java/com/example/
│   │   │   ├── data/
│   │   │   │   ├── backup/         # JSON/CSV backup exporters, receipt storage & ReceiptInvoiceGenerator
│   │   │   │   ├── local/          # Room Entities, DAOs, SettingsStore, AppDatabase (v3) & migrations
│   │   │   │   ├── remote/         # Firebase Firestore repositories & DTOs
│   │   │   │   └── repository/     # StockSaleRepository & FinanceRepository
│   │   │   ├── domain/model/       # Business models, MoneyFormat, DocumentKind, calculators & date helpers
│   │   │   ├── ui/
│   │   │   │   ├── components/     # Reusable cards, badges, charts, CloudSync & ReceiptInvoiceDialog
│   │   │   │   ├── screens/        # Overview, Stock, Sell, Pricing, History, Settings & Finance screens
│   │   │   │   ├── theme/          # M3 color schemes, typography & semantic colors
│   │   │   │   └── viewmodel/      # StockSaleViewModel & FinanceViewModel
│   │   │   └── MainActivity.kt     # App shell, navigation host, workspace switcher & dialogs
│   │   └── res/                    # Drawables, adaptive icons, bundled TTF fonts, strings & FileProvider xml
│   └── test/                       # JUnit & Robolectric unit, migration & UI tests
└── build.gradle.kts
```

---

## Getting Started & Building

1. **Clone the repository**:
   ```bash
   git clone https://github.com/MarcelNazare/Katundu.git
   cd Katundu
   ```

2. **Open in Android Studio**:
   - Open the project root in Android Studio (Ladybug or newer with JDK 21 and Compose support).
   - Let Gradle sync resolve dependencies.

3. **Build & Test via Command Line**:
   - Build debug APK:
     ```bash
     ./gradlew :app:assembleDebug
     ```
   - Run local unit & Robolectric tests:
     ```bash
     ./gradlew :app:testDebugUnitTest --no-configuration-cache
     ```
   - Build release APK:
     ```bash
     ./gradlew :app:assembleRelease --no-configuration-cache
     ```

---

## CI/CD & Automated Releases

- **Continuous Integration (`.github/workflows/android-ci.yml`)**: Runs on pushes and pull requests to `main`/`master`, preloads/caches the Robolectric SDK, executes `:app:testDebugUnitTest`, uploads test reports, and builds the debug APK.
- **Automated Releases (`.github/workflows/release.yml`)**: Runs when pushing a version tag (`v*`), automatically derives `APP_VERSION_NAME` and a strictly increasing `APP_VERSION_CODE` so Android upgrades install smoothly in-place without version-downgrade blocks, runs unit tests, builds `:app:assembleRelease`, and attaches `Katundu-<tag>.apk` + `.sha256` checksum to the GitHub Release.

### Release Keystore Signing & Smooth In-Place Mobile Updates
1. **Guarded Signing Configuration & Installable Fallback**: `app/build.gradle.kts` checks whether `KEYSTORE_PATH` / `KEYSTORE_FILE` / `RELEASE_KEYSTORE_PATH` or `my-upload-key.jks` exists. When no release keystore secret is configured in GitHub Actions, `release.yml` automatically zipaligns and signs the release APK with the repository's deterministic `debug.keystore` (`Katundu-<tag>-debugsigned.apk`) so it can still be installed and updated in-place on Android devices.
2. **Signed CI Releases (Keep Same Keystore!)**: Configure these repository secrets once under **Settings > Secrets and variables > Actions** and keep the same `.jks` across releases so users on mobile can tap a new `Katundu-v*.apk` to update directly without uninstalling or losing local data:
   - `SIGNING_KEY_BASE64` (or `KEYSTORE_BASE64`): Base64-encoded `my-upload-key.jks`.
   - `SIGNING_STORE_PASSWORD` (or `STORE_PASSWORD`): Keystore password.
   - `SIGNING_KEY_ALIAS` (or `KEY_ALIAS`): Signing key alias.
   - `SIGNING_KEY_PASSWORD` (or `KEY_PASSWORD`): Key password.

### Triggering a Release
```bash
git tag v1.0.0
git push origin v1.0.0
```

---

## Data Privacy & Offline-First Design

Katundu is **local-first by default**. Inventory records, sales, customer/document metadata, account balances, and personal finance ledgers stay on-device in Room and DataStore unless you explicitly sign in with Google and enable Cloud Sync.

---

## License

This project is licensed under the [MIT License](LICENSE).
