# بفرس بره Architecture

## Product direction

بفرس بره is a reusable modular Android foundation for independent products. A fork owns its application identity, branding, signing, release channel and selected features while sharing the core contracts and design system.

## Architecture layers

- `:app`: Android entry point, product shell and module navigation.
- `:core:module-api`: stable feature module contract.
- `:core:module-runtime`: module identity/dependency validation and resolution.
- `:core:designsystem`: shared Compose theme with product-configurable primary color.
- `:core:ai-api`: provider/model-neutral AI contracts, including message attachments.
- `:core:integration-api` and `:core:integration-runtime`: provider-neutral integration contracts, encrypted phone-local connection storage, custom REST actions and event bus.
- `:feature:koja-bere`: multi-connection integration hub and Custom REST configuration UI.
- `:core:ai-runtime`: multi-protocol AI transport, model discovery and encrypted provider registry.
- `:feature:ai`: provider/model management and separate chat workspace.
- `:feature:home`, `:feature:settings`, `:feature:updates`, `:feature:koja-bere`: product shell and integration features.

## Product configuration

The tracked source of product identity is `product/app-config/product.properties`. It defines:

- product display name;
- unique Android application ID;
- primary Compose brand color;
- GitHub owner/repository for public updates;
- stable or beta update channel;
- compile-time feature module selection.

Gradle command-line properties can override product-file values for temporary or CI-specific builds. Release workflows use the checked-in product file so a tagged release remains reproducible.

## Module behavior

The in-app Module Manager persists enabled feature IDs and controls navigation visibility. The module catalog validates IDs and dependencies. Runtime disabling hides a module and prevents navigation to it; it does not remove its compiled code from the APK. Build-time module selection is controlled by `product.modules`; Gradle includes only selected feature projects and generates matching wrappers and module registration. CI tests both the full and minimal product configurations.

## Build baseline

Kotlin + Jetpack Compose + Material 3; min API 26; compile SDK 37; target SDK 36; Java 17; AGP 9.5.3; Gradle 9.6.0.

## Release and update safety

Each product fork must own a unique application ID and protected signing key. All releases of one product must use the same signing key and increment versionCode. Never commit keystores or passwords. Updates use Android's package installer and require user confirmation. Never embed private GitHub tokens in the APK.
