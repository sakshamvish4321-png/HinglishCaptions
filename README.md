# HinglishCaptions (Android) — v1.2.0

CapCut-style auto-caption Android app built with **Kotlin, Jetpack Compose, Material 3, Media3 (ExoPlayer + Transformer), DataStore, EncryptedSharedPreferences, and OkHttp**.

## What's New in v1.2.0
- **Caption X & Y Alignment & Free Move:** Drag captions directly on the video preview with center snap guides, or fine-tune using **X Path**, **Y Path** sliders, directional nudge buttons (`◀ ▶ ▲ ▼`), quick snap chips (`Left/Center/Right` & `Top/Center/Bottom`), and **Multi-line Text Alignment** (`Left`, `Center`, `Right`) with 1:1 WYSIWYG parity in exported videos.

## Highlights from v1.1.0
- **25 Caption Font Styles:** Bundled curated creator fonts (`Poppins Black`, `Montserrat`, `Bebas Neue`, `Anton`, `Oswald`, `Teko`, `Bangers`, `Luckiest Guy`, `Titan One`, `Permanent Marker`, `Pacifico`, `Lobster`, `Caveat`, `Satisfy`, `Righteous`, `Russo One`, `Audiowide`, `Black Ops`, `Press Start 2P`, `Rubik Glitch`, `JetBrains Mono`, `Playfair Display`) plus system classics.
- **Text Case Changer:** Instant non-destructive switching between `Original`, `UPPERCASE`, `lowercase`, `Title Case`, and `Sentence case` across live preview and exported video.
- **Neon Text Glow:** Toggleable multi-pass text glow with adjustable intensity and custom neon color swatches.
- **30 Ready-to-Use Templates & 10 Animation Presets:** Category-filtered templates (`Viral`, `Neon`, `Desi`, `Minimal`, `Bold`, `Aesthetic`) and 10 rendering presets (`Bold Bounce`, `2-3 Word Box`, `Big Center Pop`, `Pill Banner`, `Karaoke Flow`, `Underline Pop`, `Neon Outline`, `Spotlight`, `2-Word Stack`, `Cinema Strip`).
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
