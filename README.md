# Paisa Manager

Paisa Manager is a native Android personal finance application built with Kotlin, Jetpack Compose (Material 3), Cloud Firestore, Firebase Authentication (Google Sign-In via Jetpack Credential Manager), and Firebase AI Logic.

## Features

- **Google Sign-In & Per-User Cloud Sync**: Zero-trust Cloud Firestore rules isolate every user's profile, preferences, transactions, monthly budgets, savings goals, and in-app notifications.
- **Dashboard & Charts**: Total balance hero card, quick income/expense entry, available savings and monthly budget gauges, monthly expense donut chart, 4-month income vs. expense bar chart, savings goals preview, and offline status banner.
- **Transactions**: Full CRUD bottom sheet with income/expense toggle, categories, expense payment methods (`UPI`, `Cash`, `Debit Card`, `Credit Card`, `Net Banking`, `Wallet`), IST (`Asia/Kolkata`) date picker, notes, search, filters, and sorting.
- **Budgets & Alerts**: Overall and per-category monthly spending limits (`YYYY-MM` IST), 80% warning and exceeded alerts, plus automatic in-app notifications.
- **Savings Goals**: Active and completed goal tabs, target dates, progress indicators, contributions, and milestone notifications.
- **Reports & Export**: Daily, Weekly, Monthly, and Yearly IST analytics with native PDF (`PdfDocument`) and CSV export shared via `FileProvider`.
- **AI Money Assistant**: Streaming Gemini chat via Firebase AI Logic with App Check protection, grounded in the user's current financial snapshot, supporting English and Hindi.
- **Security & Preferences**: Optional salted SHA-256 4-digit PIN lock and `BiometricPrompt` unlock, Dark/Light themes, English/Hindi localization, multi-currency formatting (`INR`, `USD`, `EUR`, `GBP`, `AED`), JSON/CSV backups, and permanent account deletion.
