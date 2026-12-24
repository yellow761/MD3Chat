<!-- Язык: Русский · [English version →](README.md) -->

![Баннер MD3Chat](assets/banner.png)

# MD3Chat

**Нативный Android-клиент для ИИ-чата на Kotlin и Material Design 3 (Material You), работающий с любым OpenAI-совместимым API.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white)](#-требования)
[![Material 3](https://img.shields.io/badge/Material%203-Material%20You-6750A4?logo=materialdesign&logoColor=white)](https://m3.material.io)
[![License](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

[![Скачать APK](https://img.shields.io/badge/%D0%A1%D0%BA%D0%B0%D1%87%D0%B0%D1%82%D1%8C-APK%20v1.1.0-8E7BFF?logo=android&logoColor=white)](https://github.com/yellow761/MD3Chat/releases/latest)

> English version is available here: **[README.md](README.md)**

---

## Почему MD3Chat

- **Любой OpenAI-совместимый API** — подключение по **Base URL** и ключу к любому провайдеру. Без привязки к вендору и жёстко зашитых адресов.
- **Лёгкий и нативный** — настоящее приложение на Kotlin/Compose, **без WebView**. Быстро, плавно и экономно по батарее.
- **Шифрование ключа** — API-ключ шифруется по **AES/GCM** ключом из **Android Keystore**, в открытом виде на диск не попадает.
- **Плавный SSE-стриминг** — ответ приходит токен за токеном через Server-Sent Events, с рендерингом **Markdown** и **копированием блоков кода**. Обновления состояния троттлятся, поэтому длинные ответы не тормозят интерфейс.
- **Счётчик токенов и стоимости** — под каждым ответом видны входные/выходные токены и оценка стоимости в **₽ или $**, а в шапке чата — суммарный расход за диалог. Валюта и цены за 1M токенов настраиваются.
- **Material You** — **Dynamic Color** на Android 12+ с тёмной и светлой темами.
- **Полная поддержка RU/EN** — смена языка на ходу и выбор языка приложения (Системный / English / Русский).

## Возможности

| Область | Детали |
| --- | --- |
| Подключение | Любой OpenAI-совместимый `chat/completions`, список моделей из `/models` |
| Чат | Потоковые ответы, Markdown + блоки кода с копированием и haptics |
| Производительность | Release-сборка с R8, троттлинг обновлений SSE, ключевой ленивый список |
| Стоимость | Токены и стоимость каждого ответа, сумма за диалог, валюта ₽/$ |
| История | Локальные сессии и сообщения в Room |
| Настройки | Base URL, API Key, выбор модели, системный промпт, валюта и цены токенов |
| Приватность | Ключ шифруется в Android Keystore, история остаётся на устройстве |
| Интерфейс | Material 3, Dynamic Color, боковое меню, онбординг |
| Язык | Язык приложения, английский и русский |

## Подключение

1. **Установите** приложение из [Releases](https://github.com/yellow761/MD3Chat/releases/latest) (или соберите сами — см. ниже).
2. Откройте **Настройки** на верхней панели или в боковом меню.
3. Введите **Base URL** вашего OpenAI-совместимого API, например `https://api.openai.com/v1`.
4. Вставьте ваш **API Key**.
5. Нажмите **Загрузить модели** и выберите **модель**.
6. *(Необязательно)* Задайте **системный промпт**.
7. *(Необязательно)* В разделе **Учёт токенов и стоимости** выберите **₽ / $** и укажите цену за **1M входных / выходных токенов** для точной оценки стоимости.
8. Нажмите **Сохранить** и начинайте общение.

## Требования

- Android 8.0 (API 26) и новее
- OpenAI-совместимый API (Base URL) и ключ

## Сборка из исходников

```bash
git clone https://github.com/yellow761/MD3Chat.git
cd MD3Chat
./gradlew assembleRelease
```

Оптимизированный release-APK появится по пути `app/build/outputs/apk/release/app-release.apk`
(включены R8-минификация и сжатие ресурсов).

## Технологии

- **Kotlin** + **Jetpack Compose** + **Material 3**
- **Room** (KSP) для локальных сессий и сообщений
- **DataStore** Preferences для настроек
- **Android Keystore** (AES/GCM/NoPadding) для шифрования ключа
- **OkHttp** + **okhttp-sse** для стриминга
- **AppCompat** для языка приложения (`AppCompatDelegate.setApplicationLocales`)

## Структура проекта

```
app/src/main/java/com/md3chat/
├── MainActivity.kt
├── AppViewModel.kt
├── ui/            # Экраны Compose: онбординг, чат, настройки, о приложении
└── data/          # settings (DataStore+Keystore), local (Room), remote (SSE)
assets/            # логотип и промо-баннер
```

## Участие

Issues и pull requests приветствуются. CI собирает release-APK на каждый пуш.

## Лицензия

Распространяется по [лицензии MIT](LICENSE). © 2026 yellow761.
