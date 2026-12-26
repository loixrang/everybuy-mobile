# Changelog

All notable changes to the Everybuy Android application are documented in this file.

When preparing a GitHub Release, move completed items from **Unreleased** into a new
version section that matches the release tag (for example `## [1.0.0]` for tag `v1.0.0`
or `1.0.0`). The workflow uses only that section when present; otherwise, it uses the
documented Git-history fallback and never includes unrelated **Unreleased** entries.

## [Unreleased]

### Added
- Native Everybuy Android client covering authentication (email/password, TOTP, session restore, password reset and invite deep links), inventory, stock movements and receiving, stocktakes, sales, customers, reports, expenses, audit and settings.
- GitHub Actions release pipeline that tests, signs and publishes APKs plus release notes when a GitHub Release is published for a commit on the repository default branch.

### Changed
- Debug and release builds now use the deployed production API over HTTPS.
- Unified authenticated navigation chrome in a stationary shell with Material 3 Shared Axis X forward/back content transitions, including Android predictive back and a reduced-motion opacity fallback.
- Replaced screen-level header refresh and theme controls with the persistent brand/profile bar; Settings remains the theme control.
- Settings uses slower, reduced-motion-aware transitions; AMOLED dark mode is a separate preference shown with the Dark theme.
- Simplified update, stock, sales, profit and account messages for shop owners.

### Fixed
- Removed the header refresh wave; background and post-mutation refreshes now pulse the brand bag mark, while the scalloped pull-to-refresh pill appears only during a physical pull gesture. Cold loads use layout-matched theme skeletons instead of centered loading blobs.

### Improved
- Release builds enable R8 code shrinking, resource shrinking and ABI splits with a universal APK for broad device support.
