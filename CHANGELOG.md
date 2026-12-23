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
- Unified authenticated navigation chrome in a stationary shell and replaced destination slide transitions with an edge-to-edge cross-fade.
- Replaced screen-level header refresh and theme controls with the persistent brand/profile bar; Settings remains the theme control.

### Fixed
- Removed the default gray pull-to-refresh spinner in favor of a theme-colored expressive loading indicator and added a subtle header refresh wave.

### Improved
- Release builds enable R8 code shrinking, resource shrinking and ABI splits with a universal APK for broad device support.
