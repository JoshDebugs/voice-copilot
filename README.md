# Voice Copilot (Android)

A personal real-time AI conversation copilot. See [ARCHITECTURE.md](ARCHITECTURE.md)
for the full design and roadmap.

**Status: Phase 4 — Conversation memory.** Recording + live transcript + **Me/Them**
speaker labels, plus a **hierarchical memory** that persists every line to a local
**Room** database and keeps a **running summary** + a **structured fact store**
(names, goals, promises…), refreshed ~every 30s by an LLM. Tap the brain icon to view it.

## Conversation memory

Tap the **brain icon** to see what the app remembers:
- **Running summary** — a cumulative summary, refreshed ~every 30s while recording.
- **Facts** — names, goals, promises, objections, etc., extracted incrementally.

This uses a pluggable `LlmProvider`:
- **No Gemini key →** mock memory (placeholder summary, no facts).
- **With a key →** real **Gemini Flash** summaries + fact extraction.

Add a Gemini key in **Settings** (free at `aistudio.google.com/apikey`). The
speech-to-text (Deepgram) and reasoning (Gemini) keys are independent.

## Live transcription (Deepgram)

- **No key →** a built-in **mock** transcriber streams scripted text so the UI
  works fully offline.
- **With a key →** real-time **Deepgram** streaming (punctuation, timestamps,
  speaker labels).

To add a key: tap the **gear** in the app → paste your **Deepgram API key** →
**Save** (takes effect on the next recording). Get one free at
`console.deepgram.com` (≈$200 credit, no card): **API Keys → Create a New API Key**.

## Speaker detection (Me vs Them)

Deepgram diarises speakers (`S0/S1/…`); the app resolves those to **Me / Them**:

- **Auto:** the first speaker to hold the floor is assumed to be "Me" (you press
  record, then tend to speak first), and the choice stays stable for the session.
  Speaker chips show each person's talk-time share.
- **Correct it:** tap a speaker chip to mark that person as "Me".

Persistent, cross-session voiceprint enrollment (an on-device embedding matcher)
is the planned upgrade, behind the same `SpeakerIdentifier` interface.

## Prerequisites

This project **builds and deploys from the command line on this machine**
(verified 2026-06-30 on a Nothing Phone (1)). The toolchain is present via Homebrew:

- **Android SDK:** `/opt/homebrew/share/android-commandlinetools` (platform
  `android-35`, build-tools `35.0.0`, `platform-tools/adb`). `local.properties`
  points `sdk.dir` here.
- **JDK 17** at `/opt/homebrew/opt/openjdk@17/...` — the build MUST use this. The
  system JDK (25/26) and the Homebrew `gradle` (9.x) are too new for AGP 8.7.
- The **Gradle wrapper (8.11.1)** is committed, so `./gradlew` is self-contained.

Android Studio also works (open the folder, let it sync, Run) and brings its own
compatible JDK + SDK if you prefer a GUI.

## Build & run (CLI)

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
ADB=/opt/homebrew/share/android-commandlinetools/platform-tools/adb

# Build + run unit tests
./gradlew :app:testDebugUnitTest :app:assembleDebug

# Install to the connected device (-g auto-grants mic + notification perms)
"$ADB" install -r -g app/build/outputs/apk/debug/app-debug.apk

# Launch
"$ADB" shell am start -n com.voicecopilot/.MainActivity
```

On the device, tap the mic button to start; the timer and waveform animate, a
"Recording in progress" notification appears, and the system shows a green mic
privacy dot. Tap again (or the notification's **Stop**) to finish.

## Where recordings go

WAV files are written to the app's private external storage:
`Android/data/com.voicecopilot/files/recordings/` on the device. Pull one with:

```
adb pull /sdcard/Android/data/com.voicecopilot/files/recordings/
```

They are git-ignored — personal conversation audio must never be committed.

## Phase 1 acceptance check

Verified on device 2026-06-30 (Nothing Phone (1)):

- [x] Timer is sample-accurate and the waveform reacts to input. A `.wav` pulled
      from the device parses as a valid WAV (RIFF/WAVE, exact chunk sizes,
      16 kHz / mono / 16-bit).
- [x] Foreground service runs with `FOREGROUND_SERVICE_TYPE_MICROPHONE` and an
      ongoing notification, so recording continues when backgrounded.
- [x] Rapid stop→restart records cleanly (no "mic busy" / Error state).
- [ ] 60+ minute continuous recording — not yet run end-to-end.
- [ ] Playback by ear — pull a file and listen to confirm audio quality.

## Project layout (packages mirror the future module boundaries)

```
com.voicecopilot
├── CopilotApplication / MainActivity
├── core.audio          AudioRecorder (+ PCM stream), WavFileWriter, AudioConfig
├── core.datastore      SettingsRepository (DataStore: Deepgram key)
├── core.designsystem   Compose theme
├── domain.stt          SttProvider interface + transcript models
├── speech              RoutingSttProvider · deepgram/ · mock/
├── conversation        TranscriptionController + TranscriptState
├── di                  AppModule (OkHttp, SttProvider binding)
├── service             RecordingService (foreground, mic type)
└── feature             live/ (recording + transcript) · settings/ (API key)
```
