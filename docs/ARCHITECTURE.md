# RSLAPP Architecture

## Product direction
RSLAPP is the reusable parent platform for creating multiple Android applications through GitHub forks. Each product fork owns its identity, branding, signing, versioning and selected feature modules while reusing the shared core.

Feature modules are compiled into the product APK. Runtime activation controls availability and navigation; it does not dynamically download or load executable code.

## Architecture layers
- `:app`: Android entry point and product shell.
- `:core:module-api`: stable contract implemented by feature modules.
- `:core:module-runtime`: module identity/dependency validation and resolution.
- `:core:designsystem`: shared Compose theme.
- `:core:ai-api`: provider-neutral AI contracts shared by modules.
- `:core:ai-runtime`: AI transport and secure credential storage.
- `:feature:ai`: optional chat UI and provider/model configuration.
- `:feature:*`: independently scoped product capabilities.
- `:product/app-config`: product-owned configuration placeholder.

## AI platform
AI API/runtime are shared infrastructure; the chat screen is optional. Modules receive the common `AiClient` contract from the app composition root. The first adapter supports OpenAI Chat Completions-compatible providers with configurable Base URL, model ID and API key. Credentials are encrypted at rest using Android Keystore. See [AI_CORE.md](AI_CORE.md).

## Module contract
Every feature implements `AppModule` and exposes `ModuleMetadata`: stable id, version, title, optional description, dependency ids and default activation preference. The Compose `Content()` function is the module UI entry point. The catalog rejects duplicate ids, missing dependencies and dependency cycles. See [MODULE_CONTRACT.md](MODULE_CONTRACT.md).

## Product fork rules
Each fork must set a unique Android `applicationId`, display name, launcher icon, signing key, version code, product branding and module selection. Keep shared core code free of product-specific credentials and business logic. A fork should include only the feature modules it needs in Gradle settings and app dependencies.

## Build baseline
- Kotlin + Jetpack Compose + Material 3.
- Minimum Android API 26; compile SDK 37; target SDK 36.
- Java 17; Android Gradle Plugin 9.5.3; Gradle 9.6.0.
- AndroidX Activity Compose 1.13.0.

## Release and update safety
Keep application ID stable after first release. Sign all releases of one product with the same protected signing key and increment versionCode. Never commit keystores or passwords. Updates use a public distribution endpoint and Android's official package installer; private GitHub access tokens must never be embedded in the app.
