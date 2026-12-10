# RSLAPP

RSLAPP is a reusable, modular Android foundation for building independent Android products from GitHub forks.

## What is included

- Kotlin, Jetpack Compose and Material 3.
- Modular Gradle project and feature-module contract.
- Product configuration for app identity, application ID, brand color, update destination and compile-time module selection.
- Runtime module manager with dependency validation.
- Shared AI Core with OpenAI Chat Completions, Anthropic Messages and Google Gemini protocols.
- Provider/model management, supported model discovery, attachments and encrypted local chat transcript.
- Update Center with APK integrity, package identity and signing-certificate validation.
- GitHub Actions workflows for CI and signed GitHub Releases.

## Repository layout

| Path | Responsibility |
|---|---|
| `:app` | Android entry point and product shell |
| `:core:designsystem` | Shared Compose theme |
| `:core:module-api` | Feature module contract |
| `:core:module-runtime` | Module catalog and dependency resolution |
| `:core:ai-api` | Provider-neutral AI contracts |
| `:core:ai-runtime` | AI transport and credential encryption |
| `:feature:ai` | Optional AI chat and provider/model settings |
| `:feature:home` | Home screen |
| `:feature:settings` | Settings screen |
| `:feature:updates` | Update Center |
| `product/app-config/product.properties` | Product identity and build configuration |

## Build requirements

- JDK 17
- Android SDK 37
- Gradle Wrapper 9.6.0
- Android Gradle Plugin 9.5.3
- Minimum Android API 26

## Build a product

1. Fork this repository.
2. Edit `product/app-config/product.properties`.
3. Replace the launcher assets listed in [Product Configuration](product/app-config/README.md).
4. Set a unique application ID and configure a new signing key in your fork's GitHub Actions secrets.
5. Update `versionCode` and `versionName` in `app/build.gradle.kts`.
6. Push to `main` and confirm Android CI passes.
7. Create a tag matching the version, such as `v1.0.0`, to build and publish a signed APK.

The detailed checklist is in [docs/PRODUCT_FORKING.md](docs/PRODUCT_FORKING.md).

## Compile-time module selection

The `product.modules` property controls which feature projects are included in the APK. The `home` module is mandatory. Available IDs: `home`, `ai`, `updates`, and `settings`.

For example, set:

```properties
product.modules=home,settings
```

Or override it for one Gradle invocation:

```bash
./gradlew -PPRODUCT_MODULES=home,settings :app:assembleDebug
```

Runtime activation hides or shows features already included in the APK; it is not dynamic code loading or a security sandbox.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Module contract](docs/MODULE_CONTRACT.md)
- [AI Core](docs/AI_CORE.md)
- [Update Center](docs/UPDATE_CENTER.md)
- [Product configuration](product/app-config/README.md)
- [Product forking and release checklist](docs/PRODUCT_FORKING.md)

## License

This project is distributed under the MIT License. See [LICENSE](LICENSE).
