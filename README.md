# ArtNovaX 🎨
_Distraction-Free Digital Art Therapy_

ArtNovaX is a distraction-free mobile art therapy app designed to support mental well-being through focused creativity.  
It combines guided art therapy sessions, a responsive drawing canvas, and optional AI-powered emotion awareness — all wrapped in a calm, culturally sensitive experience.

> ⚠️ **Disclaimer:** ArtNovaX is **not** a replacement for professional mental health care. It is a wellness/therapeutic support tool and should be used alongside, not instead of, clinical care where needed.

---

## ✨ Core Idea

Most digital art apps live inside noisy, multi-tasking devices full of notifications, social feeds, and multitasking.  
ArtNovaX flips this: it creates a **sanctuary** for art therapy by:

- Locking the user into **full-screen, distraction-free sessions**
- Providing **guided, therapist-informed exercises**
- Prioritizing **emotional benefit over artistic skill**
- Supporting **offline use** and **culturally resonant content** (starting with African contexts)

---

## 🎯 MVP Goals

For the first version (MVP), ArtNovaX will focus on:

1. **Distraction-Free Sessions**
    - Full-screen immersive UI with minimal chrome
    - Guidance to enable OS-level Focus/DND / Guided Access
    - Session auto-pause if the app is backgrounded or split-screened

2. **Guided & Therapeutic Flows**
    - Time-bound sessions (e.g. 8–15 min) with step-by-step guidance
    - Session types: *breathe*, *draw*, *reflect*, *audio guidance*
    - “Why this helps” explanation for each module (plain language, therapy-first)

3. **Personalization & Emotional Awareness**
    - Optional pre/post mood checks (PHQ-2 + emoji scale)
    - Rule-based recommendations (e.g. “gentler sessions” when low)
    - On-device affect detection (facial emotion) as an **opt-in beta** — no raw video stored

4. **Creative Canvas**
    - Responsive drawing/painting tools (pen, brush, marker, eraser, layers)
    - Low-latency stylus support (pressure/tilt, palm rejection)
    - Undo/redo, autosave, crash recovery, export (PNG / JPEG)

5. **Offline & Progress**
    - Downloadable session packs (e.g. “Ubuntu Flow”, “Grounding Through Color”)
    - Full session flow works offline; syncs when back online
    - Progress: streaks, total time, mood trends (if enabled), gentle reminders

6. **Accessibility, Safety & Culture**
    - WCAG-aligned colors, screen-reader labels, captions/transcripts
    - Visible crisis-support link and risk-aware nudges (if PHQ-2 ≥ threshold)
    - African-inspired starter pack (themes, prompts, music textures)
    - Clear consent, privacy controls, export/delete data options

---

## 🧱 Tech Stack

- **Kotlin** and **Compose Multiplatform** for every platform
- Android phones and tablets, and Windows desktop; iOS and macOS follow after the beta
- **Ktor** backend: [artnovax-ktor](https://github.com/SimbaSimbiri/artnovax-ktor)

```text
shared/      screens, theme, navigation, and everything not tied to a platform
androidApp/  Android start-up, icon, and splash screen
desktopApp/  the desktop window and installer
```

The theme follows [artnovax.org](https://artnovax.org): burgundy on ivory, with
Fraunces for headings and Inter for text. Both fonts are under the SIL Open Font
License; see `licenses/`.

---

## 🚀 Running the App

Open the project in Android Studio Rabbit 2 (2026.2.2) or later and run `androidApp`, or use:

```text
./gradlew :androidApp:installDebug   install on a connected Android device
./gradlew :desktopApp:run            open the desktop app
./gradlew :shared:jvmTest            run the tests
```

GitHub runs the tests and builds both apps for every pull request.

---

## 🚦 Status

The foundation is in place: shared theme, navigation that adapts to phones,
tablets, and desktop windows, and tests. Next is a drawing canvas, measured on
real devices.
