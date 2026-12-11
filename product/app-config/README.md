# Product Configuration

This folder is the single source of truth for non-secret product identity.

Edit `product.properties` in each fork:

| Key | Purpose | Example |
|---|---|---|
| `product.name` | App display name | `My Product` |
| `product.applicationId` | Unique Android package ID | `com.example.myproduct` |
| `product.brand.primary` | Primary UI color as `#RRGGBB` or `#AARRGGBB` | `#315FE8` |
| `product.update.owner` | GitHub owner for public update checks | `your-account` |
| `product.update.repository` | GitHub repository for releases | `my-product` |
| `product.update.channel` | `stable` or `beta` | `stable` |
| `product.modules` | Comma-separated feature modules | `home,settings` |

Command-line Gradle properties override values in this file. For example:

```bash
./gradlew -PPRODUCT_MODULES=home,settings :app:assembleDebug
```

The `home` module is mandatory. Allowed feature IDs are `home`, `ai`, `updates`, and `settings`.

## Branding assets

The product name and primary color are read from this file. To replace the launcher artwork, replace the source vector assets in:

- `app/src/main/res/drawable/ic_befres_mark.xml`
- `app/src/main/res/drawable/ic_launcher_foreground.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`

Also update `app/src/main/res/values/colors.xml` for the adaptive icon background. Keep resource names stable so the manifest does not need editing.

## Versioning

Version name and code remain in `app/build.gradle.kts`:

- Increase `versionCode` for every published update.
- Set `versionName` to the human-readable release version.
- Publish a Git tag exactly matching `v<versionName>`.

## Secrets

Never put credentials in this file or in Git:

- API keys
- GitHub personal access tokens
- Keystore files or passwords

Configure release signing using GitHub Actions secrets documented in [Product Forking](../../docs/PRODUCT_FORKING.md). The parent repository's signing key must never be reused by an independent product.
