# Product Forking Guide

This guide turns a clean GitHub fork into an independently branded Android product.

## 1. Create the fork

1. Open the Befres Bere repository on GitHub and select **Fork**.
2. Create the fork under the account or organization that will own the product.
3. Keep the upstream repository as the source for future improvements. Do not copy the parent product's signing credentials.

## 2. Configure product identity

Edit `product/app-config/product.properties`:

```properties
product.name=My Product
product.applicationId=com.example.myproduct
product.brand.primary=#315FE8
product.update.owner=YOUR_GITHUB_OWNER
product.update.repository=YOUR_REPOSITORY
product.update.channel=stable
product.modules=home,ai,updates,settings
```

Rules:

- `product.applicationId` must be globally unique and remain unchanged after publication.
- `product.update.owner` and `product.update.repository` must point to the fork's own public Releases repository.
- `product.update.channel` must be `stable` or `beta`.
- `product.modules` accepts `home`, `ai`, `updates`, and `settings`; `home` is always included.
- The primary color accepts `#RRGGBB` or `#AARRGGBB`.
- Gradle command-line properties override the values in the file.

## 3. Replace visual identity

Replace the existing launcher vector assets while preserving their resource names:

- `app/src/main/res/drawable/ic_befres_mark.xml`
- `app/src/main/res/drawable/ic_launcher_foreground.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- `app/src/main/res/values/colors.xml`

The app label and Compose primary color are read from `product.properties`. Check contrast for both light and dark themes after changing the primary color.

## 4. Set release version

In `app/build.gradle.kts`:

- Increase `versionCode` for every published APK.
- Set `versionName` to the release version.
- Create a Git tag exactly matching `v<versionName>`, e.g. `v1.0.0`.

Never reuse a versionCode that has already been published to users.

## 5. Generate a new signing key

Create a new upload/release keystore for this product and store it securely outside the repository. Do not reuse the Befres Bere parent's key. Back up the keystore and passwords in a secure password manager; losing the key can prevent in-place updates for installations signed with it.

Add these four GitHub Actions repository secrets under **Settings → Secrets and variables → Actions**:

| Secret | Value |
|---|---|
| `BEFRES_BERE_KEYSTORE_BASE64` | Base64-encoded keystore file |
| `BEFRES_BERE_STORE_PASSWORD` | Keystore password |
| `BEFRES_BERE_KEY_ALIAS` | Key alias |
| `BEFRES_BERE_KEY_PASSWORD` | Key password |

The workflow writes the decoded keystore only to the temporary GitHub Actions runner. Never commit a keystore, password, API key or personal access token.

## 6. Validate the fork

Push the configuration changes to `main`. GitHub Actions runs full and minimal product builds and unit tests. Both matrix jobs must pass before publishing.

The release workflow expects the four signing secrets above and runs when a version tag is pushed. It builds a signed APK, calculates SHA-256, creates `update.json`, and publishes both assets to the fork's GitHub Release.

## 7. Publish

After CI passes:

1. Verify the version in `app/build.gradle.kts`.
2. Create and push the matching tag, e.g. `v1.0.0`.
3. Wait for the **Product Release** workflow to complete.
4. Verify that the GitHub Release contains one APK and `update.json`.
5. Install the APK on a test device and verify that the Update Center points to this fork.
6. Test an update from that release to a higher version before distributing broadly.

## 8. Keep the fork maintainable

- Keep product-specific business logic in feature modules, not in shared core modules.
- Keep secrets out of Git and out of the APK.
- Keep application ID and signing key stable for the lifetime of the product.
- Review upstream changes before merging them into the product fork.
- Runtime module activation is a visibility/control feature, not a sandbox or dynamic feature downloader.

## License

Befres Bere is provided under the MIT License. Keep the copyright and license notice with redistributed copies. Your product's own name, artwork, credentials and signing key remain your responsibility.
