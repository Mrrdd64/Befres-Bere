# RSLAPP Module Contract

## Purpose

RSLAPP is the reusable parent platform for building multiple Android applications.
A product is created by forking the parent repository, setting its product identity,
and selecting the feature modules that should be compiled into that product's APK.

Modules are **compiled into the APK**. This architecture does not download executable
modules at runtime and does not use dynamic code loading.

## Module API

Every feature module implements `AppModule` from `:core:module-api`:

- `metadata.id`: stable, globally unique identifier using lowercase dot-separated names.
- `metadata.version`: module-owned version string.
- `metadata.title` and `description`: user-facing metadata.
- `metadata.dependencies`: ids of other modules required by this module.
- `metadata.enabledByDefault`: initial activation preference for a new product install.
- `Content()`: the module's Compose UI entry point.

Example:

```kotlin
class ReportsModule : AppModule {
    override val metadata = ModuleMetadata(
        id = "reports.dashboard",
        version = "1.0.0",
        title = "گزارش‌ها",
        dependencies = setOf("accounts.core")
    )

    @Composable
    override fun Content() {
        ReportsScreen()
    }
}
```

## Runtime rules

- A module id must never be reused for a different capability.
- Duplicate ids are rejected.
- Missing dependencies and dependency cycles are rejected.
- Enabling a module automatically includes its required dependencies.
- Modules are resolved in dependency-first order.
- A module can be omitted from a product by removing its Gradle project dependency
  and registration; merely disabling a module does not remove its code from the APK.

## Product fork rules

Each fork must own its application id, display name, icon, signing key, version code,
product configuration, and module selection. The parent core must not contain product-
specific credentials, API tokens, branding, or business rules.

Keep module APIs backward-compatible where possible. If a breaking contract change is
required, document it and migrate all modules in the same commit.

## Security boundary

Modules are trusted code compiled by the product owner. Runtime activation is a UI/
capability selection mechanism, not a sandbox. Never treat a module as isolated from
the permissions and process privileges of the host application.
