# Configuration & Settings

All configuration lives in the in-app **Settings** screen and is stored locally
with **DataStore** (preferences). Secrets (API keys, backend tokens) are stored
separately and encrypted with the **Android Keystore**, never in plain DataStore
and never in the APK.

## Settings reference

| Setting | What it does | Default |
|---------|--------------|---------|
| **Assistant name** | Display name Niko uses for itself. | `Niko` |
| **User name** | How Niko addresses you. | empty |
| **Voice (TTS)** | Picks among the Turkish voices your device's TTS engine reports. | system default |
| **Speech rate** | Speed of spoken replies. | 1.0× |
| **Response length** | SHORT / MEDIUM / LONG hint passed to the AI persona. | MEDIUM |
| **Personality** | WITTY / PROFESSIONAL / WARM tone for the persona. | WITTY |
| **Language** | UI/voice language. Turkish is the primary target. | Turkish |
| **Theme** | Force dark (recommended for the orb) or follow system. | Dark |
| **AI provider** | NONE / Niko backend / OpenAI-compatible. See below. | NONE |
| **Offline mode** | Forces Niko to stay offline even with a network. | off |
| **Wake word ("Hey Niko")** | Always-listening mode (microphone foreground service). Wakes the screen over the lock screen on detection. Requires a one-time mic permission. | **on** |
| **Notifications** | Master toggle for reminder notifications. | on |

> **Wake word:** when enabled, Niko listens for "Hey Niko" via a foreground
> service and shows a persistent notification. It is battery-heavy and may need a
> network connection on some devices. See
> [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) for the trade-offs. Push-to-talk
> works regardless.

> Changing the voice, rate and personality takes effect on the **next** spoken
> reply. The theme change applies immediately.

## AI provider configuration

The provider is **NONE** until you choose one. With NONE (or any unconfigured
provider), Niko answers conversational questions with an honest message asking
you to configure a provider — it does not fabricate answers. Offline commands
still work.

Two provider types are supported:

1. **OpenAI-compatible (easiest — no server to run)** — any endpoint that
   implements `POST /v1/chat/completions` with SSE streaming (Groq, OpenAI,
   OpenRouter, local LLM servers, compatible gateways). The screen offers
   **one-tap presets** (Groq / OpenRouter / OpenAI): tap one to fill the base URL
   and a starting model, then paste **your own** API key. The key is stored
   encrypted in the Android Keystore, never in the APK.
   - **Fastest free start:** choose *OpenAI-uyumlu* → tap **Groq** → get a free key
     at `console.groq.com/keys` → paste it. That's the whole setup; no backend.
   - Preset model ids are just starting points; providers rename/retire models
     over time (Groq, for example, dropped `llama-3.3-70b-versatile`). If chat
     reports "model does not exist", tap **"Modelleri getir"** to pull the
     provider's current list with your key and tap a model that actually exists.
2. **Niko backend (advanced — your own server)** — point the app at your deployed
   FastAPI service (see [AI_PROVIDERS.md](AI_PROVIDERS.md)). The AI key stays on
   the server, never on the phone. More private, but you must host the server.

### Smart Research Mode

The **Araştırma** screen does a real web search and shows the real sources it finds.
Because real search needs an API key that must stay server-side, research runs only
through the **Niko backend** configured with a search provider (`SEARCH_PROVIDER` +
key — see [AI_PROVIDERS.md](AI_PROVIDERS.md)). There is **no research key in the app
or in Settings**. With no backend URL, or a backend without a search provider, the
screen says research is unavailable and offers a one-tap browser search; it never
fabricates sources.

### Where secrets go

| Secret | Stored as | Location |
|--------|-----------|----------|
| OpenAI-compatible API key | `SecureStore` key `API_KEY` | Android Keystore (AES/GCM) |
| Backend auth token | `SecureStore` key `BACKEND_TOKEN` | Android Keystore (AES/GCM) |
| Search provider key (Tavily/Brave) | backend env var, **server-side only** | never on the device / never in the APK |

Clearing a secret in Settings wipes it from the Keystore. Secrets are never
logged — the OkHttp logging interceptor is set to `BASIC` and only in debug
builds.

## Memory management

The **Memory** screen lets you view, add, edit and delete what Niko remembers
(profile facts, preferences, projects, goals, notes). Niko does **not**
auto-store sensitive information; durable facts are added through the memory
screen or explicit "not al" / "aklında tut" commands.

## Resetting

- **Clear a secret:** Settings → provider section → clear field.
- **Delete memories:** Memory screen → delete individual entries.
- **Full reset:** uninstall the app (wipes the Room DB, DataStore and Keystore
  entries for `com.niko.ai`).
