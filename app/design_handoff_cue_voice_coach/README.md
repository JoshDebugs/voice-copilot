# Handoff: Cue — Live Conversation Coach (mobile app)

## Overview
**Cue** is a mobile app activated by a single physical hardware button (the phone's side / Action button). The user presses the button at the start of a real, in-person or phone conversation. Cue listens to the conversation live, understands what's happening, and surfaces **one suggestion at a time — "what to say next"** — directly in the center of an ambient orb on screen. The suggestion updates in real time as the conversation progresses. When the user stops the session, Cue shows a recap of every cue it gave.

The product deliberately does **not** show a running transcript of the conversation. The on-screen surface stays calm: an animated particle orb with a single coaching cue floating in its center.

Design language: calm, minimal, dark, lots of negative space, one green accent. Voice activity is represented as a **particle field**, not a waveform.

## About the Design Files
The files in `source/` (`Cue.dc.html`, `ios-frame.jsx`) and the runnable `Cue_standalone.html` are **design references created in HTML** — a working prototype showing the intended look, motion, and behavior. They are **not production code to copy directly.**

`Cue.dc.html` is authored in a bespoke streaming "Design Component" HTML format (custom `<x-import>`/`<sc-if>`/`<sc-for>` tags + a `renderVals()` logic class) that only runs inside the prototyping runtime. **Do not try to port that format.** Instead, **recreate these designs in the target codebase's environment** (React Native, Swift/SwiftUI, Kotlin/Jetpack Compose, Flutter, etc.) using its established patterns, navigation, and component libraries. If no codebase exists yet, choose the most appropriate mobile framework and implement there.

`Cue_standalone.html` is a fully self-contained, offline copy of the prototype — open it in any browser to interact with the real thing (click the green orb / the "Idle" chip to run a live session, use the chips to jump between screens, use the Aurora/Mono/Halo switcher to compare visual directions).

## Fidelity
**High-fidelity (hifi).** Final colors, typography, spacing, motion timings, and copy are specified below and should be matched closely. Recreate pixel-accurately using the codebase's own UI primitives.

### Important: what is product vs. what is prototype scaffolding
The HTML page has chrome that is **only there to review the prototype** and must **NOT** ship in the app:
- The light beige page background, the "Cue" wordmark header + description line at top-left.
- The **Aurora / Mono / Halo** segmented switcher (top-right) — a tool to compare 3 visual directions.
- The horizontal row of **chips** (Onboarding · Idle · Live coaching · Recap · History · Settings) — a jump nav to inspect each screen.
- The iPhone device bezel/frame (`ios-frame.jsx`) — a mock to show the screens in context.
- The footer line "tap the glow to start a live session…".

**The actual product is only the content inside the phone screen.** Pick **one** visual direction to ship (recommended: **Aurora**, the default). The other two directions are exploration.

---

## Screens / Views
The app is a single-surface state machine with six screens. Screen is held in one state variable (`screen`).

### 1. Onboarding (`screen: 'onboarding'`)
- **Purpose**: First-run setup — explain the one-button model and let the user map the activation button.
- **Layout**: Full-bleed dark screen. Vertical flex, content centered, a primary button pinned to the bottom. Padding `84px 26px 40px`.
- **Components (top → bottom)**:
  - A small "phone" glyph: rounded rectangle `94×184`, `border-radius 22px`, `1.5px` border in `--border`, fill `--surface`. On its right edge a `4×42` accent bar (`border-radius 0 4px 4px 0`, fill = accent) representing the side button, with an expanding ring (48px circle, accent border, `cue-ringexp` animation) pulsing out from it. Margin-bottom `38px`.
  - Eyebrow label: mono, `10px`, `letter-spacing 2px`, uppercase, accent color. Text: `Set up · Step 1`. Margin-bottom `14px`.
  - Title: `29px`, weight `600`, `line-height 1.12`, `letter-spacing -.01em`, color `--text`, max-width `280px`. Text: `It listens.` / (line break) / `You just talk.`
  - Body: `15.5px`, color `--muted`, `line-height 1.5`, max-width `298px`, margin-top `16px`. Text: `Hold your side button at the start of any conversation. Cue follows along live and quietly tells you the one thing to say next.`
  - Two selectable chips, gap `10px`, margin-top `30px`: **"Side button"** and **"Action button"**. Selected chip: `1.5px` accent border, background `rgba(134,239,172,.12)`, text accent. Unselected: `1px --border`, transparent bg, `--muted` text. Padding `11px 18px`, `border-radius 12px`, `14px`/`600`. Tapping selects (`mapTo` state). Default selected: **Side button**.
  - Primary button (pinned bottom): full width, height `54px`, `border-radius 16px`, background = accent, text color `--ink`, `16px`/`600`. Text: `I'm ready`. Tapping → goes to **Idle**.

### 2. Idle / Ready (`screen: 'idle'`)
- **Purpose**: The resting state. Communicates "press the hardware button to begin." The whole screen is tappable to *simulate* the hardware press in the prototype (in production the trigger is the physical button; an on-screen tap is a convenience).
- **Layout**: Full-bleed, everything centered vertically and horizontally. Padding `60px 26px 44px`.
- **Components**:
  - Focal mark (`90×90`): two concentric `62px` circles with accent borders animating outward (`cue-ringexp`, `2.6s`, the second delayed `1.3s`), and an `18px` solid accent dot in the center breathing (`cue-core`, `3s`).
  - Eyebrow: mono `10px`, `letter-spacing 2.5px`, uppercase, `--faint`. Text: `Ready to listen`.
  - Headline: `22px`, weight `400`, `line-height 1.35`, centered, `--text`, max-width `258px`, margin-top `14px`. Text: `Press your side button to start. Cue listens in and tells you what to say next.`
  - **Side-button hint** (only if `showSideHint` is on): pinned to the right edge, vertically centered. A mono `9px` "hold" label + a `4×56` accent bar flush to the right edge (`border-radius 4px 0 0 4px`) gently pulsing (`cue-pulse`, `2.4s`). This points to where the physical button is.
- **Behavior**: tap anywhere → **startSession()** → Live.

### 3. Live coaching (`screen: 'live'`) — the core screen
- **Purpose**: Session is recording. The orb is alive; the AI's single suggestion sits in the orb's center and updates as the conversation flows. **No transcript is shown.**
- **Layout**: Full-bleed. Vertical flex: top status bar, a centered flex-1 region holding the cue, a bottom hint line. Padding `66px 26px 40px`.
- **Components**:
  - **Top status bar** (space-between):
    - Left: a `9px` red dot (`#ff5a52`) pulsing (`cue-pulse 1.1s`) + mono `11px` uppercase `letter-spacing 1.5px` `--muted` text: `Live · {timer}` where `{timer}` is `m:ss` elapsed.
    - Right: **Stop** button — pill, `1px --border`, transparent, `13px`/`600` `--text`, with a `9px` red rounded-square icon. Tapping → **Recap**.
  - **Listening indicator** (centered, above the cue): a row of 4 vertical accent bars (`4px` wide, heights `10/18/14/20`, `border-radius 99px`) bobbing via `cue-dot` (`1s`) with staggered delays (`0 / .15 / .3 / .45s`). Reads as live audio. Margin-bottom `30px`.
  - **The cue** (centered, max-width `320px`, text-align center). This is the hero. It cross-fades on every change (see algorithm):
    - Label: mono `11px`, `letter-spacing 2px`, uppercase, accent. (e.g. `Open strong`)
    - Suggestion: `27px`, weight `600`, `line-height 1.24`, `letter-spacing -.015em`, `--text`. The literal thing to say, usually in quotes. (e.g. `"Let's start with the billing redesign — it cut churn 12%."`)
    - Why: `14px`, `--muted`, `line-height 1.5`, max-width `280px`, centered, margin-top `18px`. (e.g. `Lead with a number, not the ask.`)
  - **Bottom hint**: centered mono `11px` `--faint`. Text: `listening to your conversation · speak naturally`.
- Behind everything: the particle orb (canvas) + the radial glow, shared across all screens (see below). On Live the particle **energy target is high (`0.7`)** so the orb is clearly active.

### 4. Recap (`screen: 'recap'`)
- **Purpose**: After Stop — confirm the session is saved and replay the cues Cue gave.
- **Layout**: Full-bleed. Header block, a scrollable list (flex-1), a primary button pinned bottom. Padding `74px 0 40px` (horizontal padding applied per-block at `26px` / list at `22px`).
- **Components**:
  - Eyebrow: mono `10px` accent uppercase. Text: `Session recap`.
  - Title: `30px`/`600`, `letter-spacing -.015em`. Text: `That went well.`
  - Meta: mono `13.5px` `--faint`, margin-top `8px`. Text: `Check-in with Dana · {timer} · {cueCount} cues`.
  - Section label: mono `10px` uppercase `--faint`, padding `26px 26px 10px`. Text: `Cues Cue gave you`.
  - Scrollable list of cue cards (gap `9px`): each card padding `13px 16px`, `border-radius 15px`, `1px --border`, bg `--surface`. Inside: mono `9px` accent uppercase label + `14.5px` `--text` suggestion line.
  - Primary button (pinned): margin `16px 22px 0`, height `54px`, `border-radius 16px`, accent bg, `--ink` text, `16px`/`600`. Text: `Done`. Tapping → **Idle**.

### 5. History / Conversations (`screen: 'history'`)
- **Purpose**: List of past coached sessions, each reopenable.
- **Layout**: Header block + scrollable list. Padding `70px 0 30px`.
- **Components**:
  - Title `28px`/`600` (`Conversations`) + sub `13px` `--faint` (`Every session Cue coached, with its cues saved.`).
  - Scrollable list (gap `8px`, horizontal padding `18px`). Each row is a button: flex row, gap `14px`, padding `15px 16px`, `border-radius 16px`, `1px --border`, bg `--surface`. Left: `8px` accent dot. Middle (flex-1, truncates): title `15.5px`/`500` `--text` + mono `11px` `--faint` meta. Right: a `›` chevron in `--faint`.
  - Sample data (title · meta): "Salary check-in with Dana" · "just now · 4 cues"; "First call with a new client" · "today, 11:30 · 7 cues"; "Hard feedback for Sam" · "yesterday · 5 cues"; "Landlord about the deposit" · "Mon · 3 cues"; "Reconnecting with an old friend" · "Sun · 6 cues"; "Pitch to the design team" · "last week · 9 cues".
  - Tapping a row → **Recap** (opens that session).

### 6. Settings (`screen: 'settings'`)
- **Purpose**: Configure the hardware trigger, coaching behavior, and general options.
- **Layout**: Title + scrollable list of grouped sections (gap `22px`). Padding `70px 0 30px`, list horizontal padding `22px`.
- **Pattern**: Each group = a mono `10px` uppercase `--faint` header + a rounded card (`border-radius 18px`, `1px --border`, bg `--surface`) of rows. Each row: `15px 16px` padding, `15.5px` `--text` label on the left (flex-1), and on the right either a value (`14px` `--muted`), a `›` chevron, or a toggle. Rows separated by a `1px --border` bottom divider except the last.
- **Groups & rows**:
  - **Hardware**: Activation → "Side button"; Press style → "Hold to talk"; Haptic feedback → **toggle** (default on).
  - **Coaching**: Coaching style → "Direct"; Whisper in earbuds → **toggle** (default on); One cue at a time → **toggle** (default on).
  - **General**: Language → "English (US)"; Privacy & on-device mode → `›`; About Cue → `›`.
- **Toggle component**: track `46×28`, `border-radius 99px`; on = accent bg, off = `rgba(255,255,255,.16)`. Knob `22×22` circle, top `3px`, slides left `3px ↔ 21px`, `transition .2s`; knob color on = `--ink`, off = `#fff`.

---

## Interactions & Behavior

### Navigation / state transitions
- `onboarding` --(I'm ready)--> `idle`
- `idle` --(hardware press / tap orb)--> `startSession()` --> `live`
- `live` --(Stop)--> `recap`
- `recap` --(Done)--> `idle`
- `history` row tap --> `recap`
- (Prototype only) chips jump directly to any screen; `goScreen('live')` loads a *static* snapshot (timer `1:12`, second cue shown) without running the timed sequence.

### startSession()
1. Clear all timers. Set `screen='live'`, `sessSecs=0`, `coachIdx=0`, `coach=null`, `cueVisible=true`.
2. Start a 1-second interval incrementing `sessSecs` (drives the `m:ss` timer).
3. After `600ms`, call `_showCue(0)`.

### _showCue(i) — the real-time cue cycling algorithm (KEEP INTACT)
```
_showCue(i):
  if i >= CUES.length: return            // stop on the last cue; it stays on screen
  setState(coachIdx=i, coach=CUES[i], cueVisible=false)   // start hidden
  after 60ms:
    setState(cueVisible=true)            // triggers the fade/translate-in
    after 3700ms:
      _showCue(i+1)                      // advance to next cue
```
The cue container animates purely via CSS transition on `opacity` + `transform` (no remount): visible = `opacity:1; transform:none`, hidden = `opacity:0; transform:translateY(12px)`, `transition: opacity .45s ease, transform .45s ease`. So each new cue fades down-to-up as the previous fades out. Total dwell per cue ≈ `60ms + 3700ms`.

### stop()
Clear all timers, set `screen='recap'`. (Elapsed `sessSecs` is preserved and shown in the recap meta.)

### Toggles & button mapping
Local boolean state; tapping flips with a `.2s` knob slide. Button-map chips set `mapTo` to `'side'` or `'action'`.

---

## State Management
State variables (single component / view-model):
- `screen`: `'onboarding' | 'idle' | 'live' | 'recap' | 'history' | 'settings'`
- `coach`: the current cue object `{ label, text, why }` or null
- `coachIdx`: index into `CUES`
- `cueVisible`: boolean — drives the cross-fade of the cue
- `sessSecs`: integer — elapsed session seconds (formatted `m:ss`)
- `mapTo`: `'side' | 'action'` — onboarding button mapping
- `settings`: `{ haptics, aloud, oneStep }` booleans
- (prototype-only visual prop) `direction`: `'A' | 'B' | 'C'`
Timers to manage/clear on transitions & teardown: the per-second session timer, and the cue-advance timeout chain.

### Content data
`CUES` (the scripted coaching suggestions for the demo "salary negotiation" session — replace with live model output in production):
1. label `Open strong` · text `"Let's start with the billing redesign — it cut churn 12%."` · why `Lead with a number, not the ask.`
2. label `Make the ask` · text `"Given that, I'd like to move my salary to $145k."` · why `They just agreed you're valuable — ask now.`
3. label `Hold the silence` · text `Say nothing. Let them respond first.` · why `Whoever speaks first usually concedes.`
4. label `Lock the next step` · text `"Can we agree to revisit this by Friday?"` · why `Leave with a commitment, not a maybe.`

> In production, `CUES` is produced live by the speech + reasoning pipeline. The UI contract is unchanged: a stream of `{ label, text, why }` objects, each rendered one at a time in the orb, newest replacing the previous with the cross-fade.

---

## The particle orb (shared background visualization) — KEEP INTACT
A full-screen `<canvas>` sits behind every screen (`z-index 0`, `pointer-events none`), plus a soft radial-gradient glow div centered around `top:38%` that slowly scales (`cue-scale`, `5.5s`).

**Algorithm** (requestAnimationFrame loop, drawn at devicePixelRatio, capped 2):
- Create `N` particles, `N = round(baseCount × particleDensity)`. Each: random position; random base angle `a`; speed `sp ∈ [0.15, 0.65]`; radius `r = size × (0.5–1.4)`; phase `tw`.
- An `energy` value lerps toward a per-screen target each frame: `energy += (target - energy) × 0.05`.
  - Targets: `idle 0.34`, `live 0.7`, `recap 0.14`, `onboarding 0.42`, `history 0.1`, `settings 0.08`.
- Per frame, per particle: `tw += 0.02`; travel angle = `a + sin(tw) × 0.6`; step = `sp × (0.25 + energy × 1.7)`; advance x/y; wrap around edges with a 12px margin. Twinkle `tw_amt = 0.55 + 0.45·sin(tw·2)`; alpha = `baseAlpha × tw_amt × (0.45 + energy × 0.75)`; draw a filled circle of radius `r × (0.8 + energy × 0.7)`.
- So higher energy = faster, larger, brighter particles. The orb is calm at rest and energetic during Live.

Per-direction particle config (`baseCount`, `size`, color, `baseAlpha`):
- **Aurora (A)**: count `62`, size `1.7`, color `rgba(134,239,172, α)`, alpha `0.6`.
- **Mono (B)**: count `44`, size `1.2`, color `rgba(236,238,236, α)`, alpha `0.5`.
- **Halo (C)**: count `84`, size `2.1`, color `rgba(120,240,180, α)`, alpha `0.62`.

In production you only need the one shipped direction's config.

---

## Design Tokens

### Color — ship the "Aurora" theme
Applied as CSS custom properties on the screen root; the prototype swaps them per direction. Aurora values:
- `--bg`: `#0a0c0b` (near-black, slightly green-tinted) — app background
- `--accent`: `#86efac` (mint green) — the single accent: cues, dots, primary buttons, active states
- `--ink`: `#06210f` (very dark green) — text/!icon color **on** accent fills (e.g. button labels)
- `--text`: `rgba(255,255,255,.94)` — primary text
- `--muted`: `rgba(255,255,255,.56)` — secondary text
- `--faint`: `rgba(255,255,255,.34)` — tertiary/labels
- `--surface`: `rgba(255,255,255,.05)` — card / row fills
- `--border`: `rgba(255,255,255,.10)` — hairline borders & dividers
- `--glow`: `rgba(134,239,172,.42)` — radial orb glow
- Live "recording" red: `#ff5a52`
- (Alternate themes for reference — **Mono**: same accent, near-zero white glow `rgba(255,255,255,.10)`, flatter surfaces `rgba(255,255,255,.028)`, brighter text. **Halo**: accent `#7df0b4`, stronger glow `rgba(124,240,180,.6)`, more elevated surfaces `rgba(255,255,255,.07)`/`.14` borders.)
- Accent alternatives offered as a tweak: `#86efac`, `#7be0c4`, `#a9ef7a`, `#e8ebe6`.

### Typography
- UI font: **Hanken Grotesk** (Google Fonts), weights 300/400/500/600/700. Fallback `system-ui, sans-serif`.
- Mono font (labels, timers, metadata): **JetBrains Mono** (Google Fonts), weights 400/500. Fallback `ui-monospace, monospace`.
- Type scale used: display/title `30–32`/600; screen titles `28`/600; live cue `27`/600; idle headline `22`/400; body `15.5–17`/400–500; row labels `15.5`; values `14`; mono eyebrows `10–11` uppercase with `1.5–2.5px` letter-spacing; mono fine print `9–13.5`.
- Headlines use slightly negative tracking (`-.01em` to `-.015em`).

### Spacing / radius / motion
- Screen padding: top `66–84px` (clears status bar / dynamic island), sides `22–26px`, bottom `30–44px` (clears home indicator).
- Radii: primary buttons & cards `16px`; setting/history cards `15–18px`; chips/pills `99px` (full); device frame `48px`.
- Button heights: primary `54px`, secondary `50px`.
- Toggle: track `46×28`, knob `22`, slide `.2s`.
- Animations (all CSS keyframes, ease-in-out unless noted):
  - `cue-scale` (glow breathe) `5.5s`
  - `cue-core` (idle center dot) `3s`
  - `cue-ringexp` (expanding rings, ease-out) `2.2–2.6s`
  - `cue-pulse` (opacity pulse: live red dot `1.1s`, side hint `2.4s`)
  - `cue-dot` (listening bars, translateY) `1s`, staggered
  - `cue-fade` / `cue-bubble` (entrance) `.3s`
  - Cue cross-fade: `opacity/transform .45s ease`
  - Toggle/segment transitions `.15–.2s`

---

## Assets
- **No raster assets / no custom artwork.** All visuals are CSS, simple SVG shapes (circles/rects), and the canvas particle field.
- **Fonts**: Hanken Grotesk + JetBrains Mono from Google Fonts (swap to your app's equivalents — any clean grotesque + a mono).
- **Device frame** (`source/ios-frame.jsx`): a *prototype-only* iOS bezel/status-bar mock. Do not ship it; render the screens in your real app shell.
- **Icons** used are trivial (chevron `›`, close `✕`, rounded-square stop, dots/bars) — use your icon set.

## Tweakable parameters exposed in the prototype
- `accentColor` (default `#86efac`) — the single accent.
- `particleDensity` (`0.4`–`1.6`, default `1`) — multiplies particle count.
- `showSideHint` (default true) — the idle right-edge hardware-button hint.

## Files
- `Cue_standalone.html` — self-contained, offline, runnable prototype (open in a browser). **Best way to feel the real motion & timing.**
- `source/Cue.dc.html` — annotated source of the prototype (custom streaming-HTML format; read for exact values/copy, don't port the format).
- `source/ios-frame.jsx` — the prototype's iOS device-frame mock (reference only; not part of the product).
- `CLAUDE_CODE_PROMPT.md` — a ready-to-paste prompt for Claude Code.

## Out of scope for this prototype (you will need to add for production)
- The real hardware-button binding (iOS Action Button intent / Android assistant key) and background activation.
- Live audio capture, on-device speech-to-text, diarization, and the model that turns the conversation into `{label, text, why}` cues.
- Earbud "whisper" TTS output, persistence/sync of history, privacy/on-device mode, permissions, and empty/error/permission-denied states.
