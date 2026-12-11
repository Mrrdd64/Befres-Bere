# Update Center

## Product-specific configuration

The update screen receives an immutable `UpdateConfig` generated from product configuration:

- `product.name`
- `product.applicationId` (unique Android application ID for each fork)
- `product.update.owner`
- `product.update.repository`
- `product.update.channel` (`stable` or `beta`)

The source of truth is `product/app-config/product.properties`. Public Releases are read anonymously; do not put GitHub tokens in the APK.

## Release manifest

Every GitHub Release must include `update.json` and the APK named by its `apkName` field:

```json
{
  "versionCode": 1,
  "versionName": "1.0.0",
  "apkName": "Befres-Bere-v1.0.0.apk",
  "sha256": "<64 lowercase hexadecimal characters>",
  "changelog": "Release notes"
}
```

The tag must be `v<versionName>`. The updater validates the manifest, selected asset, HTTPS URL, downloaded SHA-256, APK package ID, APK version code, and signing certificate against the installed application before offering installation.

## Installation behavior

Android's package installer performs the final signature and package verification and requires user confirmation for ordinary apps. The updater does not attempt silent installation. Keep the product application ID and release signing key stable across updates.

## Download behavior

Downloads are streamed to the app cache, have a 250 MiB upper bound, report byte progress, and delete partial or invalid APKs. The app records up to ten distinct installed versions locally. This is a local observation history, not a server-side release audit log.

## Release secrets

Each fork must configure a new signing key using the following repository secrets:

- `BEFRES_BERE_KEYSTORE_BASE64`
- `BEFRES_BERE_STORE_PASSWORD`
- `BEFRES_BERE_KEY_ALIAS`
- `BEFRES_BERE_KEY_PASSWORD`

Do not reuse the parent repository's key. Do not commit credentials.
