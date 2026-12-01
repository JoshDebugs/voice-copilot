# Voice Copilot — Architecture

A **personal-use** Android prototype: a real-time conversation copilot. Press one
button → it records, transcribes, tracks who said what, builds memory, reasons
about the conversation, and surfaces stable, confidence-scored coaching, then
produces a debrief when you stop.

> **Scope & ethics.** This is a personal learning project. Recording is always
> started explicitly by the user, with a visible foreground-service indicator. No
> hidden capture, no Android-security bypass. Inferences about emotion / intent /
> deception are treated as **confidence-scored hypotheses, never verdicts.**
> Recording other people may require their consent depending on your jurisdiction.

## Approved decisions (2026-06-30)

| Decision | Choice |
|----------|--------|
| Compute model | **Hybrid** — cloud for v1 quality, on-device adapters behind interfaces for a later privacy/offline mode |
| Speech-to-text | **Deepgram** (streaming) first, behind a `SttProvider` interface |
| LLM reasoning | **Gemini Flash** (fast loop) first, behind an `LlmProvider` interface; bigger model for the debrief |
| v1 live UI | **Single-screen Compose dashboard** (floating overlay deferred to Phase 8) |

## The pipeline

Everything is one streaming pipeline of Kotlin Flows, running inside a foreground
service, with each stage swappable behind an interface:

```
AudioRecord → RingBuffer → VAD → STT(stream) → Diarizer/SpeakerID
                                                      ↓
                                          Conversation Memory
                                   (recent window + running summary + facts)
                                                      ↓
                              (debounced on turn-end / silence — NOT every 2s)
                                                      ↓
                                          Reasoning Engine (LLM, JSON)
                                                      ↓
                                  Suggestion State (smoothing / dedup / decay)
                                                      ↓
                                          Live UI  ───  (on stop) ──→ Debrief
```

## Key design rules

1. **Speaker ID = "me vs them", not perfect N-speaker diarization.** Enroll the
   user's voice once → match incoming segments by embedding similarity. Robust
   from a single phone mic; cloud labels handle the "others".
2. **Hierarchical memory** keeps a 1hr+ conversation within a bounded token
   budget: recent verbatim window + periodically-refreshed running summary +
   structured fact store. No vector DB until conversations exceed context.
3. **Reasoning is event-triggered and debounced** (turn-end / silence), never a
   fixed 2-second loop — the single biggest lever on latency, cost and quality.
4. **Suggestion stability layer** smooths/dedupes/decays advice so it reads like
   a calm strategist, not a twitchy ticker.
5. **Provider abstraction** (`SttProvider`, `LlmProvider`, `Diarizer`) means
   swapping Deepgram↔Whisper or Gemini↔Claude is a DI binding change.

## Latency & cost (realistic)

- Advice headline **~1–1.5s after a turn ends**; full structured JSON ~1.5–2.5s.
  "<2s after every word" is the wrong goal — we trigger on turn boundaries.
- Rough cost: streaming STT ~$0.25–0.50/hr + debounced Flash reasoning
  ~$0.50–2/hr ⇒ **~$1–3/hr**, tunable via reasoning cadence. (Prices drift.)

## Module strategy

Phase 1 ships as a **single Gradle module** whose packages mirror the target
module boundaries (`core.audio`, `service`, `feature.live`, `core.designsystem`).
Splitting into Gradle modules (`:speech`, `:ai`, `:memory`, `:analytics`, …)
becomes a mechanical move once compile-time isolation earns its cost (~Phase 4–5).

## Roadmap

| Phase | Deliverable | Done-when |
|-------|-------------|-----------|
| **1** ✅ | Recording: AudioRecord + foreground service + WAV + live UI | Records 60+ min, no freeze, WAV plays back |
| **2** ✅ | Live transcription (`SttProvider`: Deepgram streaming + mock fallback) | Transcript streams under the timer with speaker labels + interim/final; verified on-device (mock) |
| **3** ✅ | Speaker detection (Deepgram diarize + first-speaker default, manual override) | Diarised indices → "Me"/"Them" + talk-time; per-speaker-run split; tap a chip to correct; Deepgram key verified connecting, logic unit-tested |
| **4** ✅ | Hierarchical memory: Room + running summary + fact store (`LlmProvider`: Gemini + mock) | Utterances persisted; summary refreshes ~30s; facts extracted; Memory screen; logic unit-tested |
| **5** ✅ | Reasoning engine (`ReasoningEngine`: debounced + single-flight; `ConversationAnalyzer` → `NextMove`; `NextMoveParser`; 7 `CoachMode` lenses; Gemini 2.5-flash + mock) | **Next-move** copilot: one decisive move (one word→one sentence) + confidence within ~1.5s of a pause; Next-move card + lens picker; logic unit-tested. Deep read (intent/emotion/power/risk) deferred to the Phase-7 debrief. |
| 6 | Recommendations + stability layer + modes | Advice is stable; mode changes the coaching style |
| 7 | Post-conversation debrief (WorkManager) + **deep read** (intent/emotion/power/risk) | Full report + deep analysis generated and saved on stop |
| 8 | Optimization + floating overlay + on-device STT | 1hr within battery budget; overlay over other apps |

## Tech stack

Kotlin · Jetpack Compose · Coroutines/Flow · Hilt (DI) · Room + DataStore ·
Foreground Service + WorkManager · AudioRecord · OkHttp/Ktor WebSocket +
kotlinx.serialization · Testing: JUnit + Turbine + MockK + Compose UI tests · Timber.
