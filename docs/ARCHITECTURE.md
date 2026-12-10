# RSLAPP Architecture

## Product direction
RSLAPP is the reusable parent platform for creating multiple Android applications through GitHub forks. Each product fork owns its identity, branding, signing, versioning and selected feature modules while reusing shared core modules.

Feature modules are compiled into the product APK. Runtime activation controls availability and navigation; it does not dynamically download or load executable code.

## Architecture layers
- `:app`: Android entry point and product shell.
- `:core:module-api`: stable contract implemented by feature modules.
- `:core:module-runtime`: module identity/dependency validation and resolution.
- `:core:designsystem`: shared Compose theme.
- `:core:ai-api`: provider/model-neutral AI contracts shared by modules.
- `:core:ai-runtime`: transport adapter and encrypted provider/model registry.
- `:feature:ai`: AI landing, provider/model management and separate chat workspace.
- `:feature:*`: independently scoped product capabilities.
- `:product/app-config`: product-owned configuration placeholder.

## AI platform
Provider management, model management and chat are separate responsibilities. Each provider stores its own Base URL, API key and model list. Chat chooses a provider and model. Other modules use the shared `AiClient` API. See [AI_CORE.md](AI_CORE.md).

## Module contract
Every feature implements `AppModule` and exposes `ModuleMetadata`: stable id, version, title, optional description, dependency ids and default activation preference. The Compose `Content()` function is the module UI entry point. The catalog rejects duplicate ids, missing dependencies and dependency cycles. See [MODULE_CONTRACT.md](MODULE_CONTRACT.md).

## Product fork rules
Each fork must set a unique Android `applicationId`, display name, launcher icon, signing key, version code, product branding and module selection. Keep shared core code free of product-specific credentials and business logic.

## Build baseline
Kotlin + Jetpack Compose + Material 3; min API 26; compile SDK 37; target SDK 36; Java 17; AGP 9.5.3; Gradle 9.6.0.

## Release and update safety
Keep application ID stable after first release. Sign all releases of one product with the same protected signing key and increment versionCode. Never commit keystores or passwords. Updates use Android's official package installer; private GitHub tokens must never be embedded in the app.
