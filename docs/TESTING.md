# Test Results

This records what has been verified, how, and what has **not** yet been verified.
It is deliberately honest about the gaps.

## Automated — verified ✅

### Build

| Task | Result |
|------|--------|
| `./gradlew :app:assembleDebug` | **SUCCESS** → `app/build/outputs/apk/debug/app-debug.apk` (~70 MB) |
| `./gradlew :app:assembleRelease` (signed) | **SUCCESS** → `app/build/outputs/apk/release/app-release.apk` (~63 MB) |

> The APK grew by ~40 MB in this release because the **bundled, offline ML Kit
> Latin OCR model** now ships inside it (no network/Play-Services download at
> runtime). See [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) for the size tradeoff.
| APK signature (`apksigner verify`) | **Valid** — Signer #1 `CN=Niko AI` |
| Package metadata (`aapt dump badging`) | `com.niko.ai`, versionCode 1, versionName 1.0, minSdk 26, targetSdk 35, launcher `com.niko.ai.MainActivity` |

Only non-blocking deprecation warnings remain (`Icons.Rounded.Send`,
`Modifier.menuAnchor()`).

### Unit tests — `./gradlew :app:testDebugUnitTest` → **70/70 passing**

| Suite | Tests | Covers |
|-------|-------|--------|
| `CalculatorTest` | 5 | Safe arithmetic evaluator: precedence, parentheses, division, invalid input. |
| `OfflineCommandParserTest` | 20 | Turkish command routing: project commands (create / continue / list), preference learning ("kısa konuş", "esprili ol"), the new vision command ("fotoğrafı oku") — while "resmi ol" stays a preference and "kamerayı aç" still opens the camera app; small talk still goes to the AI. |
| `TextUtilsTest` | 2 | Turkish normalization (İ/ı, ş, ğ, ö, ç, ü), keyword extraction. |
| `WakeWordMatcherTest` | 5 | "Hey Niko" fuzzy matching across common mishearings; rejects "nikon camera" and unrelated speech. |
| `MemoryRankerTest` | 6 | Relevance ranking by keyword overlap + importance + recency + category; empty-query importance/recency fallback; limit respected. |
| `MemoryDeduplicatorTest` | 7 | Near-duplicate detection (Jaccard overlap + containment shortcut), scoped to the same category; picks the closest match. |
| `ProjectMatcherTest` | 6 | Fuzzy project-name matching for recall (name-in-phrase and shared-prefix); returns null when nothing fits well. |
| `ConversationSummarizerTest` | 6 | Deterministic summaries that only restate real message snippets and counts — never invent content; clipping and topic extraction. |
| `VisionRequestBuilderTest` | 4 | Builds the OpenAI multimodal `/chat/completions` body correctly (text + base64 `image_url` data URL); blank prompt uses the default. |
| `VisionAnalyzerTest` | 9 | Honest online-vs-OCR decision matrix: online success, online failure → OCR fallback, offline-only skips online, and the correct "unavailable" reason (OFFLINE / ONLINE_NOT_CONFIGURED / NO_TEXT_FOUND). |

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
