# Permissions

Niko requests the **minimum** permissions needed for its features. Each is
explained below with exactly why it exists and what happens if you deny it.

## Declared permissions

| Permission | Why Niko needs it | If denied |
|------------|-------------------|-----------|
| `INTERNET` | Talk to the configured AI provider / backend (online answers, streaming). | Online AI unavailable; offline commands still work. |
| `ACCESS_NETWORK_STATE` | Detect whether you are online, and drive the orb's OFFLINE state and honest "needs internet" messages. | Network-aware behaviour degrades; app still runs. |
| `RECORD_AUDIO` | Capture your voice **only while you hold to talk**, handed to the Android speech recognizer. | You can still type to Niko; voice input is disabled. |
| `POST_NOTIFICATIONS` (Android 13+) | Show reminder notifications at the scheduled time. | Reminders are still created and listed, but no notification is posted. |
| `RECEIVE_BOOT_COMPLETED` | Re-schedule your pending reminders after a device reboot so they are not lost. | Reminders set before a reboot may not fire after it. |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MICROPHONE` | Run the optional "Hey Niko" wake word as a microphone foreground service with a visible, ongoing notification. | Only relevant if you enable the wake word; unused otherwise. |

## Optional hardware features

Both are declared `required="false"`, so Niko installs on devices that lack them:

| Feature | Used for |
|---------|----------|
| `android.hardware.microphone` | Voice input. |
| `android.hardware.camera.flash` | The flashlight ("el feneri") command. |

## Runtime permission flow

- **Microphone:** requested the first time you tap the mic button (via the
  Accompanist permissions API). If permanently denied, Niko shows how to re-enable
  it in system settings and lets you type in the meantime.
- **Notifications:** on Android 13+ a gate requests it at an appropriate moment.
  Denying it only disables reminder notifications.

## What Niko does **not** do

- No background audio recording. With the wake word **off** (the default), the
  mic is active only during an explicit push-to-talk interaction. With the wake
  word **on**, a foreground service listens for the phrase "Hey Niko" and shows a
  persistent notification the whole time it does — audio is used only to detect
  the phrase locally and is never recorded or uploaded.
- No location, contacts, SMS, call-log, or storage **read** permissions are
  requested. Opening apps like Messages/Contacts/Phone is done through official
  intents that hand control to that app — Niko does not read their data.
- No analytics or tracking permissions.
- No secrets or personal data are sent to any third party beyond the AI provider
  **you** configure.

## Network security

`res/xml/network_security_config.xml` forbids cleartext traffic by default.
Cleartext is permitted **only** for local development hosts (`10.0.2.2`,
`127.0.0.1`, `localhost`) so you can run the backend on your machine against an
emulator. All production traffic must be HTTPS.
