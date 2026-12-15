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

- **On by default (5.0), after a one-time microphone grant.** You can disable it in
  Settings; the app remains fully usable without it — push-to-talk is primary.
- **Wakes the screen over the lock screen (5.0).** On hearing "Hey Niko" with the
  screen off or locked, Niko turns the screen on and shows itself over the lock
  screen (full-screen-intent notification + a brief wake lock + `showWhenLocked` /
  `turnScreenOn`). **A secure keyguard is never bypassed:** on a device with a
  PIN/pattern/biometric lock, Niko appears over the lock screen and is usable by
  voice, but fully unlocking to other apps still requires the user to authenticate.
  Background-activity-launch and full-screen-intent behaviour vary by OEM and Android
  version, and on Android 14+ the full-screen-intent permission may be restricted —
  this has **not** been verified on hardware this round.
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

## Personal memory & projects (4.0 Phase A)

- **Code-complete and unit-tested, but not verified on hardware.** The smarter
  memory engine, conversation summaries, Smart Project Manager and preference
  learning compile into the signed APK and their core logic is covered by unit
  tests, but the UI flows and end-to-end behaviour have not been run on a device
  this round. See [TESTING.md](TESTING.md).
- **Memory retrieval is keyword-based, not semantic embeddings.** Ranking combines
  keyword overlap with importance, recency and category. It is fully on-device and
  free, but it will not match paraphrases the way an embedding model would.
- **Conversation summaries are deterministic, not LLM-written.** They restate real
  message snippets and counts only. This is a deliberate honesty guarantee (Niko
  never invents what was said), at the cost of the fluency an LLM summary would
  have. When an AI provider is configured, richer summaries could be layered on
  later.
- **Project recall only reports stored data.** If a project has no stages,
  decisions, tasks or summaries yet, Niko says so rather than inventing progress.
- **Automatic reminders are not created.** Niko may surface useful reminders based
  on explicitly saved tasks, but it does not create reminders without your action.
- **Database upgrade is destructive in this build.** The Room schema moved to v2
  (projects + memory importance). To stay simple and avoid a half-working
  migration, upgrading over an older install **clears the local database**
  (notes, reminders, history). This is acceptable for the current dev/test builds;
  a proper migration should be added before a build with real user data.

## Visual intelligence (4.0 Phase B)

- **Code-complete and unit-tested, but not verified on hardware.** The decision
  logic and request building are covered by unit tests; camera/gallery capture, ML
  Kit recognition on real images, and the live online vision call have not been run
  on a device. See [TESTING.md](TESTING.md).
- **Online image description needs a configured provider + connectivity.** Without
  one, Niko falls back to on-device OCR and says so; it never invents a description.
- **OCR is Latin-script only.** The bundled ML Kit model reads Latin text (covers
  Turkish). Other scripts (Arabic, CJK, etc.) are not recognised in this build.
- **APK size.** Bundling the offline OCR model adds ~40 MB to the APK. This is a
  deliberate tradeoff for **offline, no-Play-Services, no-download** OCR. To shrink
  the APK instead, swap `com.google.mlkit:text-recognition` for
  `com.google.android.gms:play-services-mlkit-text-recognition`, which downloads the
  model on first use via Google Play Services (smaller APK, but needs Play Services
  and a one-time download).
- **Camera capture is a preview-quality thumbnail.** The in-app camera uses the
  system `TakePicturePreview` contract (no extra permission), which returns a small
  bitmap — fine for OCR/description demos, not full-resolution capture. Gallery
  images are downscaled to ~1024 px before analysis to keep uploads small.

## Proactive assistant & voice personalization (4.0 Phase C)

- **Code-complete and unit-tested, but not verified on hardware.** The suggestion
  engine and the voice labeller are covered by unit tests; the "Öneriler" screen
  against real Room data, the voice preview on a real TTS engine, and voice
  persistence across a real app restart have not been run on a device. See
  [TESTING.md](TESTING.md).
- **Suggestions are read-only and come only from stored data.** They are built
  purely from your explicitly saved reminders and open project tasks. Niko never
  invents a task, and it only ever *proposes* a reminder — nothing is created
  without your explicit confirmation ("Kur"). This is a deliberate honesty/consent
  guarantee, not a gap to "fix" by auto-creating reminders.
- **Suggestions are rule-based, not predictive.** There is no learned model of your
  habits or calendar; the engine surfaces upcoming reminders (next 24h) and
  recently-updated projects with open tasks. It will not infer intent beyond that
  stored data.
- **Voice availability depends on the device/engine.** The picker lists only the
  Turkish voices the on-device TTS engine actually exposes and labels honestly
  whether each needs a network connection; on some engines quality metadata is
  missing, in which case no quality label is shown rather than a guessed one. The
  selected voice is persisted and re-applied on TTS init, but which voices exist is
  outside the app's control.

## Smart Research Mode (4.0 §6)

- **Code-complete; backend verified, live search and on-device flow not verified.**
  The backend endpoint (503/400/normalization) and all pure app logic are tested; the
  **live Tavily/Brave calls were not exercised** (no API keys available in this round),
  and the research screen has not been run on a device. See [TESTING.md](TESTING.md).
- **Research requires a backend with a search provider.** Real web search needs an API
  key, which must stay server-side (never bundled in the app), so research runs only
  through the Niko backend configured with `SEARCH_PROVIDER` + key. With no backend
  URL, or a backend without a search provider, Niko says research is unavailable and
  offers a browser search — it does **not** fabricate sources or fall back to an LLM
  inventing links.
- **Sources are the primary output; the AI summary is secondary.** Any summary is
  grounded strictly on the returned sources (or is the search provider's own answer),
  is labelled as such, and is shown alongside the real, tappable sources so you can
  verify it. If no chat provider is configured, Niko shows sources without a summary.
- **Not a browsing agent.** Niko searches and summarises; it does not navigate within
  pages, log in, or interact with sites. The "Tarayıcıda ara" fallback hands off to
  your real browser (DuckDuckGo) for that.
- **Provider contracts.** Tavily and Brave are integrated against their documented
  REST APIs; other providers would need a small addition to the backend.

## Personality engine (5.0 §12)

- **One source of truth, now tested.** `PersonaProfile` holds Niko's tone and length voice;
  `NikoPersona` (the online system prompt) delegates to it, and the offline executor uses it
  for success confirmations — so the online and offline voices match. Both are unit-tested.
- **Offline styling is deliberately light.** Personality shapes the *acknowledgement* word on
  offline success confirmations (e.g. "Tamamdır / Tamam / Memnuniyetle"); it does **not** rewrite
  factual content, lists, or error messages, and it is deterministic — no random flair, nothing
  that could change meaning.
- **Online tone depends on the model.** How strongly the witty/professional/warm tone comes
  through in AI chat is ultimately up to the configured provider's model; Niko sets the
  instruction, the model honours it to varying degrees.
- **Original persona.** Niko does not imitate any copyrighted character or a real person's voice.

## Smart personal knowledge search (5.0 §5)

- **Keyword + relevance, not embeddings.** Search ranks stored memories by query-term
  overlap plus importance, recency and category (the already-tested `MemoryRanker`). It
  is fully on-device and offline — there is **no semantic embedding model**, so a query
  that shares no words with a memory (pure synonym/paraphrase) may not match. This is a
  deliberate trade-off for a keyless, offline, private knowledge base.
- **Only stored data is ever returned.** The voice answer ("hafızamda bunları buldum…")
  and the screen list come straight from saved memories; when nothing matches, Niko says
  so and offers to save a note — it never fabricates a fact.
- **Ranking matches over a recent window.** The voice command ranks over the most recent
  memories (up to 200, same as AI grounding); the screen ranks over everything currently
  loaded. Extremely large histories are windowed for performance.
- **Screen search not yet verified on a device.** The ranking logic is unit-tested; the
  search box and the "hafızamda ara" voice flow have not been run on hardware.

## Daily dashboard & availability indicator (5.0 §8 & §11)

- **Pure logic tested; screen not verified on a device.** `AvailabilityEvaluator` and
  `DashboardBuilder` are covered by unit tests (greeting, summary, keyless counting,
  honest AI status). The "Panelim" screen itself has not yet been run on hardware.
- **Built only from stored data — invents nothing.** The greeting, today's reminders,
  active projects, suggestions and note count all come from what is actually stored.
  Empty data yields an honest "nothing planned" rather than filler.
- **The availability indicator is deliberately conservative.** On-device features are
  reported ready (they need no key and no internet). An AI-backed feature is reported
  ready **only** when a provider is configured (an OpenAI-compatible provider must also
  have a stored key), offline-only mode is off, **and** the device is online — otherwise
  it is shown as *needs setup*, *off*, or *needs internet*. It never over-claims.
- **Availability is a point-in-time snapshot.** It reflects the state when the panel was
  opened/refreshed; it does not live-update as connectivity changes while open.
- **Note count is capped.** The "kayıt" total is counted up to a high cap (1000) for
  performance; beyond that it is a floor, not an exact figure.

## Context awareness (5.0 §2)

- **Pure logic tested; prompt wiring not verified on a device.** `ContextPromptBuilder` and
  `TimeOfDay` are covered by unit tests (time buckets, honest connection lines, project
  inclusion). The way the snapshot flows into a live online chat has not been run on hardware.
- **Only ever states real, current data.** The snapshot is the clock's time-of-day, the
  connection state, the offline-only setting, and the most-recent active project from the
  store. It never invents a project or a state, and the project line is omitted when there
  is none.
- **It is advisory, not a hard guarantee.** The snapshot is added to the AI's system prompt
  to steer answers (e.g. don't promise to "look things up" when offline); it cannot *force*
  a third-party model to obey. The hard guarantees stay where they were — offline commands
  never touch the network, and each reply keeps its truthful source tag.
- **Only the online chat path uses it.** Offline command replies and the other screens are
  unchanged; this snapshot grounds the conversational AI turn specifically.
- **Point-in-time.** It reflects the moment the turn started and does not update mid-answer
  if connectivity changes.
- **Source tracking** (the other half of §2) was already implemented: every assistant
  message carries a source tag (ÇEVRİMDIŞI / YAPAY ZEKÂ / CİHAZ / BİLGİ) in the UI.

## Autonomous task agent (5.0 §1 & §4)

- **Safety core is pure and unit-tested; screen not verified on a device.** The tool
  catalog, plan parser, validator, prompt builder and plan runner are all plain Kotlin
  covered by unit tests (allowlist enforcement, argument typing, sensitive-step gating,
  stop-on-failure). The "Ajan" screen itself has not yet been run on hardware.
- **The AI only proposes; it cannot act on its own.** Planning asks an online provider
  for a JSON plan, then the validator **rejects any tool not in the 14-tool allowlist**,
  strips unknown arguments, type-checks each argument, and caps the plan length. An
  unknown tool or a would-be shell command (`run_shell`, `rm -rf …`) is discarded, not
  run. **No AI-generated shell command can execute on the device** — by construction.
- **Nothing runs without your approval.** The full plan is shown first with sensitive
  steps flagged; steps run only after you approve. Execution **stops at the first
  failure** and marks the rest skipped. Each step reports its **real** outcome from the
  existing offline executor — successes are never faked.
- **Planning requires an online AI provider.** Building a plan is the one online part; if
  no provider is configured, or offline-only mode is on, or the device is offline, the
  agent says so plainly and builds no plan. (The individual tools it runs are themselves
  on-device and keyless; only the planning step needs the provider.)
- **Scope is intentionally small.** The agent orchestrates existing built-in capabilities
  in sequence. It does not browse the web, control other apps' internals, or perform
  multi-turn branching logic; it is a safe, legible task runner, not a general computer-use
  agent.

## AI features

- **No provider is bundled.** You must configure an AI provider or the backend
  (see [AI_PROVIDERS.md](AI_PROVIDERS.md)). Without one, conversational AI is
  unavailable and Niko tells you so; offline commands still work.
- **Tool-calling from the AI** is scaffolded through an allowlisted tool registry,
  but the online model is used primarily for conversation in v1.0; the richest
  tool execution paths are the offline/local ones.
- **File & image analysis:** image analysis ships as Visual Intelligence (4.0 §5)
  and document analysis as the "Belge Analizi" screen (5.0 §7, below) — both real,
  not stubs.
- **Web research** is implemented as Smart Research Mode (4.0 §6, below) — a real
  backend search with real sources, not a stub. It is not a full browsing agent: it
  searches and summarises, it does not click through or fill forms on pages.

## Document analysis (5.0 §7)

- **Extraction logic tested; screen not verified on a device.** `DocumentTextCleaner`
  and `DocumentSummaryPromptBuilder` are unit-tested (normalisation, word counting,
  word-boundary truncation, grounded prompting, truncation disclosure). The file
  picker, PDFBox extraction and the screen have not been run on hardware.
- **Text extraction only — no OCR of scanned PDFs.** Text is pulled from PDFs with the
  bundled PDFBox and from text files directly, on-device and keyless. An image-only
  (scanned) PDF has no text layer, so Niko reports "no readable text (may be scanned)"
  rather than guessing. Running OCR over PDF page images is not done in this release.
- **Supported inputs are PDF and text files.** `.pdf` and `text/*` (incl. `.txt`,
  `.md`, `.csv`, `.log`, `.json`); other types are declined honestly. Office formats
  (`.docx`, `.pptx`, …) are not parsed.
- **Large files are capped.** Extraction stops at ~80 PDF pages / ~200k characters
  (2 MB for text files); the UI flags when only the first part was taken, and the AI
  summary is told it saw only part of the document.
- **The summary needs an online AI provider; extraction does not.** Pulling and reading
  the text works fully offline with no key. The optional summary/Q&A step runs only when
  online with a provider configured and offline-only mode off; otherwise Niko says so and
  still shows the extracted text. The summary is grounded strictly on the extracted text
  (temperature 0.2) and instructed to say when an answer is not in the document — but, as
  with any third-party model, grounding is steered, not guaranteed.
- **Password-protected or corrupt PDFs** are reported as unreadable with a reason, not
  bypassed.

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
