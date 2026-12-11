# Changelog

## 1.0.2

- Add the کجا بره؟ integration hub as an optional feature module.
- Add multi-connection Custom HTTPS REST support with Bearer/API-key authentication.
- Encrypt connection records with Android Keystore AES-GCM.
- Expose internal integration action and event contracts.
- Preserve existing module selections while enabling the new feature for upgraded installations.
- Keep existing product identity and signing configuration for in-place APK updates.

## 0.7.0

- Finalize the MIT-licensed, fork-ready product foundation.
- Centralize product identity, branding, update destination and compile-time module selection.
- Mask API keys in the provider editor by default, with an explicit reveal control.
- Require HTTPS for AI provider requests and reject redirects to prevent credentials being forwarded to another endpoint.
- Enforce the 10 MiB attachment limit while streaming file reads, before the full file is allocated in memory.
- Correct and clarify AI Core documentation for encrypted single-thread chat history and current feature limitations.
- Keep the existing بفرس بره application ID and release signing identity so this version can update an existing installation.

## 0.6.0

- Expanded AI Core with OpenAI Chat Completions, Anthropic Messages and Google Gemini protocols.
- Added provider/model discovery, capability metadata, encrypted local chat history and compile-time module selection.
