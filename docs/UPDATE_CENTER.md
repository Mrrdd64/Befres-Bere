# Update Center

## Product-specific configuration

The update screen receives an immutable `UpdateConfig` generated from Gradle product properties:

- `PRODUCT_NAME`
- `APP_ID` (unique Android application ID for each fork)
- `UPDATE_GITHUB_OWNER`
- `UPDATE_GITHUB_REPOSITORY`
- `UPDATE_CHANNEL` (`stable` or `beta`)

Defaults are for the parent RSLAPP repository. A fork must override these values in its own Gradle properties/build configuration before publishing. Do not put GitHub tokens in the APK; public Releases are read anonymously.

## Release manifest

Every GitHub Release must include `update.json` and exactly the APK named by its `apkName` field:

```json
{
  "versionCode": 4,
  "versionName": "0.4.0",
  "apkName": "RSLapp-v0.4.0.apk",
  "sha256": "<64 lowercase hexadecimal characters>",
  "changelog": "Release notes"
}
```

The tag must be `v<versionName>`. The updater validates the manifest, selected asset, HTTPS URL, downloaded SHA-256, APK package ID, APK version code, and signing certificate against the installed application before offering installation.

## Installation behavior

Android's package installer performs the final signature and package verification and requires user confirmation for ordinary apps. The updater does not attempt silent installation. Keep the product application ID and release signing key stable across updates.

## Download behavior

Downloads are streamed to the app cache, have a 250 MiB upper bound, report byte progress, and delete partial or invalid APKs. The app records up to ten distinct installed versions locally. This is a local observation history, not a server-side release audit log.

## Fork checklist

For each product fork:
1. Set a unique `applicationId`.
2. Set `PRODUCT_NAME`, `UPDATE_GITHUB_OWNER`, `UPDATE_GITHUB_REPOSITORY`, and `UPDATE_CHANNEL`.
3. Configure a unique protected signing key in that fork's GitHub Actions secrets.
4. Keep `versionCode` increasing and `versionName` aligned with release tag.
5. Publish the APK and manifest as assets in that product's own GitHub Release.
