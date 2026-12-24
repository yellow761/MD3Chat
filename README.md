<!-- Language: English · [Русская версия →](README_RU.md) -->

![MD3Chat banner](assets/banner.png)

# MD3Chat

**Native Android AI chat client built with Kotlin & Material Design 3 (Material You) for any OpenAI-compatible API.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white)](#-requirements)
[![Material 3](https://img.shields.io/badge/Material%203-Material%20You-6750A4?logo=materialdesign&logoColor=white)](https://m3.material.io)
[![License](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

[![Download APK](https://img.shields.io/badge/Download-APK%20v1.3.0-8E7BFF?logo=android&logoColor=white)](https://github.com/yellow761/MD3Chat/releases/latest)

> Русская версия доступна здесь: **[README_RU.md](README_RU.md)**

---

## Why MD3Chat

- **Any OpenAI-compatible API** — point it at any provider using a **Base URL** and API key. No vendor lock-in, no hardcoded endpoints.
- **Lightweight & native** — a real Kotlin/Compose app, **no WebView**. Fast, smooth and battery-friendly.
- **Encrypted API key** — the key is encrypted with **AES/GCM** using a hardware-backed key in the **Android Keystore**, and never stored in plaintext.
- **Smooth SSE streaming** — replies appear token by token over Server-Sent Events, with **Markdown** rendering and **copyable code blocks**. State updates are throttled so long answers stay lag-free.
- **Token & cost tracking** — every reply shows prompt/completion token counts and an estimated cost in **₽ or $**, with a per-dialog total in the chat header. Prices are **auto-filled from the model's pricing** (or sensible per-model defaults) and stay editable.
- **800+ models, cached** — the model list is saved locally, so it opens instantly on the next launch. Tap the model chip in the chat header for a quick picker with **favorites**, search and a **refresh** button. Star any model to pin it to the top of every list, and filter by **Favorites** in the search sheet.
- **Stay in control** — bound the output with **max tokens**, trim context with **context depth**, and pick a **role preset** (Default, Programmer, Translator EN ↔ RU, Analyst) in one tap.
- **Stop & continue** — halt a stream instantly and keep the partial answer, then **Continue** to let the model finish exactly where it stopped.
- **Attachments & message actions** — attach text/code files (📎), send a **photo from the camera or gallery**, and long-press any message to **copy, share, regenerate**, or **edit & resend**.
- **Vision (multimodal)** — photos are downscaled in memory to **1024px JPEG 80%** and sent in the standard OpenAI **`image_url`** format, with a thumbnail kept in the chat bubble.
- **Voice input** — dictate a message with a tap on the **mic**, using the free on-device system speech recognizer.
- **Liquid Glass (optional)** — switch on translucent, glass-like panels with light glints for the top bar, the floating input bar and the settings cards.
- **Chat management** — smart titles, in-drawer **search**, **pin / rename / delete**, and one-tap **export to `.md`** via the system share sheet.
- **Material You** — **Dynamic Color** on Android 12+ with matching dark and light themes.
- **Full RU / EN support** — switch language at runtime and choose per-app language (System / English / Русский).

## Features

| Area | Details |
| --- | --- |
| Connectivity | Any OpenAI-compatible `chat/completions` endpoint, model list from `/models` |
| Chat | Streaming responses, Markdown + code blocks with copy & haptics |
| Control | Max output tokens, context depth, prompt presets, Stop / Continue |
| Attachments | Text/code files picked with the system document picker, sent with your question |
| Vision | Camera or gallery photos, downscaled to 1024px JPEG and sent as `image_url` (multimodal) |
| Voice | Dictate messages with the system speech recognizer |
| Appearance | Optional Liquid Glass panels, Material You dynamic color |
| Messages | Long-press to copy, share, regenerate, or edit and resend |
| Chats | Smart titles, drawer search, pin, rename, delete, export to `.md` |
| Models | Cached list (id + pricing), quick picker in the chat header, favorites pinned on top, vendor & Favorites filters |
| Performance | Release build with R8 minification, throttled SSE state updates, keyed lazy list |
| Cost | Prompt/completion tokens and cost per reply, per-dialog total, ₽/$ currency |
| History | Local chat sessions and messages stored with Room |
| Privacy | API key encrypted in Android Keystore, history stays on device |
| Language | Per-app language, English & Russian |

## Setup

1. **Install** the app from [Releases](https://github.com/yellow761/MD3Chat/releases/latest) (or build it yourself — see below).
2. Open **Settings** from the top bar or the navigation drawer.
3. Enter the **Base URL** of your OpenAI-compatible API, e.g. `https://api.openai.com/v1`.
4. Paste your **API Key**.
5. Tap the **model card**, then **Load models** and pick a model in the searchable sheet — the price is filled in automatically. The list is cached for the next launch, and you can also tap the model chip in the chat header for a quick picker.
6. *(Optional)* Set a **system prompt** or a **preset**, and tune **max tokens** / **context depth**.
7. *(Optional)* In **Tokens & cost**, choose **₽ / $** and adjust the per-**1M** input/output prices.
8. Tap **Save**, then chat — tap **📎** to take/choose a photo or attach a file, tap the **mic** to dictate, and long-press messages for more actions.

## Requirements

- Android 8.0 (API 26) or newer
- An OpenAI-compatible API endpoint (Base URL) and key

## Build from source

```bash
git clone https://github.com/yellow761/MD3Chat.git
cd MD3Chat
./gradlew assembleRelease
```

The optimized release APK is produced at `app/build/outputs/apk/release/app-release.apk`
(R8 minification + resource shrinking are enabled).

## Tech stack

- **Kotlin** + **Jetpack Compose** + **Material 3**
- **Room** (KSP) for local sessions & messages
- **DataStore** Preferences for settings
- **Android Keystore** (AES/GCM/NoPadding) for API key encryption
- **OkHttp** + **okhttp-sse** for streaming
- **AppCompat** for per-app language (`AppCompatDelegate.setApplicationLocales`)

## Project structure

```
app/src/main/java/com/md3chat/
├── MainActivity.kt
├── AppViewModel.kt
├── ui/            # Compose screens: onboarding, chat, settings, about
└── data/          # settings (DataStore+Keystore), local (Room), remote (SSE)
assets/            # logo and promo banner
```

## Contributing

Issues and pull requests are welcome. CI builds a release APK on every push.

## License

Released under the [MIT License](LICENSE). © 2026 yellow761.
