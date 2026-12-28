# HinglishCaptions (Android)

CapCut-style auto-caption Android app built with **Kotlin, Jetpack Compose, Material 3, Media3 (ExoPlayer + Transformer), DataStore, EncryptedSharedPreferences, and OkHttp**.

## Features
- **Roman-Script Hinglish Captions:** Extracts compact AAC/M4A audio and transcribes Hindi/Hinglish speech into Roman script (e.g., `"aaj hum video banayenge"`) with word-level `start_ms` / `end_ms` timestamps — never translating Hindi into English.
- **3 Dynamic Caption Presets + Customization:**
  1. **Bold Bounce:** Bold white text, bright yellow active word, bounce scale pop.
  2. **2–3 Word Box:** 2–3 words per line with a rounded highlight pill behind the spoken word.
  3. **Big Center Pop:** Large punchy single-word center pop.
  - Customize font family, size, highlight/box colors, Top/Center/Bottom position, and Hinglish emojis.
- **Interactive Word-by-Word Editor:** Media3 `ExoPlayer` preview with 1:1 synced `Canvas` caption overlay, scrub bar, and tappable word timeline to edit text, tweak millisecond timings, delete, or add words.
- **Fast Hardware Export (Zero Quality Loss):** Background `ForegroundService` (`CaptionExportService`) powered by Media3 `Transformer` + `OverlayEffect` (`CanvasOverlay`) preserving original resolution, original FPS, hardware H.264 encoding, audio pass-through, and direct save to **Movies/HinglishCaptions** in Gallery.
- **Unlimited Video Length & Crash-Safe Resume:** Splits long audio into ~5-minute overlapping chunks (`300s`, `3s` overlap), saves every finished chunk locally, and supports resuming from the exact interrupted chunk.
- **Multi-Provider AI & Error Resilience:** Supports **Gemini API** (default, strict JSON schema + auto-retry), **Custom OpenAI-Compatible APIs** (OpenRouter, etc.), and **Whisper-Style STT** (`verbose_json` word timestamps) with clear error handling for invalid keys, rate limits, and network retries.

## Build
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
