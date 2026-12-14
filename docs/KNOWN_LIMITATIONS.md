# Known Limitations

An honest list of what is **not** done, not verified, or intentionally deferred
in this v1.0. Niko's design rule is to be truthful about limits rather than fake
capability.

## Not yet verified on a device

- **On-device runtime testing was not performed** (ApkRunner free minutes
  exhausted; paid plan required). The app compiles and produces a signed APK, and
  offline logic is unit-tested, but live voice, orb animation, permission
  prompts, and reminder firing have not been exercised on hardware in this round.
  See [TESTING.md](TESTING.md). Please test on your own device/emulator.

## Voice

- **Offline speech-to-text depends on the device.** Android `SpeechRecognizer`
  often needs a network connection unless the user has installed an offline
  Turkish recognition model. When offline STT is unavailable, Niko says so and
  falls back to typed input — it does not silently fail.
- **TTS Turkish voice quality varies by device/engine.** Niko uses whatever
  Turkish voices the on-device TTS engine exposes.

## Wake word ("Hey Niko")

- **Implemented, opt-in, and experimental.** Off by default; enable it in
  Settings. The app remains fully usable without it — push-to-talk is primary.
- It runs the Android `SpeechRecognizer` in a restart loop inside a **microphone
  foreground service** (with a persistent, honest notification), with **no extra
  ML dependency or model download**. For reliability it prefers the platform
  **on-device recognizer** when available (API 33+), checks every recognition
  hypothesis through a fuzzy matcher that tolerates Turkish mishearings of
  "Niko", restarts tightly between listen cycles, and falls back from offline to
  network recognition if no on-device model is installed. Consequences:
  - **Battery:** continuous recognition is power-hungry.
  - **Network:** on many devices `SpeechRecognizer` needs a connection unless an
    offline Turkish model is installed.
  - **Reliability varies by OEM**, and keyword detection from free-form
    recognition yields occasional misfires or misses.
  - **Background activation:** when the app is in the background, waking it to the
    front depends on the device's background-activity-launch rules; if blocked,
    detection still works while Niko is open.
  - After a reboot the service resumes the next time you open the app (a
    microphone foreground service may not be started from the background).
- **Not verified on hardware** (see on-device note above). Treat as a best-effort
  v1 feature.

## AI features

- **No provider is bundled.** You must configure an AI provider or the backend
  (see [AI_PROVIDERS.md](AI_PROVIDERS.md)). Without one, conversational AI is
  unavailable and Niko tells you so; offline commands still work.
- **Tool-calling from the AI** is scaffolded through an allowlisted tool registry,
  but the online model is used primarily for conversation in v1.0; the richest
  tool execution paths are the offline/local ones.
- **File & image analysis:** PDFBox is wired into the app, but there is no
  dedicated document/image-analysis UI in this release.
- **Web research:** only a backend stub exists; there is no live web-browsing
  feature.

## Backend

- **Rate limiting is in-memory and per-process.** It resets on restart and does
  not share state across multiple instances. Fine for a single free-tier
  instance; use a shared store (e.g. Redis) for horizontal scaling.
- **Usage counters are in-memory** and not persisted.

## Platform

- **minSdk 26 (Android 8.0).** Older devices are not supported.
- **R8/minification is disabled** for the release build to guarantee a working
  APK. Enabling it later requires validating the ProGuard rules in
  `app/proguard-rules.pro` (Room, kotlinx-serialization, Retrofit reflection).
- **Phone form factor.** Layouts target phones; tablet/foldable layouts are not
  specifically tuned.

## Security notes (by design, not limitations to "fix")

- API keys are stored in the Android Keystore on-device, or server-side in the
  backend — never in the APK.
- Niko does not execute arbitrary AI-generated shell commands; Android actions go
  through a fixed, validated tool allowlist.
- The microphone is used only during explicit push-to-talk; there is no
  background recording.
