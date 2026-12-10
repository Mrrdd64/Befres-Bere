# RSLAPP

**RSLAPP** is a modular Android application platform designed to grow through independent features without turning the base application into a tightly coupled monolith.

## Current milestone

The first foundation includes:
- Kotlin + Jetpack Compose + Material 3.
- Modular Gradle project structure.
- Home, Settings, and Update Center feature modules.
- Shared design system and application shell.
- Android CI workflow for debug APK builds.

## Modules

| Module | Responsibility |
|---|---|
| `:app` | App entry point and top-level navigation |
| `:core:designsystem` | Shared Compose theme |
| `:feature:home` | Home screen |
| `:feature:settings` | Settings screen |
| `:feature:updates` | Update Center UI |

## Requirements

- Android Studio with support for Android Gradle Plugin 9.5.x
- JDK 17
- Android SDK 36
- Gradle 9.6.0
- Minimum Android version: Android 8.0 (API 26)

## Build

The GitHub Actions workflow builds the debug APK on pushes and pull requests targeting `main`.

## Important release rules

- Keep application ID `com.rslapp` unchanged after release.
- Increase `versionCode` for every published build.
- Sign every release with the same protected signing key.
- Never commit keystores, passwords, API keys, or access tokens.
- APK updates will use Android's official package installer and require user confirmation.

The update service will be connected after choosing a public distribution endpoint. The installed app must never contain a token that grants access to the private source repository.
