# RSLAPP Module Contract

## Purpose
Feature modules are built into a product APK and implement `AppModule` from `:core:module-api`.

Each module provides:
- A stable lowercase dot-separated `metadata.id`.
- A module version, title and optional description.
- Required module IDs in `metadata.dependencies`.
- An initial activation preference.
- A Compose `Content()` entry point.

## Runtime rules
The module catalog rejects duplicate IDs, missing dependencies and dependency cycles. Enabling a module resolves its required dependencies. The in-app Module Manager persists activation state and controls whether a module appears in navigation.

**Runtime activation is not code removal.** A disabled feature remains compiled into the current APK. To omit code from a product build, the Gradle project inclusion, app dependency and generated module registration must all be selected at build time. That build-time selector is still a pending architecture milestone.

## Product fork rules
Each fork owns its application ID, display name, icon, signing key, version code, product configuration and feature selection. Keep shared core code free of product-specific credentials and business rules.

## Security boundary
Modules are trusted code compiled into the host application. Runtime activation is a UI/capability selection mechanism, not a sandbox.
