# RSLAPP

**RSLAPP is a reusable modular Android app foundation.** It is the parent project from
which multiple independent Android products can be created through GitHub forks.

Each product fork can define its own name, application id, branding, signing key,
versioning, and selected feature modules while reusing the shared platform core.

## Current milestone

The foundation currently includes:
- Kotlin + Jetpack Compose + Material 3.
- Modular Gradle project structure.
- Home, Settings, and Update Center feature modules.
- Shared design system and application shell.
- Android CI workflow for debug APK builds.
- A formal feature-module API and dependency-validating module catalog.

## Architecture

| Module | Responsibility |
|---|---|
| `:app` | Android entry point and product shell |
| `:core:designsystem` | Shared Compose theme |
| `:core:module-api` | Stable contract for feature modules |
| `:core:module-runtime` | Module validation and dependency resolution |
| `:feature:home` | Home screen |
| `:feature:settings` | Settings screen |
| `:feature:updates` | Update Center UI |

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and
[docs/MODULE_CONTRACT.md](docs/MODULE_CONTRACT.md).

## Requirements

- Android Studio compatible with Android Gradle Plugin 9.5.x
- JDK 17
- Android SDK 37
- Gradle 9.6.0
- Minimum Android version: Android 8.0 (API 26)

## Build

GitHub Actions builds the debug APK on pushes and pull requests targeting `main`.

## Product fork rules

- Give every product a unique application id before its first release.
- Set a product-specific app name, icon, theme defaults, and module selection.
- Keep shared core code product-neutral.
- Increase `versionCode` for every release of a product.
- Sign all releases of one product with that product's same protected signing key.
- Never commit keystores, passwords, API keys, or access tokens.
- APK updates use Android's official package installer and require user confirmation.

Feature modules are compiled into the APK. The runtime catalog manages activation and
dependencies; it is not a dynamic code loader or security sandbox.
