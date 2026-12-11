# بفرس بره AI Core

The AI workspace is split into three layers:

1. **Provider registry** — multiple independent provider connections, each with a protocol, API root, encrypted API key and model list.
2. **Model registry** — automatic discovery where the provider exposes a supported models endpoint, plus manual model IDs and editable capability metadata.
3. **Chat workspace** — selects a provider and model independently. Future feature modules use the shared `AiClient` contract rather than storing API keys themselves.

## Supported API protocols

| Protocol | Request | Model discovery | Authentication |
|---|---|---|---|
| OpenAI Chat Completions | `POST /chat/completions` | `GET /models` | Bearer token |
| Anthropic Messages | `POST /messages` | `GET /models?limit=100` | `x-api-key` + `anthropic-version` |
| Google Gemini | `POST /models/{model}:generateContent` | `GET /models` (filters for `generateContent`) | API key query parameter |

Provider Base URL is the API root. API requests require HTTPS; plaintext HTTP endpoints are rejected before credentials are sent. Presets are included for OpenAI, APIEx Cloud, OpenRouter, DeepSeek, Groq, Together AI, Anthropic and Gemini. APIEx Cloud uses its documented OpenAI-compatible base URL `https://apiex.cloud/api/v1`; its model catalogue can expose input modalities and context length through the model list response. Custom OpenAI-compatible endpoints can be added manually. Presets only fill the protocol and endpoint; a valid API key, account access and model availability are still required.

Model discovery is protocol-specific. If a provider does not expose the relevant endpoint or the account cannot access it, models can be added manually with the exact API model ID. The app does not silently treat Anthropic or Gemini as OpenAI-compatible.

## Attachments

- Images are encoded and sent using each protocol's native image content format.
- Text, Markdown, CSV, JSON, XML, HTML and log files are extracted and included as text.
- Text-based PDFs are extracted with PDFBox Android.
- Per-file size is limited to 10 MiB.
- Scanned PDFs require OCR and are not currently extracted.
- Binary Office documents are not yet parsed.

Image support still depends on the selected model and provider. The model's vision/tools flags are user-editable metadata; they are not yet verified by a provider capability endpoint. The tools flag does not mean function/tool execution is implemented.

## Chat history

The chat screen restores one encrypted local transcript across app restarts. It stores the latest 100 messages using AES-GCM with a separate Android Keystore key. Text extracted from attachments is retained; raw image/binary attachment bytes are deliberately not persisted. A clear-history control deletes the local transcript. This is a single persistent conversation, not yet a multi-thread conversation manager.

## Security

Provider profiles and API keys are encrypted together using AES-GCM with an Android Keystore key. The chat transcript uses a separate Keystore key. This protects local-at-rest storage, but client-side credentials cannot be fully hidden from a device owner or a compromised device. APIEx's own documentation explicitly advises against embedding its key in client-side code; use a dedicated restricted key with model allow-list and spend limits for testing, and a server-side proxy with authentication, quotas and audit controls for production. Gemini authentication uses an API-key query parameter as required by its API; HTTPS is enforced, but a server-side proxy is preferable for production.

## Current limitations and next milestones

- Chat history is one encrypted local conversation (latest 100 messages); multiple named threads and conversation switching are not implemented.
- Streaming responses are not implemented yet.
- Function/tool calling and execution are not implemented yet.
- Capability flags can be populated from model-list metadata when a provider returns it (for example APIEx Cloud); otherwise they remain manual metadata and are not independently verified.
- Provider-specific custom headers and OAuth flows are not implemented.
- Gemini and Anthropic model discovery currently reads the first response page only.
- OCR and binary Office extraction remain future work.
