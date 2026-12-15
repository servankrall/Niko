# Offline Functionality

Niko works **without internet** for a set of common Turkish commands. These are
handled entirely on-device by a rule-based parser
(`offline/OfflineCommandParser.kt`) and executor — **no LLM, no network**.
Matching is tolerant of case and Turkish accents (İ/ı, ş, ğ, ö, ç, ü), so you can
speak or type naturally.

When you are offline and ask something that needs the AI, Niko tells you plainly
that it needs internet — it does not guess.

## Commands that work offline

| You say (Turkish) | Niko does |
|-------------------|-----------|
| `saat kaç` | Tells the current time. |
| `bugün günlerden ne` · `hangi gün` · `tarih` | Tells today's date. |
| `hesapla 12 * 7` · `5 + 3 kaç eder` | Evaluates arithmetic with a safe calculator (no `eval`). |
| `bana … hatırlat` · `hatırlatıcı kur` | Creates a real reminder (parses "yarın", "saat 15:00", "her gün", "20 dakika sonra", …). |
| `hatırlatıcıları göster` / `listele` | Opens the reminders list. |
| `not al: …` · `aklında tut …` · `kaydet …` | Saves a note to local memory. |
| `notlarımı aç` / `göster` | Opens your notes. |
| `projelerim` · `projeleri göster` / `listele` | Opens your projects. |
| `yeni proje: …` · `… projesi oluştur` / `kur` / `başlat` | Creates a project and opens it. |
| `… projesine devam et` · `oyunuma devam` · `kaldığım yer` · `önceki projemi hatırla` | Recalls a project and reports its stored stages / decisions / open tasks (only real data). |
| `kısa konuş` · `uzun anlat` · `esprili ol` · `profesyonel ol` · `samimi ol` | Learns a communication-style preference and keeps it across restarts. |
| `fotoğrafı oku` · `görseli analiz et` · `resmi incele` | Opens Visual Intelligence (pick/capture an image → on-device OCR offline, or AI description when online). |
| `bana ne önerirsin` · `bugün ne var` · `ne yapmalıyım` · `bana yardımcı ol` | Opens the proactive "Öneriler" screen, built only from your stored reminders and open project tasks (read-only; nothing is created without your confirmation). |
| `… araştır` · `internette … ara` · `kaynak bul` · `güncel haber` | Opens the "Araştırma" screen with your query. The **search itself needs internet + a research backend** (see below); the screen opens offline but will tell you honestly if it can't search. |
| `el feneri aç` / `kapat` · `fener aç` | Toggles the flashlight (CameraManager torch). |
| `şarj` · `pil durumu` · `batarya` | Reports battery level/charging. |
| `depolama` · `boş alan` · `disk` | Reports free storage. |
| `internet var mı` · `bağlantı durumu` | Reports network status. |
| `interneti kapat` · `çevrimdışı mod` | Switches Niko to offline mode. |
| `interneti aç` · `internet geri geldi` | Switches Niko back to online mode. |
| `… aç` / `başlat` + app name | Opens an installed app (see list below). |
| `neler yapabilirsin` · `yardım` · `komutlar` | Lists Niko's capabilities. |

### Apps Niko can open by name

Hesap makinesi · WhatsApp · YouTube · Instagram · Spotify · Kamera · Ayarlar ·
Takvim · Haritalar · Müzik · Mesajlar · Rehber · E-posta · Galeri · Telefon ·
Saat · Tarayıcı · Play Store.

Niko opens apps through official Android intents (e.g. `CATEGORY_APP_*`,
`ACTION_SET_ALARM`, dial intents). If the target app is not installed, Niko tells
you — it does not pretend it launched.

## What needs internet

Anything conversational or open-ended — general questions, explanations,
summaries, creative writing, web knowledge — is handled by the configured AI
provider and therefore needs a network connection **and** a provider configured
in Settings. See [AI_PROVIDERS.md](AI_PROVIDERS.md).

**Visual intelligence** is a mix: extracting **text** from an image (OCR) runs
fully on-device and offline; **describing/interpreting** an image uses the online
vision-capable provider. When offline or unconfigured, Niko falls back to OCR and
tells you plainly if no text was found — it never invents a description.

**Proactive suggestions** ("Öneriler") run **fully offline**: they are read only
from your stored reminders and open project tasks. Niko never invents a task, and
it only ever *proposes* a reminder — it creates one solely after you tap "Kur" in
the confirmation dialog.

**Smart research** ("Araştırma") **needs the internet and a research backend.** The
real web search runs server-side (so the search key never ships in the app), and
Niko shows the **real sources** it finds — it never fabricates sources or results.
When you are offline, or no research backend/search provider is configured, the
research screen says so plainly and offers a one-tap browser search instead. See
[AI_PROVIDERS.md](AI_PROVIDERS.md) for how to enable it.

## Speech while offline

- **Text-to-speech (Niko speaking):** uses the Android TTS engine. Many devices
  include offline Turkish TTS voices; availability depends on the device.
- **Speech-to-text (you speaking):** uses Android `SpeechRecognizer`. On most
  devices this requires network unless an offline Turkish recognition model is
  installed in system settings. If recognition is unavailable offline, Niko
  reports it and you can type instead.

Niko is honest about this: if offline STT is not available on your device, it
will say so rather than silently failing.

## Notes on reminder time parsing

`ReminderTimeParser` understands common Turkish time expressions:

- Relative: `20 dakika sonra`, `2 saat sonra`
- Day: `yarın`, `bugün`, `öbür gün`
- Clock: `saat 15:00`, `15:30`
- Repeat: `her gün`, `her hafta`

If no time is found, Niko defaults to **one hour from now** and tells you the
chosen time, so a reminder is always concrete.
