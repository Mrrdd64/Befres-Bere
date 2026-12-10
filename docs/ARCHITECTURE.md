# RSLAPP Architecture

## Product direction

RSLAPP is the reusable parent platform for creating multiple Android applications.
The parent repository is forked for each new product. Each product fork owns its identity,
branding, signing, versioning, and selected feature modules while reusing the shared core.

Feature modules are compiled into the product APK. Runtime module activation controls
availability and navigation; it does not dynamically download or load executable code.

## Architecture layers

- `:app`: Android entry point and product application shell.
- `:core:module-api`: stable contract implemented by every feature module.
- `:core:module-runtime`: validates module identity/dependencies and resolves enabled modules.
- `:core:designsystem`: shared Compose theme and visual foundations.
- `:feature:*`: independently scoped product capabilities.
- `:product/app-config`: product-owned configuration placeholder for each fork.

## Module contract

Every feature implements `AppModule` and exposes `ModuleMetadata`:
a stable id, module version, title, optional description, dependency ids, and default
activation preference. The Compose `Content()` function is the module UI entry point.

The runtime catalog rejects duplicate ids, missing dependencies, and dependency cycles.
Enabling a module automatically includes its dependencies and returns modules in
dependency-first order. See [MODULE_CONTRACT.md](MODULE_CONTRACT.md).

## Product fork rules

Each fork must set a unique Android `applicationId`, display name, launcher icon,
signing key, version code, product branding, and module selection. Keep the parent
core free of product-specific credentials, API tokens, and business logic.

A product fork should include only the feature modules it needs in its Gradle settings
and app dependencies. Disabling a module at runtime does not remove its compiled code
from the APK.

## Build baseline

- Kotlin with the Kotlin Compose compiler plugin.
- Jetpack Compose and Material 3.
- Minimum Android API: 26 (Android 8.0).
- Compile SDK: 37; target SDK: 36.
- Java toolchain: 17.
- Android Gradle Plugin: 9.5.3.
- Gradle: 9.6.0.
- AndroidX Activity Compose: 1.13.0.

## Release and update safety

The application ID must remain stable within one product after its first release.
Release APKs must always be signed with that product's same protected signing key,
and `versionCode` must increase for every release. Different product forks may use
different application ids and signing keys. Never commit keystore files or passwords.

The updater will use a public, unauthenticated distribution endpoint for release metadata
and APK assets. A private source repository must not require embedding a GitHub access
token in an installed app. Android's package installer will ask the user to confirm
sideloaded APK updates; the app will not bypass installer protections.
