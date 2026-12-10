# RSLAPP AI Core

- `:core:ai-api` defines provider-neutral request, message, response and client contracts.
- `:core:ai-runtime` implements the first OpenAI Chat Completions-compatible transport and encrypted credential storage.
- `:feature:ai` is the optional chat screen with editable provider name, Base URL, model ID and API key.

Other features should depend on `:core:ai-api` and receive an `AiClient` from the application composition root. They must not create their own provider connections or store credentials.

The initial adapter supports compatible gateways through a configurable Base URL and model ID. Streaming, provider model discovery, tool/function calling, multimodal inputs, structured output, per-module permissions, usage budgets and server proxy support are planned extensions.

API keys are encrypted with AES-GCM using a key held by Android Keystore. This protects local-at-rest storage, but cannot make a client-side key fully secret from a device owner or compromised device. High-value shared credentials should ultimately use a server-side proxy with authentication, quotas and audit controls.
