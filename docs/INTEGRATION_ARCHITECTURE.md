# Integration Architecture — کجا بره؟

## Product decisions
- Event reception runs on the Android phone; no user-hosted backend is assumed.
- Every provider has its own management page and can hold multiple independent connections.
- Provider is a protocol adapter; Connection is one configured account or endpoint.
- Feature modules consume only the stable internal IntegrationClient API.
- Provider catalog availability and capabilities must describe implemented behavior, not merely UI presence.
- Each field must have contextual help describing its purpose, source, format, example and security notes.

## Version 1.0.3 target
- Provider catalog: Telegram, Bale, Instagram, WhatsApp, Email, Website and SMS, plus Custom REST.
- Independent provider pages with create, list, edit, delete, enable/disable and supported connection tests.
- Encrypted credential storage remains based on the existing Android Keystore AES-GCM key.
- Incoming event adapters must run on-device and publish normalized events through the internal event bus.
- Outbound text and media actions are capability-gated per provider.
- Provider-specific setup guides and field-level help.
- Preserve the existing application ID, release signing key and 1.0.2 encrypted-connection compatibility.

## Implemented in this branch so far
- A truthful provider catalog with per-provider availability and capability metadata.
- Backward-compatible optional connection configuration JSON.
- Telegram and Bale Bot API adapters for getMe, sendMessage and supported media methods. Media must be referenced by a file_id or a publicly reachable URL; local multipart upload is not implemented.
- Telegram and Bale getUpdates long polling (up to 20 seconds per request) that normalizes updates into internal IntegrationEvent records and persists the next update offset per connection.
- Meta Graph outbound adapters for WhatsApp Cloud API and Instagram Messaging API. They support text/media payloads accepted by the official send endpoints and bearer-token authentication. Incoming messages are not advertised because Meta requires public webhooks; a phone-only app cannot host those endpoints directly.\n- A bounded, encrypted pending-event queue with explicit acknowledgement so events received by background work are not lost when no feature module is actively collecting the in-process flow. Consumers should read `pendingEvents()` on startup and call `acknowledgeEvents(ids)` only after processing. When the queue is full, publishing fails without discarding older events; Telegram does not advance its update offset, allowing the update to be retried after consumers free queue capacity.
- Website REST supports configurable event polling: HTTPS Events URL, response-array key, event ID field and cursor query parameter; events are normalized into the durable internal queue.
- Existing Custom HTTPS REST adapter retained.
- Other providers are listed with their real prerequisites and explicitly marked as requiring adapter work or external configuration; they are not falsely reported as operational.

## Android delivery constraints
- Telegram getUpdates and webhooks are mutually exclusive. This phone-side implementation uses getUpdates and therefore requires that no webhook is configured for the bot.
- Telegram polling runs quickly while its provider page is open and is also scheduled in the background through WorkManager at Android’s minimum 15-minute periodic interval. Background execution can be delayed by Doze, battery optimization and network constraints; this is best-effort delivery, not real-time push.
- Public webhook delivery from Meta products or websites requires a public HTTPS endpoint. A phone without a reachable public endpoint cannot directly receive those webhooks. A polling/realtime provider-supported alternative or a relay would be required.

## Provider notes
- Telegram: official Bot API.
- Bale: official Bot API at `https://tapi.bale.ai/bot<token>/METHOD_NAME`; supports GET/POST, JSON parameters except file uploads, getUpdates long polling and the documented send methods. Polling and webhooks are mutually exclusive. Local multipart file upload is not implemented.
- Instagram and WhatsApp: outbound send adapters use the official Meta Graph API and bearer tokens. Account eligibility, app review, permissions, recipient consent and messaging-window policies apply. Incoming events and delivery status require a public HTTPS webhook endpoint; no phone-hosted webhook is claimed.
- Email: SMTP outbound supports SSL on port 465 or required STARTTLS on 587. IMAP inbound uses TLS on port 993 and UID-based polling; attachments are not downloaded. Provider hostnames, username and App Password are configured per connection.
- Website: HTTPS REST outbound and configurable cursor-based event polling. The remote API must return a JSON array (directly or under the configured array key) and accept the configured cursor query parameter; no inbound webhook is hosted by the phone.
- SMS: an internet SMS gateway is distinct from sending through the phone SIM. The generic HTTPS adapter is configurable per vendor; inbound SMS and delivery receipts are not claimed without a vendor-specific API.

## Security
- Stable-channel update checks fetch `update.json` through GitHub's `releases/latest/download` route to avoid unauthenticated REST API rate-limit responses (including HTTP 403). Beta checks still use the Releases API.
- Credentials are encrypted at rest using the existing Android Keystore key.
- Never write tokens, passwords or API keys to logs.
- Reject non-HTTPS endpoints and URL user-info for Custom REST.
- Provider adapters are trusted in-process code, not a sandbox.
