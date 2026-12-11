# Release 1.0.2

## Added
- New modular feature: کجا بره؟
- Multi-account connection model: multiple independent connections can be created for the same provider.
- Custom HTTPS REST connection editor.
- GET, POST, PUT and DELETE actions.
- Bearer token and API-key authentication.
- Custom JSON headers and request bodies.
- Encrypted connection storage backed by Android Keystore AES-GCM.
- Internal integration API for outbound actions and event subscriptions.
- Additive migration that enables the new module for existing installations without resetting previously enabled modules.

## Scope note
This release ships the integration foundation and Custom outbound REST actions. External inbound event adapters, polling workers, and service-specific providers are staged for subsequent releases.
