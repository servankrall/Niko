# AI Providers & Backend Setup

Niko is **provider-independent**. The app talks to an `AIProvider` implementation
through a single streaming interface, so you can use the bundled FastAPI backend,
a hosted OpenAI-compatible API, or a local model server — without changing app
code.

```
AIProvider (domain/ai/AiTypes.kt)
  ├── id, displayName
  ├── isConfigured(): Boolean
  └── streamChat(request): Flow<AiStreamEvent>   // Token / Completed / Failed
```

Streaming uses **Server-Sent Events (SSE)** over raw OkHttp and is fully
cancellable, so "stop talking" / interruption takes effect immediately.

## Option A — OpenAI-compatible endpoint (direct)

Use any service that implements `POST /v1/chat/completions` with SSE streaming.

In **Settings → AI provider**:

1. Choose **OpenAI-compatible**.
2. **Base URL** — e.g. `https://api.openai.com/v1` (or your gateway/local server).
3. **Model** — e.g. `gpt-4o-mini`.
4. **API key** — stored in the Android Keystore, never in the APK.

The key lives **only** on the device, encrypted. This is the simplest path for a
single user.

## Option B — Niko backend (recommended for sharing)

Run the bundled FastAPI proxy so the **AI key stays server-side** and never
touches the phone. The app only needs the backend URL (and an optional app
token).

### 1. Configure and run the backend

```bash
cd backend
cp .env.example .env            # then edit .env
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000
```

`.env` keys:

| Variable | Meaning | Required |
|----------|---------|----------|
| `OPENAI_API_KEY` | Upstream provider key. **Keep this secret.** | yes (for AI) |
| `OPENAI_BASE_URL` | Upstream base URL. Default `https://api.openai.com/v1`. | no |
| `DEFAULT_MODEL` | Model id used when the app doesn't send one. | no |
| `NIKO_APP_TOKEN` | If set, the app must send `Authorization: Bearer <token>`. | no |
| `RATE_LIMIT_PER_MIN` | Per-IP request cap per minute. | no |
| `SEARCH_PROVIDER` | Real web-search provider for research mode: `tavily` or `brave`. Empty = research disabled. | no (for research) |
| `TAVILY_API_KEY` | Key for Tavily (`https://api.tavily.com`) when `SEARCH_PROVIDER=tavily`. | if using Tavily |
| `BRAVE_API_KEY` | Key for Brave Search (`https://api.search.brave.com`) when `SEARCH_PROVIDER=brave`. | if using Brave |
| `SEARCH_MAX_RESULTS` | Default number of sources to return (1–10). | no |

The backend is **honest about its state**:

- `GET /health` → `{"configured": false, ...}` when `OPENAI_API_KEY` is missing;
  also reports `"research_configured"` and the selected `"search_provider"`.
- `POST /v1/chat/completions` → **HTTP 503** with a clear message when it is not
  configured. It never returns a fake AI reply.
- `POST /v1/research` → **HTTP 503** when no search provider is configured. It never
  returns a fabricated search result.
- Over the rate limit → **HTTP 429**.

### Smart Research Mode (4.0 §6)

Research mode performs a **real web search** server-side so the search key never
reaches the phone. Enable it by setting `SEARCH_PROVIDER` and the matching key:

```bash
# Tavily (purpose-built for LLM research; also returns a grounded "answer")
SEARCH_PROVIDER=tavily
TAVILY_API_KEY=tvly-...

# …or Brave Web Search
SEARCH_PROVIDER=brave
BRAVE_API_KEY=...
```

The endpoint returns only what the search API actually found — a list of
`{title, url, snippet}` sources (and, for Tavily, its own `answer`). The app shows
those **real sources** as the primary result and, if a chat provider is configured,
adds an AI summary grounded strictly on them. Nothing is invented. With no search
provider configured, the app says research is unavailable and offers a browser
search instead — it does **not** fall back to an LLM making up links.

> Research runs **only** through the Niko backend (Option B), because that is where
> the search key lives. If you use a direct OpenAI-compatible provider (Option A)
> without a backend URL, research mode will tell you a backend is needed.

### 2. Deploy for free

The backend ships with `Dockerfile`, `render.yaml` and a `Procfile`, so it
deploys to free tiers (e.g. Render) with no code changes. Set `OPENAI_API_KEY`
as an environment variable in the host's dashboard — do **not** commit it.

### 3. Point the app at it

In **Settings → AI provider**:

1. Choose **Niko backend**.
2. **Backend URL** — e.g. `https://your-niko.onrender.com`.
3. **App token** — only if you set `NIKO_APP_TOKEN` on the server (stored in the
   Keystore).

## Behaviour when unconfigured or offline

| Situation | What Niko does |
|-----------|----------------|
| Provider = NONE | Honest message: configure a provider in Settings. Offline commands still work. |
| Provider set but no API key | Honest message naming what is missing. |
| No network, question needs AI | Honest message that internet is required; offline commands still work. |
| Backend reachable but returns 503 | Surfaces the backend's real error, not a fake answer. |
| Research with no backend URL | Research screen says a backend is needed; offers a browser search. |
| Research backend up but no search provider | Honest "not configured" message; offers a browser search. No fabricated sources. |

This is deliberate: Niko never invents an answer or claims success it cannot
verify.

## Local development against the backend

For an emulator talking to a backend on your host machine, use `http://10.0.2.2:8000`.
Cleartext traffic is allowed **only** for `10.0.2.2`, `127.0.0.1` and `localhost`
via `res/xml/network_security_config.xml`; all other traffic must be HTTPS.
