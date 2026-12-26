# Everybuy Mobile — coding handoff

## Project overview

Everybuy Mobile is the native Android client for the existing Everybuy business application. Business rules, validations, permissions, pricing, stock and balances remain backend-owned. This is an online-only app; do not add offline sales, Room business storage, queues or WorkManager sync.

Use `README.md` for local setup and release instructions. This handoff summarizes the Android app’s architecture, implemented features and remaining runtime checks.

## Project layout and stack

- `app/src/main/java/com/everybuy/mobile/data/`: auth/network DTOs, Retrofit interfaces and repositories. `AuthData.kt` contains auth DTOs, Hilt network providers and auth recovery calls; feature repositories are split per domain (`StockRepository.kt`, `StockTakesRepository.kt`, `SalesRepository.kt`, `CustomersRepository.kt`, `ExpensesRepository.kt`, `AuditRepository.kt`, `AdminRepository.kt`).
- `ui/auth/`: sign-in/TOTP, auth ViewModel, DataStore theme preference, forgot/reset password and invite acceptance, and `AuthDeepLinks.kt`.
- `ui/theme/EverybuyTheme.kt`: dynamic Material theme and Poppins typography.
- `ui/inventory/`: inventory list, product detail (prices, stock, recent movements), product creation/editing and validation.
- `ui/reports/`: Today/Monthly/Profit reports and `ReportDates.kt`.
- `ui/stock/`: movement history/detail, receiving, adjustments and validation.
- `ui/stocktakes/`, `ui/sales/`, `ui/customers/`, `ui/expenses/`, `ui/audit/`: completed workflows listed below.
- `ui/settings/`: settings hub, profile/shop, team, catalog and supplier management.
- `navigation/AuthenticatedApp.kt`: authenticated Navigation Compose shell with six bottom destinations (Stock, Overview, History, Counts, Sales, Customers); detail/form and settings routes hide the tab bar.
- `core/util/Formatters.kt`: Naira and Africa/Lagos date formatting. `core/util/ApiErrors.kt`: safe Nest/Zod error messages.
- `app/src/test/`: auth/recovery, product, stock, stocktake, sales, customer, report-date, expense, audit and admin/settings tests.
- `app/build.gradle.kts`, `gradle/libs.versions.toml`, `settings.gradle.kts`: Gradle Kotlin DSL and version catalog.
- `README.md`: local setup and release instructions.

Required architecture is Kotlin + Jetpack Compose/Material 3 Expressive, MVVM, repository pattern, Retrofit/OkHttp, Coroutines/Flow/StateFlow, Hilt, DataStore and Navigation Compose. Keep API operations out of composables and expose UI state from ViewModels.

Current versions in the catalog: AGP 9.5.1, Kotlin 2.4.21, Compose BOM 2026.09.00, Navigation 2.10.2, Hilt 2.60.1, Retrofit 3.0.0, OkHttp 5.5.1, Coroutines 1.10.2. Wrapper is Gradle 9.9.1; Java source/target is 17; `compileSdk`/`targetSdk` are 37 and `minSdk` is 26. The latest debug build and test checks passed under JDK 17.

## Design and theme decisions

`AppTheme` has `SYSTEM`, `LIGHT`, and `DARK`; DataStore defaults to System and persists changes. AMOLED dark mode is stored separately as a boolean. With System selected, the app follows device appearance and uses the saved AMOLED preference when the device is dark; with Light selected, it always uses Light; with Dark selected, the toggle chooses standard Dark or AMOLED. A legacy saved `AMOLED` mode migrates to Dark with AMOLED enabled. System/Light/Dark use Android dynamic Material You colors on API 31+, with Material fallbacks. AMOLED uses black background and surface colors with raised contrasting containers. Theme is collected by `MainActivity`; changes apply in composition. Poppins font files and OFL license are under `app/src/main/res/font/` and `app/src/main/assets/licenses/`.

## Authentication and API findings

Confirmed backend contract:

- Better Auth v1.7.10 uses signed HttpOnly cookie sessions; there is no Android bearer-token flow. Never use the login `token` as an Authorization header or store passwords.
- Login: `POST /api/v1/auth/sign-in/email`; TOTP: `POST /api/v1/auth/two-factor/verify-totp`; session: `GET /api/v1/auth/get-session`; logout: `POST /api/v1/auth/sign-out`.
- `get-session` returns HTTP 200 with JSON `null` when signed out. A valid session returns `{session,user}`. `/api/v1/me` returns an array; empty/403 means signed in without active staff access.
- Better Auth checks Origin on cookie-bearing POSTs. OkHttp sends `Origin: everybuy://app`. The deployment environment must trust this origin in `BETTER_AUTH_TRUSTED_ORIGINS`; this is configuration only, and backend source has not been modified.
- Session cookies are persisted by `EncryptedCookieJar` in `AuthData.kt`, scoped by scheme/host/port and encrypted with Android Keystore AES-GCM before storage in Preferences DataStore. Logout clears the jar even when the request fails. IO failure during restore preserves cookies for retry; a protected-request 401 returns to auth. Debug OkHttp logging is headers-only with sensitive headers redacted.
- Better Auth session lifetime is 7 days with a 1-day update age. Call `get-session` to capture rotations. App startup restores the session; foreground refresh remains outstanding.
- Current implementation supports email/password, session restore, logout, staff/role resolution, TOTP, forgot/reset password and invite acceptance. Backup codes and passkeys/native WebAuthn remain unimplemented (web-only).
- Password reset requests pass `redirectTo=everybuy://reset-password`; invite acceptance uses `everybuy://invite/accept?token=…`. The manifest registers both deep links. The reset redirect must be trusted by Better Auth, and invite emails only open the app if `STAFF_INVITE_PREVIEW_URL` points at an app link (otherwise they open the web client).
- Auth recovery source is compiled and unit-tested but not yet verified against a running backend.

## API configuration

All Android variants use the deployed production API over HTTPS. The base URL is centralized in `app/build.gradle.kts`; Retrofit endpoint paths are relative to its `/api/v1/` prefix, including authentication and session APIs. No local backend URL or `local.properties` value is used for backend configuration. The shared network security configuration denies cleartext traffic.

## Current implementation status

**Implemented:**

- Auth shell with sign-in/TOTP, secure cookie session restore/logout, no-staff handling, protected-request expiry handling, forgot/reset password and invite acceptance deep links.
- Three persisted theme choices with a separate AMOLED dark-mode preference as described above.
- Product list with search/category/brand/pack filters, detail (prices, stock, recent movements), Owner-only create/edit forms, and a per-product movement history link.
- Stock movement list with search/type/product filters/pagination, movement detail, owner-only adjustment, and receiving with supplier selection, backend-aligned cost validation and stable UUID retry keys.
- Stocktake list/create/detail/count/recount/finalize/cancel.
- Sales list/summary/filters, record-sale form with server-verified prices/stock and idempotent request UUID, sale detail with items/payments.
- Customers list/search/status, add/edit, statements with outstanding sales, payment history and idempotent repayments.
- Overview tabs for Today (daily report), Monthly (sales, money received, month-end debt, products sold, closing stock with month navigation) and Profit (revenue/cogs/gross/net plus missing-cost warnings), with Naira/Lagos display.
- Expenses list/search/summaries and record-expense dialog with stable request UUID.
- Activity history with search and detail summaries.
- Settings: profile and shop details, theme/font preferences, app updates, owner team management, categories, brands and suppliers.

**Remaining/partial:**

- Feature tests are present and the latest debug assemble succeeds, but the app has not yet been verified against a running backend, emulator or physical device. Auth Origin/redirect trust, cookie rotation, TOTP, deep links and every write flow still need runtime verification.
- Browser-only security settings (passkeys, backup codes) are intentionally not exposed; document them as web-only rather than adding unsupported native flows.
- Theme splash/startup flash, dialogs and system-bar behavior need device verification.
- Release publication uses the configured workflow below; required repository signing secrets must be available at release time.

## CI/CD and release signing

`.github/workflows/release.yml` runs when a GitHub Release is published. It verifies that the tag is reachable from the repository default branch, validates version ordering, runs `testDebugUnitTest`, builds signed release APKs, checks their signing certificate, and uploads them with generated changelog notes. The workflow uses repository secrets for the production keystore, decodes it to a temporary runner file, and removes it after the build. The changelog is maintained in `CHANGELOG.md`. The presence and validity of the repository signing secrets are environment configuration and are not verified by this document.

## Git state and verification

Latest checks under JDK 17: `:app:assembleDebug` and `:app:lintDebug` passed. `:app:testDebugUnitTest` ran 138 tests; three `GitHubReleaseClientTest` assertions still expect the previous technical error wording. Test logic was left unchanged. The app has not yet been verified against a live backend, emulator, or physical device.

## Remaining verification

- Test sign-in, TOTP, password recovery, invitation links, session restore/expiry, and each role-specific workflow against the deployed backend.
- Verify navigation, system bars, dialogs, theme persistence, reduced motion, and update installation on supported Android devices.
- Confirm the GitHub release signing secrets are configured before publishing a production release.
