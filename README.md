# HinglishCaptions (Android) — v1.3.0

CapCut-style auto-caption Android app built with **Kotlin, Jetpack Compose, Material 3, Media3 (ExoPlayer + Transformer), DataStore, EncryptedSharedPreferences, and OkHttp**.

## What's New in v1.3.0
- **Caption Resizing (Chota / Bada):** Pinch-to-zoom directly on the video preview plus quick **A- / Slider / A+** resize controls (`14–72sp`) in both Align & Move and Glow & Style panels.
- **In-App GitHub Updater:** Check for new releases, download directly inside the app, verify **SHA-256 checksum & signing certificate**, and install in-place without uninstalling or visiting GitHub.
- **35 Font Styles & 50 Templates:** Added 10 new open-source Google Fonts (`Bungee`, `Shrikhand`, `Archivo Black`, `Chewy`, `Kalam`, `Orbitron`, `Silkscreen`, `Creepster`, `Abril Fatface`, `Cinzel`) and 20 fresh creator templates.
- **Pro Typography Controls:** Primary text color picker, letter spacing, line height, box opacity, shadow toggle, and custom words-per-line override (`Auto` / `1–6`).
- **Copy SRT Subtitles:** One-tap SRT export in Editor and Export tabs.
- **Cleaner UI & Fixes:** Taller preview canvas, switching templates preserves custom X/Y alignment, Device Check Refresh is clickable, edge-safe horizontal clamping prevents clipping, and expanded Hinglish emoji hints.
- **Persistent Release Signing:** Signed via GitHub Actions Secrets with a persistent PKCS12 keystore so future updates install smoothly in-place.

## Highlights from v1.2.0 & v1.1.0
- **Caption X & Y Alignment & Free Move:** Drag captions directly on the video preview with center snap guides, directional nudge buttons, and multi-line alignment.
- **Text Case Changer & Neon Text Glow:** Instant non-destructive switching between `Original`, `UPPERCASE`, `lowercase`, `Title Case`, and `Sentence case`, plus multi-pass neon glow.
- **About Us:** App info dialog with `@credit saksham17ishere` and direct Instagram follow link.

## Core Features
- **Roman-Script Hinglish Captions:** Extracts compact AAC/M4A audio and transcribes Hindi/Hinglish speech into Roman script with word-level `start_ms` / `end_ms` timestamps.
- **Interactive Word-by-Word Editor:** Media3 `ExoPlayer` preview with 1:1 synced `Canvas` caption overlay, scrub bar, and tappable word timeline to edit text, tweak millisecond timings, delete, or add words.
- **Fast Hardware Export (Zero Quality Loss):** Background `ForegroundService` (`CaptionExportService`) powered by Media3 `Transformer` + `OverlayEffect` (`BitmapOverlay`) preserving original resolution, original FPS, hardware H.264 encoding, audio pass-through, and direct save to **Movies/HinglishCaptions** in Gallery.
- **Unlimited Video Length & Crash-Safe Resume:** Splits long audio into ~5-minute overlapping chunks (`300s`, `3s` overlap), saves every finished chunk locally, and supports resuming from the exact interrupted chunk.
- **Multi-Provider AI & Error Resilience:** Supports **Gemini API**, **Custom OpenAI-Compatible APIs**, and **Whisper-Style STT**.

## Build
```bash
gradle :app:testDebugUnitTest :app:assembleDebug
```
