# Test Results

This records what has been verified, how, and what has **not** yet been verified.
It is deliberately honest about the gaps.

## Automated — verified ✅

### Build

| Task | Result |
|------|--------|
| `./gradlew :app:assembleDebug` | **SUCCESS** → `app/build/outputs/apk/debug/app-debug.apk` (~72 MB) |
| `./gradlew :app:assembleRelease` (signed) | **SUCCESS** → `app/build/outputs/apk/release/app-release.apk` (~65 MB) |

> The APK carries the **bundled, offline ML Kit Latin OCR model** (~40 MB, no
> network/Play-Services download at runtime). See
> [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) for the size tradeoff.
| APK signature (`apksigner verify`) | **Valid** — Signer #1 `CN=Niko AI` |
| Package metadata (`aapt dump badging`) | `com.niko.ai`, versionCode 1, versionName 1.0, minSdk 26, targetSdk 35, launcher `com.niko.ai.MainActivity` |

Only non-blocking deprecation warnings remain (`Icons.Rounded.Send`,
`Modifier.menuAnchor()`).

### Unit tests — `./gradlew :app:testDebugUnitTest` → **111/111 passing**

| Suite | Tests | Covers |
|-------|-------|--------|
| `CalculatorTest` | 5 | Safe arithmetic evaluator: precedence, parentheses, division, invalid input. |
| `OfflineCommandParserTest` | 29 | Turkish command routing: project commands (create / continue / list), preference learning ("kısa konuş", "esprili ol"), the vision command ("fotoğrafı oku"), the proactive-suggestions command, and the new research command ("… araştır", "internette … ara") with query extraction that keeps content words — while "resmi ol" stays a preference, "kamerayı aç" opens the camera, "birini ara" is **not** research, and small talk still goes to the AI. |
| `TextUtilsTest` | 2 | Turkish normalization (İ/ı, ş, ğ, ö, ç, ü), keyword extraction. |
| `WakeWordMatcherTest` | 5 | "Hey Niko" fuzzy matching across common mishearings; rejects "nikon camera" and unrelated speech. |
| `MemoryRankerTest` | 6 | Relevance ranking by keyword overlap + importance + recency + category; empty-query importance/recency fallback; limit respected. |
| `MemoryDeduplicatorTest` | 7 | Near-duplicate detection (Jaccard overlap + containment shortcut), scoped to the same category; picks the closest match. |
| `ProjectMatcherTest` | 6 | Fuzzy project-name matching for recall (name-in-phrase and shared-prefix); returns null when nothing fits well. |
| `ConversationSummarizerTest` | 6 | Deterministic summaries that only restate real message snippets and counts — never invent content; clipping and topic extraction. |
| `VisionRequestBuilderTest` | 4 | Builds the OpenAI multimodal `/chat/completions` body correctly (text + base64 `image_url` data URL); blank prompt uses the default. |
| `VisionAnalyzerTest` | 9 | Honest online-vs-OCR decision matrix: online success, online failure → OCR fallback, offline-only skips online, and the correct "unavailable" reason (OFFLINE / ONLINE_NOT_CONFIGURED / NO_TEXT_FOUND). |
| `VoiceLabelerTest` | 6 | Friendly Turkish voice labels: one-based numbering, honest quality buckets (high/low, and no quality word for normal/unknown), and honest network flag (çevrimiçi/çevrimdışı). |
| `ProactiveSuggestionEngineTest` | 11 | Suggestions built only from stored data: upcoming reminders (24h window, inclusive bounds, soonest first; excludes past/disabled/completed), open-task projects (most-recent first, first three tasks shown), proposing a reminder for the top task **only** when not already covered, and the result cap. |
| `ResearchRequestBuilderTest` | 4 | Builds the backend research body: query trimmed, `max_results` coerced to 1–10, default applied. |
| `ResearchResponseParserTest` | 7 | Parses backend search JSON into real sources; **drops any result without a URL**; JSON-null / missing answer → null; missing title/snippet → empty (never invented); blank/empty handled. |
| `ResearchSynthesisPromptBuilderTest` | 4 | The grounded-summary prompt forbids inventing sources ("SADECE", "UYDURMA", "Kaynaklarda bu bilgi yok"), numbers every source, includes the query, and clips long snippets. |

> Two real bugs were caught and fixed by these tests. (1) The date rule matched
> the substring `gun` inside `bugün`, mis-routing "bugün nasılsın?" to a date
> answer — fixed with a word-boundary match. (2) Project creation only matched the
> bare "proje oluştur" and missed the natural inflected "…projesi oluştur" — fixed
> with an adjacency-aware regex that still ignores non-adjacent verbs like
> "projeye görev ekle".

### Backend — verified ✅

Run locally with no key configured:

| Request | Result |
|---------|--------|
| `GET /health` | `{"status":"ok","configured":false,...}` — honest about being unconfigured. |
| `GET /` | Service metadata. |
| `POST /v1/chat/completions` (no key) | **HTTP 503** with a clear "not configured" message — **no fake AI reply**. |

`main.py` imports and serves correctly under `uvicorn` with FastAPI 0.115.x.

**Research endpoint (4.0 §6) — exercised with FastAPI `TestClient` in this round:**

| Request | Result |
|---------|--------|
| `GET /health` | now also reports `research_configured` and `search_provider`. |
| `POST /v1/research` (no search provider) | **HTTP 503** honest "not configured" — **no fabricated sources**. |
| `POST /v1/research` (empty query) | **HTTP 400**. |
| `_normalize_results(...)` | **drops results without a URL**, keeps `{title,url,snippet}`, invents nothing (verified for both Tavily `content` and Brave `description` shapes). |
| `POST /v1/research` (provider monkeypatched) | **HTTP 200** returning `{query, provider, results[], answer}` — real-shaped, provider answer passed through verbatim. |

> The **live** Tavily/Brave calls were **not** exercised (no API keys available here);
> the provider functions are written against their documented REST contracts. See the
> on-device/live note in [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md).

## On-device testing — NOT completed ⚠️

On-device testing via the cloud ApkRunner device could **not** be run: the
ApkRunner account's free minutes are exhausted and a paid plan is required. No
device session was started.

This means the following were **not** exercised on a real device in this round
and should be checked on your own device/emulator:

- Orb rendering and state transitions (IDLE/LISTENING/PROCESSING/THINKING/
  SPEAKING/OFFLINE/ERROR).
- Live microphone capture → Turkish STT → response → Turkish TTS, and
  interruption.
- Runtime permission prompts (mic, notifications).
- Actual reminder notification firing (including after reboot).
- Opening external apps via intents on a device with those apps installed.
- The optional **"Hey Niko" wake word** (microphone foreground service,
  detection accuracy, background→foreground activation, battery impact).
- The **voice-robustness fixes** (TTS cold-start queueing, the SPEAKING/ERROR
  watchdog, recovery when an OEM TTS engine never reports completion).
- The **voice picker preview** ("Sesi dene"), the real set of Turkish voices an
  engine exposes, and that the selected voice actually **survives an app restart**.
- The **proactive "Öneriler" screen** against real Room data, and the
  reminder-proposal confirmation dialog actually scheduling a `WorkManager` reminder
  only after the user taps "Kur".
- The **"Araştırma" screen** end to end against a live backend + real search provider
  (Tavily/Brave), opening source URLs, the grounded AI summary, and the
  "Tarayıcıda ara" browser fallback intent.

The app compiles, builds a signed APK, and its offline logic is unit-tested, but
**on-device behaviour is unverified**. See
[KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md).

### Voice & wake word — code-complete, compiles ✅ / on-device ⚠️

The voice pipeline was hardened so the UI can never hang waiting on speech: TTS
always emits a completion signal (even before the engine is ready or if it fails),
and the ViewModel runs a length-based watchdog that returns the orb to idle if an
engine never reports done. The "Hey Niko" wake word was added as an opt-in
microphone foreground service. All of this compiles and packages into the signed
APK, but none of it has been exercised on real hardware — please verify on a
device.

### Personal memory & project brain (4.0 Phase A) — code-complete, compiles ✅ / on-device ⚠️

The 4.0 "advanced personal intelligence" groundwork is implemented and unit-tested
as pure logic, then wired into the app:

- **Smarter memory:** memories now carry an importance (1–5) and optional project
  link; retrieval ranks by keyword overlap + importance + recency + category
  (`MemoryRanker`), and near-duplicates are merged instead of piling up
  (`MemoryDeduplicator`, via `saveSmart`). Retrieval is **keyword-based, on-device —
  not embeddings.**
- **Conversation summaries:** `ConversationSummarizer` produces a **deterministic,
  offline** summary that only restates real messages and counts — it cannot invent
  content. It is stored as a CONVERSATION memory after enough turns.
- **Smart Project Manager:** create/continue/list projects by voice or in a new
  Projects UI (list + detail with stages, decisions, tasks, notes and auto session
  summaries). Project recall (`ProjectMatcher` + the executor) reports **only stored
  data** and says "henüz … eklenmemiş" when a project is empty — it never fabricates
  progress.
- **Preference learning:** phrases like "kısa konuş" or "profesyonel ol" update the
  persisted settings and are stored as a PREFERENCE memory, so the chosen style
  survives restarts.

The new logic is covered by the `MemoryRanker`, `MemoryDeduplicator`,
`ProjectMatcher` and `ConversationSummarizer` unit tests above, and the Room/engine
layers compile into the signed APK. The **UI flows, Room v2 migration, and the
end-to-end recall/summary behaviour have not been exercised on real hardware** —
please verify on a device.

### Visual intelligence (4.0 Phase B) — code-complete, compiles ✅ / on-device ⚠️

Pick or capture an image; Niko describes it with the configured vision provider when
online, or extracts text with on-device OCR when offline — labelling which path it
used and never inventing a description:

- `VisionRequestBuilder` (pure, unit-tested) builds the OpenAI multimodal request.
- `VisionAnalyzer` (pure, unit-tested) decides online-vs-OCR honestly, with graceful
  fallback and accurate "unavailable" reasons.
- `MlKitOcr` runs ML Kit's **bundled, offline** Latin recognizer; `VisionClient` does
  the one-shot online call with the stored key (never logged); `VisionImageLoader`
  downscales images before upload/OCR.
- UI: a Görsel Zekâ screen (gallery pick + camera preview + optional prompt) and the
  voice command "fotoğrafı oku" / "görseli analiz et".

The decision logic and request building are unit-tested; the **camera/gallery
capture, ML Kit recognition on real images, and the live online vision call have not
been run on hardware** — please verify on a device, ideally with and without a
provider configured and with/without connectivity.

### Proactive assistant & voice personalization (4.0 Phase C) — code-complete, compiles ✅ / on-device ⚠️

Niko can now surface gentle, read-only help and preview its voice — without ever
inventing data or acting without consent:

- **Proactive suggestions:** `ProactiveSuggestionEngine` (pure, unit-tested) builds
  suggestions **only** from stored reminders and open project tasks. A new "Öneriler"
  screen lists them; Niko may *propose* a reminder for an open task, but
  `ProactiveViewModel.createReminder` is wired **only** to an explicit confirmation
  dialog ("Kur") — nothing is created automatically, and the empty state says so.
- **Voice personalization:** `VoiceLabeler` (pure, unit-tested) turns raw engine voice
  ids into friendly Turkish labels and flags honestly whether a voice needs the
  network. Settings gained a "Sesi dene" preview button; the selected voice is
  persisted (DataStore) and re-applied on TTS init, so it **survives restarts**.

The engine and labeller are unit-tested; the **screen against real Room data, the
voice preview on a real TTS engine, and voice persistence across a real restart have
not been run on hardware** — please verify on a device.

### Smart Research Mode (4.0 §6) — code-complete, compiles ✅ / live search unverified ⚠️

Research mode performs a **real** web search and shows **real** sources; it never
fabricates sources or results:

- **Backend `POST /v1/research`** does the real search server-side (Tavily or Brave),
  so the search key never ships in the app. It returns an honest **503** when no
  search provider is configured and **400** on an empty query — verified here with
  `TestClient`, including that URL-less results are dropped.
- **Pure, unit-tested app logic:** `ResearchRequestBuilder`, `ResearchResponseParser`
  (drops sources without a URL; invents nothing) and `ResearchSynthesisPromptBuilder`
  (a strict, grounded, citation-only summary prompt).
- **`ResearchUseCase`** checks connectivity + backend config, calls the client, and —
  only if a chat provider is ready — adds an AI summary grounded strictly on the real
  sources; otherwise it uses the search provider's own answer, or shows sources alone.
- **UI:** an "Araştırma" screen with the real sources as the primary output, a clearly
  labelled summary, honest unavailable states, and an always-available
  "Tarayıcıda ara" browser fallback.

Verified: backend behaviour (above) and all pure logic via unit tests. **Not** verified:
the **live Tavily/Brave calls** (no keys here) and the **on-device UI/flow** (no device
run). Please verify on a device with a backend that has a search provider configured.

## How to reproduce

```bash
./gradlew :app:testDebugUnitTest      # unit tests
./gradlew :app:assembleRelease        # signed APK (needs app/key.properties)

# Backend
cd backend && pip install -r requirements.txt
uvicorn main:app --port 8000 &
curl -s localhost:8000/health
curl -s -o /dev/null -w '%{http_code}\n' -X POST localhost:8000/v1/chat/completions \
  -H 'content-type: application/json' -d '{"messages":[{"role":"user","content":"merhaba"}]}'
# → 503 until OPENAI_API_KEY is set
```
