# Gaikwad Expense Tracker

A production-grade, offline-first personal finance and multi-currency cashflow management Android application built with **Kotlin** and **Jetpack Compose**, featuring secure 4-digit PIN protection, Firebase Cloud Firestore synchronization, data export/import portability, and **Smart UPI Auto-Detection**.

---

## Key Features

### 1. Smart UPI Auto-Detection (Phase 4)
- **Automatic Notification Parsing**: Listens for transaction alerts from Google Pay, PhonePe, Paytm, BHIM, Amazon Pay, CRED, WhatsApp Pay, and major bank UPI apps (`NotificationListenerService`).
- **Privacy & Security First**: Automatically filters out and discards OTPs, UPI PINs, passwords, CVVs, failed transactions, collect requests, promos, and casual chats. Raw notification bodies are never persisted.
- **Review & Confirm Hub**: Detected UPI payments appear in a dedicated confirmation hub and Home screen banner. **Unconfirmed transactions are never automatically saved to your ledger.**
- **Robust Deduplication**: Prevents duplicate records using primary UPI Reference ID (UTR) and a ±3-minute fallback fingerprint window.
- **Permission & Setup Guide**: Built-in status badge and setup instructions for granting Android Notification Access, with live permission revocation detection on app resume.

### 2. Offline-First Architecture & Cloud Sync
- **Local Persistence**: Powered by **Room Database** for instantaneous offline access.
- **Firebase Authentication & Firestore Sync**: Seamless background synchronization using Google Sign-In via Jetpack Credential Manager.
- **Offline Queuing**: Changes made offline queue locally and automatically sync once network connectivity is restored.

### 3. Security & Privacy
- **4-Digit PIN Lock**: Secures the application on launch, backgrounding, or manual lock with progressive exponential lockout protection against brute force attempts.
- **Privacy Mode**: One-tap balance masking (`••••`) to prevent shoulder surfing in public places.

### 4. Data Portability & Financial Statements
- **JSON Full Backups**: Export and restore complete financial backups (excluding sensitive PIN hashes for safety).
- **Spreadsheet & PDF Exports**: Export transaction spreadsheets as CSV or generate formatted monthly PDF financial statements.

---

## Tech Stack
- **Language**: 100% Kotlin
- **UI Framework**: Jetpack Compose (Material Design 3 with dynamic Light & Dark themes)
- **Local Storage**: Room Database & DataStore Preferences
- **Cloud & Auth**: Firebase Firestore & Firebase Auth (Google Sign-In)
- **Concurrency**: Kotlin Coroutines & Flows
- **Testing**: Robolectric local JVM test suite & Compose UI testing rules

---

## Getting Started & Building
1. Open the project in Android Studio (Koala / Iguana or newer).
2. Sync project with Gradle files.
3. Run `./gradlew assembleDebug` to build the debug APK (`app/build/outputs/apk/debug/app-debug.apk`).
