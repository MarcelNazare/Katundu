# Katundu

![Snapshot](public/snapshot/screenshot_1.png)

A local-first Android inventory and sales tracker for managing stock, restocks, sales, and gross profit without invoicing overhead.

Katundu stores data on the device using Room and DataStore, keeping inventory and sales records available offline. It uses exact integer-based cent arithmetic to avoid floating-point rounding errors.

## Features

- Track products and available quantities
- Record restocks and inventory movements
- Record sales and gross profit
- View sales, stock, and restock history
- Calculate exact currency values in cents
- Support ZMW, USD, EUR, GBP, and additional currencies
- Calculate inclusive and exclusive tax breakdowns
- Export and restore backups as CSV or JSON
- Configure currency and display preferences
- Material 3 interface built with Jetpack Compose

## Technology

- Kotlin
- Android SDK 24+
- Jetpack Compose
- Material 3
- Room
- DataStore Preferences
- Kotlin Coroutines
- Navigation Compose
- Lifecycle and ViewModel
- Moshi
- JUnit, Robolectric, Espresso, and Compose testing

## Requirements

- Android Studio
- JDK 11
- Android SDK 36
- An Android device or emulator running Android 7.0 (API 24) or newer

## Getting Started

1. Clone the repository:

   ```bash
   git clone https://github.com/MarcelNazare/Katundu.git
   cd Katundu
   ```

2. Open the project in Android Studio.

3. Allow Gradle to download the required dependencies.

4. Run the `app` configuration on an emulator or Android device.

### Command Line Build

Build the debug APK:

```bash
./gradlew assembleDebug
```

Run local unit tests:

```bash
./gradlew test
```

Run instrumentation tests:

```bash
./gradlew connectedAndroidTest
```

## Project Structure

```text
app/
├── src/
│   ├── main/
│   │   ├── java/com/example/
│   │   │   ├── data/
│   │   │   │   ├── backup/
│   │   │   │   ├── local/
│   │   │   │   └── repository/
│   │   │   ├── domain/model/
│   │   │   ├── ui/
│   │   │   │   ├── components/
│   │   │   │   ├── screens/
│   │   │   │   ├── theme/
│   │   │   │   └── viewmodel/
│   │   │   └── MainActivity.kt
│   │   └── res/
│   ├── test/
│   └── androidTest/
└── build.gradle.kts
```

## Data and Privacy

Inventory, sales, settings, and movement history are stored locally on the device. No cloud synchronization or external account is required for core functionality.

Use the app's backup options to export data or restore a previous backup.

## License

This project is licensed under the [MIT License](LICENSE).
