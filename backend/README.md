# Niko Backend

A thin, provider-agnostic AI gateway for the Niko Android app. It keeps your real provider
API key on the server (never in the APK), exposes an **OpenAI-compatible** streaming endpoint,
rate-limits requests, and reports basic usage. The app keeps working offline if this backend
is unavailable.

## Endpoints

| Method | Path                    | Purpose                                             |
|--------|-------------------------|-----------------------------------------------------|
| GET    | `/health`               | Liveness + whether an upstream key is configured    |
| GET    | `/metrics`              | Request/error counters + uptime                     |
| POST   | `/v1/chat/completions`  | OpenAI-compatible chat (SSE streaming or JSON)       |

The app points its **Niko Backend** provider at the base URL (e.g. `https://your-host`), and
calls `/v1/chat/completions` with the usual OpenAI body. If `NIKO_APP_TOKEN` is set, the app
must send `Authorization: Bearer <token>`.

## Run locally

```bash
cd backend
python -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env     # then edit .env and set OPENAI_API_KEY
set -a; . ./.env; set +a
uvicorn main:app --reload --port 8000
```

From the Android emulator, the host machine is reachable at `http://10.0.2.2:8000`
(the app's network-security config already allows cleartext to that host for testing).

## Configuration (environment variables)

| Variable            | Default                      | Notes                                         |
|---------------------|------------------------------|-----------------------------------------------|
| `OPENAI_BASE_URL`   | `https://api.openai.com/v1`  | Any OpenAI-compatible upstream                 |
| `OPENAI_API_KEY`    | — (required for chat)        | Your provider key; kept server-side            |
| `DEFAULT_MODEL`     | `gpt-4o-mini`                | Used when the app sends no model               |
| `NIKO_APP_TOKEN`    | — (optional)                 | If set, the app must present it                |
| `RATE_LIMIT_PER_MIN`| `30`                         | Per-IP sliding window                          |
| `REQUEST_TIMEOUT`   | `120`                        | Seconds for the upstream call                  |

Works with OpenAI, OpenRouter, Groq, Together, a local vLLM, or Ollama's OpenAI-compatible API
— just change `OPENAI_BASE_URL`, `OPENAI_API_KEY` and `DEFAULT_MODEL`.

## Deploy (free-tier friendly)

- **Render**: this folder includes `render.yaml`. Create a Blueprint, then set `OPENAI_API_KEY`
  as a secret env var in the dashboard.
- **Docker** (Fly.io, Railway, Cloud Run, etc.): `docker build -t niko-backend . && docker run -p 8000:8000 --env-file .env niko-backend`
- **Procfile** hosts: `web: uvicorn main:app --host 0.0.0.0 --port $PORT`

### Known limitations
- Free tiers sleep when idle — the first request after a nap can be slow.
- Rate limiting and usage counters are in-memory (per instance), reset on restart.
- Provider free quotas are finite; when a quota is exhausted the upstream returns an error
  (often HTTP 429) which is passed through to the app honestly — nothing is faked.
