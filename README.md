<!-- Language: English · [Русская версия →](README_RU.md) -->

![MD3Chat banner](assets/banner.png)

# MD3Chat

**Native Android AI chat client built with Kotlin & Material Design 3 (Material You) for any OpenAI-compatible API.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white)](#-requirements)
[![Material 3](https://img.shields.io/badge/Material%203-Material%20You-6750A4?logo=materialdesign&logoColor=white)](https://m3.material.io)
[![License](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

[![Download APK](https://img.shields.io/badge/Download-APK%20v1.1.0-8E7BFF?logo=android&logoColor=white)](https://github.com/yellow761/MD3Chat/releases/latest)

> Русская версия доступна здесь: **[README_RU.md](README_RU.md)**

---

## Why MD3Chat

- **Any OpenAI-compatible API** — point it at any provider using a **Base URL** and API key. No vendor lock-in, no hardcoded endpoints.
- **Lightweight & native** — a real Kotlin/Compose app, **no WebView**. Fast, smooth and battery-friendly.
- **Encrypted API key** — the key is encrypted with **AES/GCM** using a hardware-backed key in the **Android Keystore**, and never stored in plaintext.
- **Smooth SSE streaming** — replies appear token by token over Server-Sent Events, with **Markdown** rendering and **copyable code blocks**. State updates are throttled so long answers stay lag-free.
- **Token & cost tracking** — every reply shows prompt/completion token counts and an estimated cost in **₽ or $**, with a per-dialog total in the chat header. Choose the currency and set your own per-1M-token prices.
- **Material You** — **Dynamic Color** on Android 12+ with matching dark and light themes.
- **Full RU / EN support** — switch language at runtime and choose per-app language (System / English / Русский).

## Features

| Area | Details |
| --- | --- |
| Connectivity | Any OpenAI-compatible `chat/completions` endpoint, model list from `/models` |
| Chat | Streaming responses, Markdown + code blocks with copy & haptics |
| Performance | Release build with R8 minification, throttled SSE state updates, keyed lazy list |
| Cost | Prompt/completion tokens and cost per reply, per-dialog total, ₽/$ currency |
| History | Local chat sessions and messages stored with Room |
| Settings | Base URL, API Key, model picker, system prompt, currency & token prices |
| Privacy | API key encrypted in Android Keystore, history stays on device |
| UI | Material 3, Dynamic Color, navigation drawer, onboarding |
| Language | Per-app language, English & Russian |

## Setup

1. **Install** the app from [Releases](https://github.com/yellow761/MD3Chat/releases/latest) (or build it yourself — see below).
2. Open **Settings** from the top bar or the navigation drawer.
3. Enter the **Base URL** of your OpenAI-compatible API, e.g. `https://api.openai.com/v1`.
4. Paste your **API Key**.
5. Tap **Load models**, then pick a **model**.
6. *(Optional)* Set a **system prompt**.
7. *(Optional)* In **Tokens & cost**, choose **₽ / $** and set the price per **1M input / output tokens** to get accurate cost estimates.
8. Tap **Save** and start chatting.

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
