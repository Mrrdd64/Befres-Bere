# RSLAPP AI Core

The AI area is deliberately split into three responsibilities:

1. **Provider and model registry** — users can add, edit and remove multiple provider connections. Each provider owns a Base URL, API key and a list of model definitions. A model has a display name and the exact model ID sent to the provider.
2. **Chat workspace** — a separate screen selects a provider and one of its models for the current conversation.
3. **Shared AI API** — feature modules receive the provider-neutral `AiClient` contract and pass a provider/model selection. They do not implement their own HTTP clients or credential storage.

The first transport adapter supports OpenAI Chat Completions-compatible APIs. Other protocol adapters (Anthropic Messages, Gemini, Responses API, etc.) should be added behind the same contract or a capability-aware adapter registry, rather than assuming every provider is wire-compatible.

The provider/model registry and API keys are encrypted together using AES-GCM with an Android Keystore key. This protects local-at-rest storage, but client-side credentials cannot be fully hidden from a device owner or compromised device. High-value shared credentials should ultimately use a server-side proxy with authentication, quotas and audit controls.

Planned: provider-specific model discovery, protocol selection, streaming, conversation persistence, per-model capabilities, tool/function calling, multimodal inputs and per-module permissions.
