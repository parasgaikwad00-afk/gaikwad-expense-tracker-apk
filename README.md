# Gaikwad Expense Tracker (Android)

A responsive, personal daily expense, cashflow, and budget tracker built natively for Android with **Kotlin**, **Jetpack Compose**, and **Room Database**.

## Key Features

- **Dashboard**: Net cashflow hero card, 1-tap quick add shortcuts, monthly budget pace indicator, and recent transactions.
- **Transactions Management**: Full transaction history with search, category filtering, payment method filters, tag filters (Tax Deductible, Reimbursable, Receipt), and customizable sorting.
- **Spending Analytics**: Category breakdown with dynamic visual progress bars, metrics for average daily spend, top expense, and savings rate.
- **Interactive Calendar**: Calendar month view with daily spending dots and tap-to-inspect date transactions.
- **Budgets & Goals**: Overall monthly spending limit with quick presets, individual category budget limits with threshold warnings, recurring monthly bills tracking, and savings goals with progress tracking and quick deposits.
- **Privacy & Security**: 4-digit PIN security lock with secure SHA-256 salted hashing and instant privacy mode toggle to mask balances.
- **Multi-Currency**: Instant conversion and display support for INR (₹), USD ($), EUR (€), GBP (£), JPY (¥), AUD (A$), CAD (C$), SGD (S$), and AED.

## Tech Stack

- **Language:** Kotlin 2.4.21
- **UI Toolkit:** Jetpack Compose (Material Design 3)
- **Local Persistence:** Room Database with Coroutines and Flow
- **Typography:** Bundled Plus Jakarta Sans & DM Sans
- **Build System:** Gradle (Kotlin DSL), Android Gradle Plugin 9.1.1
