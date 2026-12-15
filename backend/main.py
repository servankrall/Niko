"""
Niko backend — a thin, provider-agnostic AI gateway.

Responsibilities (Part 13):
  * Hold the real provider API key server-side (never in the APK).
  * Expose an OpenAI-compatible POST /v1/chat/completions that streams SSE.
  * Rate limit, monitor usage, and handle upstream errors honestly.
  * Be deployable on a free tier; the Android app keeps working locally if this is down.

The app talks to this with the exact same shape as any OpenAI-compatible endpoint, so the
same client adapter is reused. This service adds NO fake data: if it is not configured with
an upstream key it says so with a clear 503.
"""
from __future__ import annotations

import os
import time
from collections import defaultdict, deque
from typing import Deque, Dict, List, Optional

import httpx
from fastapi import FastAPI, Header, HTTPException, Request
from fastapi.responses import JSONResponse, StreamingResponse
from pydantic import BaseModel

# --------------------------------------------------------------------------------------
# Configuration (environment only — no secrets in source)
# --------------------------------------------------------------------------------------
OPENAI_BASE_URL = os.environ.get("OPENAI_BASE_URL", "https://api.openai.com/v1").rstrip("/")
OPENAI_API_KEY = os.environ.get("OPENAI_API_KEY", "")
DEFAULT_MODEL = os.environ.get("DEFAULT_MODEL", "gpt-4o-mini")
NIKO_APP_TOKEN = os.environ.get("NIKO_APP_TOKEN", "")  # optional app->backend auth
RATE_LIMIT_PER_MIN = int(os.environ.get("RATE_LIMIT_PER_MIN", "30"))
REQUEST_TIMEOUT = float(os.environ.get("REQUEST_TIMEOUT", "120"))

# Smart Research Mode (4.0 §6) — real web search, keys held server-side.
# SEARCH_PROVIDER selects a real search API: "tavily" or "brave". Leave it empty to keep
# research disabled; the endpoint then returns an honest 503 instead of any fabricated result.
SEARCH_PROVIDER = os.environ.get("SEARCH_PROVIDER", "").strip().lower()
TAVILY_API_KEY = os.environ.get("TAVILY_API_KEY", "")
BRAVE_API_KEY = os.environ.get("BRAVE_API_KEY", "")
SEARCH_MAX_RESULTS = int(os.environ.get("SEARCH_MAX_RESULTS", "5"))


def _research_configured() -> bool:
    """True only when a real search provider is selected AND its key is present."""
    if SEARCH_PROVIDER == "tavily":
        return bool(TAVILY_API_KEY)
    if SEARCH_PROVIDER == "brave":
        return bool(BRAVE_API_KEY)
    return False

app = FastAPI(title="Niko Backend", version="1.0.0")

# --------------------------------------------------------------------------------------
# Usage + rate limiting (in-memory; fine for a single free-tier instance)
# --------------------------------------------------------------------------------------
_requests: Dict[str, Deque[float]] = defaultdict(deque)
_usage = {
    "chat_requests": 0,
    "chat_errors": 0,
    "research_requests": 0,
    "research_errors": 0,
    "started_at": time.time(),
}


def _client_ip(request: Request) -> str:
    fwd = request.headers.get("x-forwarded-for")
    if fwd:
        return fwd.split(",")[0].strip()
    return request.client.host if request.client else "unknown"


def _rate_limited(ip: str) -> bool:
    now = time.time()
    window = _requests[ip]
    while window and now - window[0] > 60.0:
        window.popleft()
    if len(window) >= RATE_LIMIT_PER_MIN:
        return True
    window.append(now)
    return False


def _check_app_token(authorization: Optional[str]) -> None:
    if not NIKO_APP_TOKEN:
        return  # app auth disabled
    expected = f"Bearer {NIKO_APP_TOKEN}"
    if authorization != expected:
        raise HTTPException(status_code=401, detail="Invalid or missing app token.")


# --------------------------------------------------------------------------------------
# Schemas
# --------------------------------------------------------------------------------------
class ChatMessage(BaseModel):
    role: str
    content: str


class ChatRequest(BaseModel):
    model: Optional[str] = None
    messages: List[ChatMessage]
    temperature: float = 0.7
    max_tokens: int = 700
    stream: bool = True


class ResearchRequest(BaseModel):
    query: str
    max_results: int = SEARCH_MAX_RESULTS


# --------------------------------------------------------------------------------------
# Endpoints
# --------------------------------------------------------------------------------------
@app.get("/")
def root():
    return {"service": "niko-backend", "version": "1.0.0", "docs": "/docs"}


@app.get("/health")
def health():
    return {
        "status": "ok",
        "configured": bool(OPENAI_API_KEY),
        "model": DEFAULT_MODEL,
        "upstream": OPENAI_BASE_URL,
        "app_token_required": bool(NIKO_APP_TOKEN),
        "research_configured": _research_configured(),
        "search_provider": SEARCH_PROVIDER or None,
    }


@app.get("/metrics")
def metrics():
    uptime = int(time.time() - _usage["started_at"])
    return {**{k: v for k, v in _usage.items() if k != "started_at"}, "uptime_seconds": uptime}


@app.post("/v1/chat/completions")
async def chat_completions(
    body: ChatRequest,
    request: Request,
    authorization: Optional[str] = Header(default=None),
):
    _check_app_token(authorization)

    ip = _client_ip(request)
    if _rate_limited(ip):
        raise HTTPException(status_code=429, detail="Rate limit exceeded. Try again shortly.")

    if not OPENAI_API_KEY:
        # Honest, actionable failure — never a fake answer.
        return JSONResponse(
            status_code=503,
            content={
                "error": "Backend not configured: OPENAI_API_KEY is missing. "
                "Set it in the environment to enable AI chat."
            },
        )

    payload = {
        "model": body.model or DEFAULT_MODEL,
        "messages": [m.model_dump() for m in body.messages],
        "temperature": body.temperature,
        "max_tokens": body.max_tokens,
        "stream": body.stream,
    }
    headers = {
        "Authorization": f"Bearer {OPENAI_API_KEY}",
        "Content-Type": "application/json",
        "Accept": "text/event-stream" if body.stream else "application/json",
    }
    url = f"{OPENAI_BASE_URL}/chat/completions"

    _usage["chat_requests"] += 1

    if not body.stream:
        try:
            async with httpx.AsyncClient(timeout=REQUEST_TIMEOUT) as client:
                resp = await client.post(url, headers=headers, json=payload)
            if resp.status_code != 200:
                _usage["chat_errors"] += 1
                raise HTTPException(status_code=resp.status_code, detail=resp.text[:500])
            return JSONResponse(content=resp.json())
        except httpx.HTTPError as exc:
            _usage["chat_errors"] += 1
            raise HTTPException(status_code=502, detail=f"Upstream connection error: {exc}") from exc

    # Streaming passthrough of OpenAI-style SSE chunks.
    client = httpx.AsyncClient(timeout=REQUEST_TIMEOUT)
    upstream = client.build_request("POST", url, headers=headers, json=payload)
    try:
        resp = await client.send(upstream, stream=True)
    except httpx.HTTPError as exc:
        _usage["chat_errors"] += 1
        await client.aclose()
        raise HTTPException(status_code=502, detail=f"Upstream connection error: {exc}") from exc

    if resp.status_code != 200:
        detail = (await resp.aread()).decode(errors="replace")[:500]
        await resp.aclose()
        await client.aclose()
        _usage["chat_errors"] += 1
        raise HTTPException(status_code=resp.status_code, detail=detail)

    async def event_stream():
        try:
            async for chunk in resp.aiter_bytes():
                yield chunk
        finally:
            await resp.aclose()
            await client.aclose()

    return StreamingResponse(event_stream(), media_type="text/event-stream")


# --------------------------------------------------------------------------------------
# Smart Research Mode (4.0 §6) — real web search; NEVER fabricated results.
# --------------------------------------------------------------------------------------
def _normalize_results(raw_results: List[dict], provider: str) -> List[dict]:
    """Map a provider's raw results to {title, url, snippet}, keeping only entries that
    carry a real URL. Nothing is invented: missing fields become empty strings."""
    out: List[dict] = []
    for item in raw_results:
        url = (item.get("url") or "").strip()
        if not url:
            continue  # a source without a real URL is not a source we will show
        if provider == "brave":
            snippet = item.get("description") or ""
        else:  # tavily
            snippet = item.get("content") or ""
        out.append(
            {
                "title": (item.get("title") or "").strip(),
                "url": url,
                "snippet": (snippet or "").strip(),
            }
        )
    return out


async def _tavily_search(query: str, max_results: int) -> dict:
    """Tavily Search API (https://api.tavily.com/search). Returns real results + optional answer."""
    payload = {
        "api_key": TAVILY_API_KEY,
        "query": query,
        "max_results": max_results,
        "search_depth": "basic",
        "include_answer": True,
    }
    async with httpx.AsyncClient(timeout=REQUEST_TIMEOUT) as client:
        resp = await client.post("https://api.tavily.com/search", json=payload)
    if resp.status_code != 200:
        raise HTTPException(status_code=resp.status_code, detail=resp.text[:500])
    data = resp.json()
    answer = data.get("answer")
    return {
        "results": _normalize_results(data.get("results") or [], "tavily"),
        # Tavily's answer is its own grounded summary of real results; passed through and
        # labelled as the search provider's answer. We never synthesize one here.
        "answer": answer.strip() if isinstance(answer, str) and answer.strip() else None,
    }


async def _brave_search(query: str, max_results: int) -> dict:
    """Brave Web Search API (https://api.search.brave.com/res/v1/web/search). Real results only."""
    headers = {"Accept": "application/json", "X-Subscription-Token": BRAVE_API_KEY}
    params = {"q": query, "count": max_results}
    async with httpx.AsyncClient(timeout=REQUEST_TIMEOUT) as client:
        resp = await client.get(
            "https://api.search.brave.com/res/v1/web/search", headers=headers, params=params
        )
    if resp.status_code != 200:
        raise HTTPException(status_code=resp.status_code, detail=resp.text[:500])
    data = resp.json()
    web_results = ((data.get("web") or {}).get("results")) or []
    return {
        "results": _normalize_results(web_results, "brave"),
        "answer": None,  # Brave does not return a synthesized answer
    }


@app.post("/v1/research")
async def research(
    body: ResearchRequest,
    request: Request,
    authorization: Optional[str] = Header(default=None),
):
    _check_app_token(authorization)

    ip = _client_ip(request)
    if _rate_limited(ip):
        raise HTTPException(status_code=429, detail="Rate limit exceeded. Try again shortly.")

    query = (body.query or "").strip()
    if not query:
        raise HTTPException(status_code=400, detail="Empty research query.")

    if not _research_configured():
        # Honest, actionable failure — never a fabricated search result.
        return JSONResponse(
            status_code=503,
            content={
                "error": "Research not configured: set SEARCH_PROVIDER (tavily|brave) and the "
                "matching API key to enable real web search."
            },
        )

    max_results = max(1, min(body.max_results or SEARCH_MAX_RESULTS, 10))
    _usage["research_requests"] += 1
    try:
        if SEARCH_PROVIDER == "tavily":
            found = await _tavily_search(query, max_results)
        else:  # brave
            found = await _brave_search(query, max_results)
    except HTTPException:
        _usage["research_errors"] += 1
        raise
    except httpx.HTTPError as exc:
        _usage["research_errors"] += 1
        raise HTTPException(status_code=502, detail=f"Search upstream error: {exc}") from exc

    return JSONResponse(
        content={
            "query": query,
            "provider": SEARCH_PROVIDER,
            "results": found["results"],
            "answer": found["answer"],
        }
    )
