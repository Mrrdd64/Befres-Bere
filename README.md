# RSLAPP

RSLAPP is a reusable modular Android foundation for creating independent products through GitHub forks.

## Current foundation
- Kotlin, Jetpack Compose and Material 3.
- Modular Gradle project and feature-module contract.
- Home, Settings, Update Center and optional AI Chat.
- Multi-protocol AI Core: OpenAI-compatible Chat Completions, Anthropic Messages and Google Gemini generateContent.
- Provider presets (including APIEx Cloud), automatic model discovery where supported, custom models and editable capability/context metadata.
- Image, text and PDF attachments, plus an encrypted local chat transcript.
- Persistent in-app feature activation manager with dependency validation.
- Product-specific application ID and branded adaptive launcher icon.
- Android Keystore-backed encryption for AI API keys and local chat history.
- GitHub Actions Android build and test workflow.

## Modules
| Module | Responsibility |
|---|---|
| `:app` | Android entry point and product shell |
| `:core:designsystem` | Shared Compose theme |
| `:core:module-api` | Feature module contract |
| `:core:module-runtime` | Module catalog and dependency resolution |
| `:core:ai-api` | Provider-neutral AI contract |
| `:core:ai-runtime` | AI transport and credential encryption |
| `:feature:ai` | Optional AI chat and provider/model settings |
| `:feature:home` | Home screen |
| `:feature:settings` | Settings screen |
| `:feature:updates` | Update Center |

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/MODULE_CONTRACT.md](docs/MODULE_CONTRACT.md) and [docs/AI_CORE.md](docs/AI_CORE.md).

## Build requirements
Android Studio compatible with AGP 9.5.x, JDK 17, Android SDK 37 and Gradle 9.6.0. Minimum Android version is 8.0 (API 26).

## Product fork rules
Set `APP_ID` and `PRODUCT_NAME`, and use a unique application ID, app name, icon and signing key for each product. Runtime toggles hide included features. Compile-time selection uses the Gradle property `PRODUCT_MODULES`; omitted feature modules are excluded from the APK. Keep credentials out of source control. Example: `PRODUCT_MODULES=home,settings` builds without the AI and Updates feature modules. `home` is always included. Runtime activation is not a dynamic code loader or security sandbox.
