# RSLAPP AI Core

The AI workspace has three independent layers:

1. **Provider registry** — multiple provider connections, each with its own Base URL, encrypted API key and model list.
2. **Model registry** — fetches models from the OpenAI-compatible `GET /models` endpoint; users can also add, rename and remove model IDs manually.
3. **Chat workspace** — chooses a provider and model per chat. The shared `AiClient` contract is the single entry point for future feature modules.

## Current transport support

The current adapter supports OpenAI Chat Completions-compatible services:
- `POST /chat/completions` for text and image input (image data URLs).
- `GET /models` for model discovery.
- Text, Markdown, CSV, JSON, XML, HTML, log and text-based PDF attachments are extracted and included in the prompt.
- Image attachments are sent as image content parts. The selected model/provider must support vision.

Model discovery depends on the provider exposing a compatible `/models` endpoint. If a provider hides that endpoint or uses another protocol, users can add model IDs manually. Anthropic Messages, Gemini native APIs, OpenAI Responses, streaming, tool calling, persistent chat history and provider-specific capability detection remain separate adapter milestones; they are not silently treated as OpenAI-compatible.

## Security

Provider profiles and API keys are encrypted together using AES-GCM with an Android Keystore key. This protects local-at-rest storage, but client-side credentials cannot be fully hidden from a device owner or a compromised device. High-value shared credentials should ultimately use a server-side proxy with authentication, quotas and audit controls.

## Current limitations

- Image and text/PDF document attachments are limited to 10 MiB per file.
- Scanned PDFs need OCR and are not currently extracted.
- Binary Office documents are not yet parsed.
- Chat history is currently held in memory and is lost when the chat screen/process is reset.
