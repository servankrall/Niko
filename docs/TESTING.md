# Test Results

This records what has been verified, how, and what has **not** yet been verified.
It is deliberately honest about the gaps.

## Automated — verified ✅

### Build

| Task | Result |
|------|--------|
| `./gradlew :app:assembleDebug` | **SUCCESS** → `app/build/outputs/apk/debug/app-debug.apk` (~27.9 MB) |
| `./gradlew :app:assembleRelease` (signed) | **SUCCESS** → `app/build/outputs/apk/release/app-release.apk` (~20.8 MB) |
| APK signature (`apksigner verify`) | **Valid** — Signer #1 `CN=Niko AI` |
| Package metadata (`aapt dump badging`) | `com.niko.ai`, versionCode 1, versionName 1.0, minSdk 26, targetSdk 35, launcher `com.niko.ai.MainActivity` |

Only non-blocking deprecation warnings remain (`Icons.Rounded.Send`,
`Modifier.menuAnchor()`).

### Unit tests — `./gradlew :app:testDebugUnitTest` → **17/17 passing**

| Suite | Tests | Covers |
|-------|-------|--------|
| `CalculatorTest` | 5 | Safe arithmetic evaluator: precedence, parentheses, division, invalid input. |
| `OfflineCommandParserTest` | 10 | Turkish command routing; e.g. small talk ("merhaba, bugün nasılsın?") correctly goes to the AI, not the date rule. |
| `TextUtilsTest` | 2 | Turkish normalization (İ/ı, ş, ğ, ö, ç, ü), keyword extraction. |

> A real parser bug was caught and fixed by these tests: the date rule matched
> the substring `gun` inside `bugün`, mis-routing "bugün nasılsın?" to a date
> answer. Fixed with a word-boundary match.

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
