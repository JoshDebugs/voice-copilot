# Claude Code prompt — recreate "Cue"

Paste the block below into Claude Code, with this whole `design_handoff_cue_voice_coach/` folder available in the repo. Fill in the two bracketed lines.

---

You are implementing a mobile app called **Cue** in [DESCRIBE YOUR CODEBASE — e.g. "this React Native + Expo app" / "a new SwiftUI app" / "our existing Flutter project"].

In this folder you have a complete high-fidelity design handoff:
- `README.md` — the full spec: every screen, exact colors/typography/spacing/copy, the state machine, and two algorithms that **must be preserved exactly**.
- `Cue_standalone.html` — a runnable prototype. Open it in a browser to see the real motion and timing before you build. Click the green orb (or the "Idle" chip) to run a live coaching session; use the chips to jump between screens.
- `source/Cue.dc.html` — the prototype source for exact values and copy. **Do not port this file's format** — it's a bespoke streaming-HTML prototype format. Recreate the designs natively in this codebase using its own components, navigation, and styling patterns.

**What Cue is:** a single-hardware-button voice app. The user presses their phone's side/Action button at the start of a real conversation; Cue listens live and shows **one suggestion at a time — "what to say next"** — floating in the center of an ambient particle orb, updating in real time. It deliberately shows **no transcript**. On stop, it shows a recap of the cues.

**Build all six screens** as specified in the README: Onboarding, Idle/Ready, **Live coaching** (the core), Recap, History, Settings. Match the hifi visuals: ship the **Aurora** theme (dark `#0a0c0b` bg, single mint-green accent `#86efac`, Hanken Grotesk + JetBrains Mono type), the radii, the motion timings, and the exact copy.

**Keep the logic and algorithms intact — this is the priority:**
1. **The state machine** and all transitions exactly as in the README (onboarding→idle→live→recap→idle; history→recap; toggles & button-mapping).
2. **`_showCue(i)` — the real-time cue cycling**: set the new cue hidden, fade it in (`~60ms` later), hold `~3700ms`, then advance; the last cue stays. Cross-fade via opacity+translateY `.45s ease`, no remount. Session timer ticks each second and shows `m:ss`.
3. **The particle-orb canvas algorithm**: N particles drifting with `sin`-perturbed angle; a per-screen `energy` target that the actual energy lerps toward at `0.05`/frame (idle `0.34`, live `0.7`, others low); speed/size/brightness all scale with energy; edge wrapping; alpha twinkle. Use the Aurora particle config. Render on a real canvas at devicePixelRatio.

**Important — what NOT to ship:** the light page background, the "Cue" header text, the Aurora/Mono/Halo switcher, the screen-jump chips, and the iOS device-frame mock (`ios-frame.jsx`) are all **prototype scaffolding only**. The product is just the phone-screen content. Render it in this app's real shell/navigation.

**Architect for real data:** the `CUES` array in the prototype is scripted demo content (a salary-negotiation session). Structure the Live screen so the cue stream is fed by a provider/view-model that, in production, comes from live audio → speech-to-text → a reasoning model emitting `{ label, text, why }` objects. For now, drive it from the same scripted array so behavior matches the prototype, but isolate that behind an interface I can later swap for the live pipeline. Stub (don't implement) the hardware-button binding, audio capture, STT, TTS "whisper", and persistence — leave clear TODOs.

Start by reading `README.md` end to end and opening `Cue_standalone.html`, then propose a short file/component plan before implementing.
