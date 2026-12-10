# RSLAPP Architecture

## Product direction
RSLAPP is a reusable modular Android foundation for independent products. A fork owns its application identity, branding, signing, release channel and selected features while sharing the core contracts and design system.

## Architecture layers
- `:app`: Android entry point, product shell and module navigation.
- `:core:module-api`: stable feature module contract.
- `:core:module-runtime`: module identity/dependency validation and resolution.
- `:core:designsystem`: shared Compose theme.
- `:core:ai-api`: provider/model-neutral AI contracts, including message attachments.
- `:core:ai-runtime`: OpenAI-compatible transport, model discovery and encrypted provider registry.
- `:feature:ai`: provider/model management and separate chat workspace.
- `:feature:home`, `:feature:settings`, `:feature:updates`: product shell features.

## Module behavior
The in-app Module Manager persists enabled feature IDs and controls navigation visibility. The module catalog validates IDs and dependencies. Runtime disabling hides a module and prevents navigation to it; it does not remove its compiled code from the APK. Build-time module selection is controlled by `PRODUCT_MODULES`; Gradle includes only selected feature projects and generates matching wrappers and module registration. CI tests both the full and minimal product configurations.

## Product identity
Set `PRODUCT_NAME`, `APP_ID`, `UPDATE_GITHUB_OWNER`, `UPDATE_GITHUB_REPOSITORY` and `UPDATE_CHANNEL` in the product's Gradle properties. Every fork must own a unique application ID, launcher branding and release signing key. Keep the application ID and signing key stable after the first public release.

## Build baseline
Kotlin + Jetpack Compose + Material 3; min API 26; compile SDK 37; target SDK 36; Java 17; AGP 9.5.3; Gradle 9.6.0.

## Release and update safety
All releases of one product must use the same protected signing key and increment versionCode. Never commit keystores or passwords. Updates use Android's package installer and require user confirmation. Never embed private GitHub tokens in the APK.
