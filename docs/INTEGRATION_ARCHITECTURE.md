# Integration Architecture — کجا بره؟

## Product decisions
- Event reception runs on the Android phone only.
- Custom integration has a graphical editor and advanced HTTP/JSON settings.
- The internal API exposes both events and outbound actions.
- One provider can have multiple independent connections/accounts.
- Automation logic belongs to consuming feature modules, not this integration hub.

## Boundaries
- Provider: protocol/driver implementation (for example, Custom HTTP).
- Connection: one configured account or endpoint under a provider.
- Integration API: stable contract consumed by other feature modules.
- Runtime: encrypted local connection storage, provider registry, action execution and event bus.
- Feature: user interface for managing providers and connections.

## Version 1.0.2 scope
- Multi-connection data model.
- Android Keystore AES-GCM encryption for stored connection records.
- Custom HTTPS REST outbound requests using GET, POST, PUT and DELETE.
- Bearer and API-key authentication, custom JSON headers and JSON request bodies.
- Redirects are disabled; only HTTPS endpoints are accepted.
- Internal event contract and in-process event bus.
- Inbound provider adapters and background polling are not yet shipped. They must be implemented per provider and must obey Android background-execution limits.

## Security
- Credentials are encrypted at rest using an Android Keystore key.
- HTTP redirects are disabled to avoid forwarding credentials to a different host.
- URL user-info is rejected and non-HTTPS URLs are rejected.
- Sensitive values must not be written to logs.
- Providers are trusted in-process code, not a sandbox.
