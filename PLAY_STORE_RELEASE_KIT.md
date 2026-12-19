# Gaikwad Expense Tracker — Play Store Release Kit

> **Note:** Replace every `[YOUR_*]` placeholder with your verified legal, contact, and URL details before submitting to Google Play Console. This document does not constitute legal advice.

## 1. Store Listing Metadata

- **App Name** (23/30 chars): `Gaikwad Expense Tracker`
- **Package Name (`applicationId`)**: `com.gaikwad.expensetracker`
- **Current Version**: `versionName = "1.0"` (`versionCode = 1`)
- **Category**: Finance
- **Min / Target / Compile SDK**: API 24 / API 36 / API 36.1
- **Short Description** (78/80 chars):
  `Private offline-first expense tracker with UPI detection, budgets & cloud sync`

- **Full Description**:
  Gaikwad Expense Tracker helps you record, organize, and understand your personal spending with speed, clarity, and privacy.

  KEY FEATURES
  - Offline-First Expense Ledger: Track income and expenses reliably with local Room database storage and instant search/filters by category, payment method, and tags.
  - Smart UPI Auto-Detection (Optional): Reads payment notifications from Google Pay, PhonePe, Paytm, BHIM, Amazon Pay, CRED, WhatsApp Pay, and supported bank apps. Every detected payment requires your explicit review and confirmation—nothing is ever auto-saved. OTPs, PINs, passwords, failed alerts, and personal chats are ignored.
  - Multi-Layer Deduplication: Prevents duplicate entries using UPI transaction reference IDs plus fallback amount, counterparty, and time-window checks.
  - Optional Cloud Sync: Sign in with Google to synchronize your ledger, budgets, goals, shortcuts, and syncable preferences across devices via Cloud Firestore. Local records stay intact even if you remain signed out or offline.
  - Budgets, Goals & Analytics: Set overall monthly limits, per-category budgets, recurring bill reminders, and savings goals with timeframe analytics and a spending calendar.
  - Security & Privacy Controls: Protect access with a hashed 4-digit PIN (with progressive lockout), optional Android BiometricPrompt unlock (PIN remains required as fallback), and one-tap Balance Privacy Mode.
  - Global Theme Studio: Choose from 10 complete visual design systems (including light/dark variants, custom typography, and shapes) or build custom HEX themes.
  - Backup & Reporting: Export or restore JSON backups (PIN excluded), export formula-safe CSV spreadsheets, and generate formatted monthly PDF statements via Android's Storage Access Framework.

  TRANSPARENCY NOTES
  - Notification Access is strictly optional and used only when you enable Smart UPI Auto-Detection.
  - Biometric unlock uses Android's official BiometricPrompt API for app access and does not store biometric templates or encrypt the local database.

## 2. Release Notes (`v1.0`)

```
Initial public release of Gaikwad Expense Tracker:
- Offline-first income and expense tracking with search, filters, and calendar view
- Optional Smart UPI Auto-Detection with mandatory user review and deduplication
- Budgets, recurring bills, savings goals, and financial health insights
- Optional Google Sign-In cloud sync via Cloud Firestore
- 4-digit PIN protection with progressive lockout, BiometricPrompt unlock, and Privacy Mode
- Theme Studio with 10 complete design systems and custom HEX theme builder
- JSON backup/restore (PIN excluded), CSV export, and monthly PDF statements
```

## 3. Permissions Explanation & Prominent Disclosure

| Permission | Type | Why Needed |
|---|---|---|
| `INTERNET` | Normal | Optional Google Sign-In and Cloud Firestore sync |
| `ACCESS_NETWORK_STATE` | Normal | Detect connectivity to queue/resume offline sync |
| `USE_BIOMETRIC` | Normal | Optional Android BiometricPrompt app unlock |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Special user-granted system access | Optional Smart UPI Auto-Detection from supported payment app notifications only |

- **Storage permissions**: None requested. JSON/CSV/PDF exports and JSON restores use Android's zero-permission Storage Access Framework (`CreateDocument` / `OpenDocument`).
- **Play Store Declaration Required**: Because the app declares `NotificationListenerService`, you must complete the relevant Google Play Console declaration explaining that access is opt-in, processes only supported UPI payment alerts on-device, ignores OTPs/credentials/unrelated notifications, and never auto-saves unconfirmed entries. Include a short screen recording showing the in-app setup guide and confirmation flow.

## 4. Data Safety Declaration Checklist (Verify Against Final Privacy Policy)

- **Financial info (user-entered transactions, budgets, goals)**: Collected only if user signs in to Cloud Sync (stored per-user in Cloud Firestore); otherwise stored locally on device. Encrypted in transit via HTTPS/TLS.
- **Personal info (Google email, display name, user ID)**: Collected when user chooses Google Sign-In for Cloud Sync.
- **App activity / Device identifiers**: No third-party ad SDKs or analytics trackers included.
- **Notification content**: Processed in-memory on-device to extract amount, counterparty, type, date/time, and optional UPI ref ID only. Raw notification bodies, OTPs, PINs, and unrelated messages are discarded.
- **Biometrics**: Handled solely by Android OS `BiometricPrompt`; no templates stored or transmitted.
- **PIN credentials**: Salted PBKDF2 hash stored locally only; excluded from JSON backups and cloud sync.
- **Data deletion mechanism**: Users can wipe all local data in Settings and should be provided a clear deletion contact/request process via `[YOUR_ACCOUNT_DELETION_URL_OR_EMAIL]`.

## 5. Privacy Policy Requirements Checklist

Host a public HTTPS privacy policy at `[YOUR_PRIVACY_POLICY_URL]` covering:
- Controller/developer identity: `[YOUR_NAME_OR_LEGAL_ENTITY]`
- Support email: `[YOUR_SUPPORT_EMAIL]`
- Exact data processed locally vs. synced to Firebase/Google Cloud
- Explicit Smart UPI Notification Listener disclosure (what is parsed, ignored, and retained)
- Biometric unlock statement (uses OS prompt; no template storage; does not encrypt the database)
- Backup/export handling (SAF user-selected locations; PIN excluded)
- Retention and account/data deletion process
- Effective date: `[YOUR_EFFECTIVE_DATE]`

## 6. Store Visual Assets Checklist

- [ ] High-res App Icon: 512 × 512 px PNG (32-bit, no transparency mismatch)
- [ ] Feature Graphic: 1024 × 500 px PNG/JPG
- [ ] Phone Screenshots (minimum 2, recommended 6–8, 16:9 or 9:16):
  1. Home dashboard (hero cashflow card + budget pacing + quick actions)
  2. Smart UPI Auto-Detection hub & confirmation dialog
  3. Transactions history with search/filters
  4. Analytics & category spending breakdown
  5. Budgets & savings goals
  6. Theme Studio gallery showing distinct design systems
  7. Security & Privacy settings (PIN + Biometrics + Cloud Sync)
- [ ] Optional 7-inch / 10-inch tablet screenshots if targeting tablets

## 7. Pre-Submission Release Checklist

- [ ] Generate or obtain your upload keystore (`my-upload-key.jks`) outside source control and set `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables.
- [ ] Run `./gradlew :app:bundleRelease` to produce the signed Play Store `.aab`.
- [ ] Register your release & Play App Signing SHA-1 / SHA-256 fingerprints in Firebase Console so Google Sign-In works on release builds.
- [ ] Verify Firestore security rules are deployed (`firestore.rules`) to the target Firebase project.
- [ ] Test on at least one physical Android device (PIN lock/unlock, BiometricPrompt, enrollment change fallback, Google Sign-In + offline sync, NotificationListener access grant/revoke, JSON/CSV/PDF exports, all themes at increased font scale).
