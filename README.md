# Niko AI

**Türkçe öncelikli, sesle çalışan bir Android yapay zekâ asistanı.**
Derin siyah arka plan, mor ışıltılı ve canlı çizilen bir "orb" (küre), gerçek
Türkçe konuşma tanıma/sentezi, çevrimiçi yapay zekâ ve internet olmadan da
çalışan temel komutlar.

> Niko, "Taşacak Bu Deniz" dizisindeki kurgusal asistandan **ilham alır**, ancak
> tamamen **özgün** bir üründür: telif içeren karakter görselleri kopyalanmaz ve
> hiçbir oyuncunun sesi taklit edilmez. Tüm sistemler gerçek ve çalışır
> durumdadır.

---

## What this is (and what it is not)

Niko is a **real, working** Android app, not a mockup. Every feature either
connects to a real Android system or clearly tells the user it is unavailable:

- The orb is **drawn natively** on a Compose `Canvas` with animations — it is not
  a static image or a GIF.
- Voice input uses the **Android `SpeechRecognizer`**; voice output uses the
  **Android `TextToSpeech`** engine (free, on-device where the OS provides it).
- Online AI goes through a **provider interface**. Until you configure a provider
  in Settings, Niko **says so honestly** instead of inventing answers.
- Offline commands run through a **rule-based Turkish parser** with no network and
  no LLM.
- Reminders are real **`WorkManager`** jobs that survive reboot and post real
  notifications.
- **Personal memory & a Smart Project Manager** persist to Room: memories are
  ranked by importance/recency and de-duplicated, projects track stages, decisions
  and tasks, and conversation summaries are **deterministic** — Niko restates what
  was actually said and never invents memories or project progress. Style
  preferences ("kısa konuş", "profesyonel ol") are learned and survive restarts.
- **Visual intelligence**: pick or capture an image and Niko either describes it
  with a vision-capable AI provider (when online and configured) or extracts text
  **offline** with on-device OCR (ML Kit, bundled model). It labels which path it used
  and says honestly when online analysis isn't available.
- **Document analysis** (new): the "Belge Analizi" screen reads a **PDF or text file** and
  extracts its text **on-device, offline, with no API key** (bundled PDFBox for PDFs). You can
  always read the real extracted text; optionally, when online and a provider is configured,
  Niko summarizes it or answers your questions **grounded strictly on that text** — and says
  "bu belgede bu bilgi yok" rather than inventing. A scanned (image-only) PDF is reported
  honestly as having no readable text, not guessed at.
- **Proactive suggestions** (new): a read-only "Öneriler" screen surfaces help built
  **only** from explicitly stored data — upcoming reminders and open project tasks.
  Niko may *propose* a reminder for an open task, but it **never creates one without
  your explicit confirmation**, and it invents nothing.
- **Voice personalization**: the Turkish voice picker shows friendly labels and
  flags honestly whether each voice needs a network connection; a "Sesi dene" button
  previews the selected voice, rate and pitch. The chosen voice is **persisted and
  survives app restarts**.
- **Smart research mode** (new): a dedicated "Araştırma" screen performs **real web
  search** through the Niko backend (the search API key stays **server-side**, never
  in the app) and shows the **real sources** it found. An optional AI summary is
  grounded strictly on those sources and labelled as such. Niko **never fabricates
  sources or results** — when research isn't configured or you're offline it says so
  and offers a one-tap browser search instead.
- **Daily dashboard + honest availability indicator** (new): a "Panelim" screen gives
  a greeting and a one-line summary built **only** from stored data (today's
  reminders, active projects, a couple of proactive suggestions), plus a truthful
  "what works right now" panel. The panel highlights the features that run **with no
  API key and no internet** and marks each AI-backed feature honestly as *needs setup*,
  *needs internet*, or *off* — it never claims something works when it doesn't.
- **Searchable personal knowledge** (new): the "Hafıza" screen now has a search box
  that ranks stored memories by keyword relevance (importance + recency + category),
  fully **on-device, offline, with no API key**. You can also just ask — "hafızamda X
  ara" or "X hakkında ne biliyorsun" — and Niko answers **only** from what is actually
  stored, saying plainly when it has nothing rather than inventing an answer.
- **One consistent personality** (new): Niko's tone (witty / professional / warm) and
  answer length, chosen in Settings, now flow from a single personality engine that
  shapes **both** the online AI prompt **and** the offline replies — so Niko sounds like
  the same assistant whether or not there's internet. Niko is an **original** persona,
  not a copy of any copyrighted character or real person's voice.
- **Context awareness** (new): when you chat with the online AI, Niko now grounds it with
  an **honest situational snapshot** built **only** from real state — the time of day,
  whether you're online, whether offline-only mode is on, and which project you're actively
  working on. The connection line is deliberately conservative: Niko tells the AI plainly
  when it's **offline** or in **offline-only mode** so it never promises to "look something
  up" it can't. Every answer is still tagged with **where it came from** (ÇEVRİMDIŞI / YAPAY
  ZEKÂ / CİHAZ / BİLGİ), so you always see the source.
- **Autonomous task agent** (new): the "Ajan" screen turns a plain-language goal into
  a **step-by-step plan** and runs it. Safety is the core of the design: the online AI
  only ever *proposes* steps, and it can only choose from a **fixed allowlist of
  14 built-in tools** (read battery, calculate, open an app, set a reminder, …). A
  dedicated validator **rejects anything not on the list** — the AI can never invent a
  tool, and **no AI-generated shell command can ever run on the device**. You see the
  whole plan first; **sensitive steps are flagged** and **nothing runs until you approve
  it**. Execution **stops on the first failure**, and each step shows its **real** result
  from Android — never a faked success. Building a plan needs an online AI provider; when
  none is configured Niko says so plainly instead of pretending.
- API keys are **never bundled in the APK**. They are stored with the **Android
  Keystore** (AES/GCM) on-device, or kept server-side in the optional backend.

If something cannot be done yet, Niko tells you — it never fakes success.

---

## Repository layout

```
Niko/
├── app/                      # Android application (Kotlin, Jetpack Compose)
│   └── src/main/java/com/niko/ai/
│       ├── presentation/     # UI: orb, screens, theme, navigation (MVVM)
│       ├── domain/           # Models, AI types, repository interfaces
│       ├── data/             # Room, DataStore, repository implementations
│       ├── intelligence/     # AI providers, SSE streaming, persona, router
│       ├── voice/            # SpeechRecognizer + TextToSpeech managers
│       ├── offline/          # Turkish command parser + executor + calculator
│       ├── memory/           # (domain models live under domain/data)
│       ├── tools/            # Android integrations (intents, flashlight, …)
│       ├── background/       # WorkManager reminders + boot receiver
│       ├── security/         # Keystore-backed secret store
│       └── di/               # Manual dependency container (service locator)
├── backend/                  # Optional Python FastAPI proxy (keys stay server-side)
└── docs/                     # Full documentation (see below)
```

## Documentation

| Topic | File |
|-------|------|
| Build & install the APK | [docs/INSTALL.md](docs/INSTALL.md) |
| Settings & first-run configuration | [docs/CONFIGURATION.md](docs/CONFIGURATION.md) |
| Connecting an AI provider / the backend | [docs/AI_PROVIDERS.md](docs/AI_PROVIDERS.md) |
| Offline commands (what works with no internet) | [docs/OFFLINE.md](docs/OFFLINE.md) |
| Permissions and why each is requested | [docs/PERMISSIONS.md](docs/PERMISSIONS.md) |
| Test results | [docs/TESTING.md](docs/TESTING.md) |
| Known limitations | [docs/KNOWN_LIMITATIONS.md](docs/KNOWN_LIMITATIONS.md) |
| Backend service | [backend/README.md](backend/README.md) |

## Quick start

```bash
# 1. Build a debug APK (no signing config needed)
./gradlew :app:assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk

# 2. Install on a connected device / emulator
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For a signed **release** APK and the full install walkthrough, see
[docs/INSTALL.md](docs/INSTALL.md).

## Tech stack

Kotlin · Jetpack Compose · Material 3 · MVVM + Clean Architecture · Coroutines /
StateFlow · Room · DataStore · Retrofit / OkHttp · Android `SpeechRecognizer` /
`TextToSpeech` · WorkManager · Android Keystore · FastAPI (backend) · Gradle
Kotlin DSL.

- **minSdk 26** (Android 8.0) · **targetSdk 35** (Android 15)
- No Hilt: a small manual DI container (`di/AppContainer.kt`) is used for build
  reliability and transparency.

## Privacy

- Microphone audio is captured while you hold to talk, or — with the **"Hey Niko"
  wake word** (on by default in 5.0, after a one-time mic grant) — while the
  clearly-notified foreground service listens for that phrase on-device; audio is
  handed to the Android speech recognizer and Niko does not record or upload it. You
  can turn the wake word off in Settings; push-to-talk always works.
- When it hears "Hey Niko" with the screen off/locked, Niko **turns the screen on and
  appears over the lock screen** so you can talk hands-free. On a device with a secure
  lock, fully unlocking still requires your PIN/biometric — Niko works over the lock
  screen by voice without bypassing it.
- **No API key is needed** for anything that runs on-device: the wake word, voice,
  offline commands, memory, projects and offline OCR all work with zero setup. A key
  (or the backend) is only ever needed for the optional online AI chat and research.
- Your notes, projects, reminders and preferences stay in a **local** Room
  database and DataStore.
- Secrets are encrypted with the **Android Keystore**; they are never written to
  logs or committed to the repository.

See [docs/PERMISSIONS.md](docs/PERMISSIONS.md) for the full rationale.
