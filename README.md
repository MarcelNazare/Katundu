# Katundu — Shop Stock, Sales & Personal Finance Manager

![Snapshot](public/snapshot/image.jpeg)

**Katundu** is a comprehensive, production-grade Android application combining a **local-first offline shop inventory, sales & POS ledger** with a powerful **Personal Finance & 50/30/20 Budgeting suite** (complete with optional Google-authenticated Firebase Cloud Sync).

Built from the ground up with **Kotlin**, **Jetpack Compose**, and **Material Design 3 (M3)**, Katundu features exact integer-based cent arithmetic to eliminate floating-point rounding errors, zero-permission local backups, reactive financial analytics, and robust automated test coverage.

---

## 🚀 Core Features & Modules

### 1. Shop & Inventory Management
- **SKU Catalog**: Track item names, SKUs, categories, quantities, cost prices, and selling prices.
- **Stock Health Triage**: Real-time filters for Healthy, Low Stock, and Out of Stock alerts with quick restock workflows.
- **Batch Restocking**: Log restock events with updated supplier unit costs and automatic cost-basis adjustment.
- **Stock Movements Ledger**: Complete immutable history of all inventory adjustments (Purchases, Sales, Adjustments, Returns, Damages).

### 2. POS & Sales Register ("Sell")
- **Cart & Checkout**: Multi-item cart calculation, quantity steppers, custom item discounts, and subtotal/total breakdown.
- **Payment Methods**: Split and record transactions across Cash, Mobile Money, Card, and Bank Transfer.
- **Instant Receipt & Voiding**: Record sales with locked-in historical cost snapshots (COGS) and support instant 1-tap `Undo` / `Void Sale` which automatically restores inventory units.

### 3. Interactive Pricing & Margin Calculator
- **Margin & Markup Engine**: Calculate recommended selling prices based on target margin/markup percentages, custom unit costs, overheads, payment processing fees (bps + fixed fee), and tax rules.
- **Dynamic Linking**: Load any existing inventory item into the calculator to model price changes and apply them with one tap.

### 4. Personal Finance & 50/30/20 Budget Tracker
- **Budget Allocator (50/30/20 Rule)**: Input monthly income and automatically compute Needs (50%), Wants (30%), and Savings/Debt (20%) targets with custom percentage rebalancing sliders.
- **Multi-Account Ledger**: Manage multiple accounts (Cash Wallet, Mobile Money, Bank Checking, Savings Vaults, Credit Cards) with real-time balance tracking.
- **Transaction & Receipt Logging**: Quick-entry form for Income, Expenses, and Transfers across budget buckets and accounts, featuring zero-permission `PickVisualMedia` receipt photo attachments.
- **Recurring Schedules**: Auto-posting recurring bills and salaries (Weekly, Bi-Weekly, Monthly, Yearly) with idempotent occurrence tracking.
- **Canvas Visualizations**: Interactive Donut/Pie charts for bucket and category spend breakdowns alongside 6-month historical cash flow bar charts.

### 5. Analytics, Reporting & Data Portability
- **Dashboard Summary**: Real-time gross profit, revenue, COGS, inventory valuation at cost & retail, and top-performing items by profit.
- **CSV & JSON Export**: Export filtered transactions, monthly summaries, inventory, sales, and stock movements to spreadsheet-ready CSV or full JSON backups.
- **Optional Cloud Sync**: Secure Google Sign-In via Jetpack Credential Manager with automatic bidirectional Firestore sync and real-time snapshot listeners.

---

## 🛠️ Technology Stack & Architecture

- **Language**: 100% Kotlin (Coroutines & Flows)
- **UI Toolkit**: Jetpack Compose & Material Design 3 (M3) with dynamic color support
- **Architecture**: MVVM with unidirectional data flow (UDF) and StateFlow
- **Local Persistence**: Room v2 Database (with zero-loss SQLite migrations and indices) & DataStore Preferences
- **Cloud & Auth**: Firebase Firestore & Firebase Auth (via Jetpack Credential Manager)
- **Design System**: Typography backed by Inter & JetBrains Mono with tabular figures (`tnum`) for ledger accuracy
- **Testing**: JUnit 4, Robolectric (JVM UI/DB unit tests), and Compose UI testing

---

## 📱 Project Structure

```text
app/
├── src/
│   ├── main/
│   │   ├── java/com/example/
│   │   │   ├── data/
│   │   │   │   ├── backup/         # CSV exporters & receipt storage
│   │   │   │   ├── local/          # Room Entities, DAOs, AppDatabase & migrations
│   │   │   │   ├── remote/         # Firebase Firestore repositories & DTOs
│   │   │   │   └── repository/     # Domain repositories coordinating local & cloud
│   │   │   ├── domain/model/       # Business models, calculators & date helpers
│   │   │   ├── ui/
│   │   │   │   ├── components/     # Reusable shadcn-inspired cards, badges, buttons & charts
│   │   │   │   ├── screens/        # Dashboard, Inventory, Sell, Pricing, History & Finance tabs
│   │   │   │   ├── theme/          # M3 color schemes, typography & semantic colors
│   │   │   │   └── viewmodel/      # StockSaleViewModel & FinanceViewModel
│   │   │   └── MainActivity.kt     # App shell, navigation navhost & workspace switcher
│   │   └── res/                    # Drawables, fonts, strings & xml configs
│   ├── test/                       # Robolectric unit & migration tests
│   └── androidTest/                # Instrumented UI tests
└── build.gradle.kts
```

---

## 🛠️ Getting Started & Building

1. **Clone the repository**:
   ```bash
   git clone https://github.com/MarcelNazare/Katundu.git
   cd Katundu
   ```

2. **Open in Android Studio**:
   - Open the project folder in Android Studio (Girard or newer with Kotlin multiplatform / Compose support).
   - Allow Gradle sync to resolve all dependencies.

3. **Build & Run via Command Line**:
   - Build debug APK:
     ```bash
     ./gradlew assembleDebug
     ```
   - Run local unit & Robolectric tests:
     ```bash
     ./gradlew :app:testDebugUnitTest --no-configuration-cache
     ```
   - Build release APK:
     ```bash
     ./gradlew assembleRelease
     ```

---

## 🔑 Automated Releases & Keystore Signing (CI/CD)

The GitHub Actions workflow (`.github/workflows/release.yml`) automates building, tagging, testing, and publishing release APKs with release notes whenever a tag starting with `v*` (e.g., `v1.0.0`) is pushed.

### How Release Signing Works:
1. **Guarded Signing Configuration**: `app/build.gradle.kts` checks `rootProject.file("my-upload-key.jks").exists()`. If the file is absent (e.g. unsigned PR builds or local runs without credentials), the release `signingConfig` is skipped safely without task failures.
2. **Production Signing in CI**: To produce a signed release APK in GitHub Actions, add these repository secrets under **Settings > Secrets and variables > Actions**:
   - `KEYSTORE_BASE64` (or `SIGNING_KEY_BASE64`): Base64 encoded string of `my-upload-key.jks`.
   - `SIGNING_STORE_PASSWORD` (or `STORE_PASSWORD`): Keystore password.
   - `SIGNING_KEY_ALIAS` (or `KEY_ALIAS`): Key alias.
   - `SIGNING_KEY_PASSWORD` (or `KEY_PASSWORD`): Key password.

### Triggering a Release:
```bash
git tag v1.0.0
git push origin v1.0.0
```
The workflow will run unit tests, compile the release APK, attach the APK asset, and generate automated release notes on GitHub Releases.

---

## 🔒 Data Privacy & Offline-First Design

Katundu is strictly **local-first by default**. All inventory records, sales, account balances, and personal finance logs are persisted securely on-device using Room. No personal data or financial ledgers leave your device unless you explicitly opt in to connect Google Cloud Sync.

---

## 📄 License

This project is licensed under the [MIT License](LICENSE).
