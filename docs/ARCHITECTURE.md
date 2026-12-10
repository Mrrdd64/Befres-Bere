# RSLAPP Architecture

## Product direction
RSLAPP is a modular Android application platform. The base application owns startup and top-level navigation. Independent feature modules provide screens and capabilities.

## Initial module boundaries
- `:app`: Android entry point and application shell.
- `:core:designsystem`: shared Compose theme and visual foundations.
- `:feature:home`: home screen.
- `:feature:settings`: settings screen.
- `:feature:updates`: update-center presentation; network checks and APK installation are deferred to the next milestone.

## Build baseline
- Kotlin with the Kotlin Compose compiler plugin.
- Jetpack Compose and Material 3.
- Minimum Android API: 26 (Android 8.0).
- Compile/target SDK: 36.
- Java toolchain: 17.
- Android Gradle Plugin: 9.5.3.
- Gradle: 9.6.0.
- AndroidX Activity Compose: 1.13.0.

## Release and update safety
The application ID is `com.rslapp`. It must remain stable after the first release. Release APKs must always be signed with the same protected signing key, and `versionCode` must increase for every release. Never commit keystore files or signing passwords.

The updater will be implemented after selecting a public, unauthenticated distribution endpoint for release metadata and APK assets. A private source repository must not require embedding a GitHub access token in the installed app.

Android's package installer will ask the user to confirm installation for sideloaded APK updates. The app will not bypass Android's installer protections.
