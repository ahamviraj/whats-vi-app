<div align="center">

# Whats Vi App

**A native Android client for the official WhatsApp Web, powered by a headless WebView engine.**

[![Android CI](https://github.com/ahamviraj/whats-vi-app/actions/workflows/build.yml/badge.svg)](https://github.com/ahamviraj/whats-vi-app/actions/workflows/build.yml)
[![License: GPL-3.0-or-later](https://img.shields.io/badge/license-GPL--3.0--or--later-blue.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3ddc84.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7f52ff.svg)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285f4.svg)](https://developer.android.com/jetpack/compose)

</div>

> [!WARNING]
> **This is an unofficial client and using it can get your WhatsApp account limited or banned.**
> Whats Vi App is not affiliated with, endorsed by, or connected to WhatsApp or Meta.
> "WhatsApp" and related marks are trademarks of their respective owners. Use at your
> own risk, ideally with a spare number. Do not use this project for bulk, automated,
> or spam messaging.

## Overview

Whats Vi App runs the **official WhatsApp Web client** inside a hidden, never-attached
WebView and layers a native, mobile-first Jetpack Compose experience on top. There is no
custom protocol implementation, no reverse-engineered transport, and no third-party
backend: the WebView talks directly to `web.whatsapp.com`, while the app reads the
resulting session state through WhatsApp Web's own Store.

The result is a fast native shell around the real web client, with the chat cache owned
by an isolated engine process.

## Current capabilities

| Area | Status |
| --- | --- |
| Headless WhatsApp Web engine | Done |
| Foreground-service background survival | Done |
| Native QR device linking | Done |
| Chat and message cache | Done |
| Native chat list | Done |
| Native conversation view | Done |
| Lazy per-chat message sync | Done |
| Cross-process cache reads | Done |
| Text send | Done |
| Delivery/read acks | Done |
| Notifications | Done |
| Diagnostics screen | Done |
| Chat and message search | Done |
| Image thumbnails and full-image download | Done |
| Media upload | Planned |

## Architecture

```mermaid
flowchart LR
    subgraph UI[":app - UI process"]
        Compose["Jetpack Compose UI"]
        Client["EngineClient"]
        Repo["ChatRepository"]
    end

    subgraph Engine[":engine - engine process"]
        Service["EngineService<br/>foreground service"]
        WebView["Hidden WebView"]
        Bridge["WhatsApp Web Store bridge"]
        DB[("Room cache")]
        Provider["Read-only ContentProvider"]
    end

    WhatsApp["web.whatsapp.com"]

    Compose --> Client
    Compose --> Repo
    Repo -- "ContentResolver" --> Provider
    Provider --> DB
    Client -- "Messenger IPC" --> Service
    Service --> WebView
    WebView <--> WhatsApp
    WebView --> Bridge
    Bridge --> Service
    Service --> DB
    DB -. "notifyChange" .-> Provider
```

### Why two processes?

The WebView lives in `:engine`, separate from the Compose UI in `:app`:

- A renderer crash cannot take down the UI.
- The engine can keep a foreground service and wake lock alive independently.
- The UI process never creates a WebView, so it starts fast and stays small.
- The engine owns the session, the Store bridge, and the Room cache.

### Why a ContentProvider?

Room does not support cross-process invalidation. The engine therefore exposes its cache
through a read-only `ContentProvider`, and calls `notifyChange` after every write. The UI
observes those URIs with a `ContentObserver` and re-queries only when data changes.

## Design notes

- The WebView is deliberately **never attached to a window**. Chromium treats a
  never-attached, non-paused WebView as visible, so timers and WebSocket keep-alives keep
  firing in the background.
- The engine uses `WebViewCompat.addWebMessageListener` with an origin allow-list.
- The Store bridge uses `window.require('WAWebCollections')`; it does not rely on a global
  `window.Store`.
- Chat snapshots are debounced and deduplicated before crossing the process boundary.
- Messages are loaded lazily per conversation (latest 200 by default) to keep the cache
  bounded.
- Text send goes through WhatsApp Web's own `WAWebSendTextMsgChatAction` pipeline. Message
  text never crosses the IPC bridge into logs; only the chat id and success/failure are
  logged.
- Message `change` events update acknowledgements in Room, so delivered/read ticks stay in
  sync without re-opening a conversation.
- New-message notifications are posted by `:engine` only while the app is not visible and
  the message is not for the active chat. Status/broadcast messages are skipped, and
  tapping a notification deep-links to that conversation.
- The diagnostics screen exposes engine state, cache counts, process id, last event/error,
  QR availability, and notification permission without leaving the app.
- Search is served by a `search` ContentProvider path over the local Room cache. Chat-name
  matches and message-body matches are returned together, with chat matches first, using
  case-insensitive `instr` matching and a default limit of 50 results.
- Image bubbles use the JPEG thumbnail embedded in the WhatsApp message and can download the
  full image on demand through WhatsApp Web's `WAWebDownloadManager.downloadAndMaybeDecrypt`
  pipeline. Downloads are capped at 12 MB and cached in the engine process; only the file
  path crosses IPC.
- Store events are processed serially so multi-part media transfers cannot be reordered
  between `media-start`, `media-chunk`, and `media-end`.
- QR payloads are rendered natively with ZXing and are never logged. Only the payload
  length is written to logcat.
- No analytics, telemetry, or remote logging is included.

## Milestones

- [x] **M0** - Gradle scaffold, Compose shell, stub engine service
- [x] **M1** - Headless WebView in a foreground service + background survival
- [x] **M2** - Native QR login over Messenger IPC
- [x] **M3** - Store bridge + Room cache
- [x] **M4** - Chat list + conversation over a cross-process read path
- [x] **M4b** - Text send + delivery/read acknowledgement updates
- [x] **M5** - Notifications, diagnostics
- [x] **M6a** - Search across chats and messages
- [ ] **M6b** - Media, richer message rendering (image thumbnails/downloads done;
  video, audio, and document playback/download still pending)

## Tech stack

| Layer | Choice |
| --- | --- |
| Language | Kotlin 2.2 |
| UI | Jetpack Compose + Material 3 |
| Engine | Android WebView + `androidx.webkit` |
| IPC | `Messenger` (no AIDL) |
| Cache | Room + KSP |
| Async | Kotlin Coroutines + Flow |
| QR | ZXing |
| Build | Gradle 9.8.2 + AGP 9.5.0 |
| Min / target SDK | 26 / 33 |
| Compile SDK | 37.2 |

## Requirements

- Android 8.0 (API 26) or newer
- A modern System WebView (Chromium 100+ recommended; older WebViews cannot render
  current WhatsApp Web)
- JDK 17+ (Android Studio's bundled JBR works; CI uses JDK 21)
- Android SDK platform 37.2 and build-tools 37.0.0

## Build

**Windows**

```powershell
.\gradlew.bat :app:assembleDebug
```

**macOS / Linux**

```bash
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Install it with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Run lint and unit tests:

```bash
./gradlew :app:lintDebug
./gradlew :core:testDebugUnitTest :engine:testDebugUnitTest :app:testDebugUnitTest
```

## First run

1. Launch the app and tap **Start engine**.
2. Wait for the QR code to appear.
3. On your phone, open **WhatsApp → Linked devices → Link a device**.
4. Scan the QR code shown in the app.
5. Once the engine reports `Store: ready`, the native chat list appears.
6. Allow notifications when prompted so background messages can alert you.
7. Tap a chat to open the conversation. Messages are synced lazily per chat.

## Project layout

```text
.
├── app/       UI process: Compose screens, repository, EngineClient
├── core/      Shared IPC contract, Room entities/DAOs, ContentProvider contract
├── engine/    :engine process: foreground service, WebView, Store bridge, cache
├── gradle/    Version catalog and wrapper
└── .github/   CI workflow
```

Key files:

| File | Purpose |
| --- | --- |
| `engine/.../WebViewEngine.kt` | Hidden WebView lifecycle, QR polling, renderer recovery |
| `engine/.../StoreScript.kt` | Injected JavaScript for chats, messages, snapshots, and text send |
| `engine/.../EngineService.kt` | Foreground service, IPC, Room writes, send results, cache notifications |
| `engine/.../WaviContentProvider.kt` | Read-only cross-process cache bridge |
| `core/.../ipc/EngineIpc.kt` | Messenger message contract, UI state, and send result |
| `core/.../WaviContract.kt` | ContentProvider authority and URIs |
| `app/.../client/EngineClient.kt` | UI-process IPC client, state flow, and send results |
| `app/.../data/ChatRepository.kt` | ContentResolver-backed chat/message flows |
| `app/.../ui/WhatsViApp.kt` | Link, chat list, conversation, and composer screens |

## Privacy and security

- The app does not operate a server, proxy, or relay. The WebView connects directly to
  `web.whatsapp.com`.
- The WhatsApp session lives in the app-private WebView data directory.
- Cached chats and messages live in an app-private Room database.
- QR payloads are sensitive and are never logged.
- No analytics, crash reporting, or telemetry SDKs are included.
- Uninstalling the app clears the local cache and the linked WebView session.

## Known limitations

- **Text send only for now.** Media upload, replies, edits, and reactions are not exposed
  in the native UI yet.
- WhatsApp Web's internal module names can change at any time; the Store bridge is
  best-effort and may need updates after a WhatsApp Web release.
- Media rendering is image-first: image bubbles show thumbnails, captions, and full-image
  download/view. Video, audio, voice, and document messages still render as type placeholders
  and cannot be downloaded yet.
- Image downloads depend on WhatsApp Web's internal download manager and are capped at 12 MB.
- Search covers the local cache only (chat snapshots and the latest 200 messages per
  conversation); media content is not indexed.
- Background survival depends on Android's foreground-service and battery policies.
- Notifications are best-effort: they require the system permission, are suppressed while
  the app is visible, and depend on WhatsApp Web's Store emitting the message event.
- A modern WebView is mandatory. Devices stuck on an old WebView cannot run current
  WhatsApp Web.

## Roadmap

- [x] Text send with delivery status
- [x] Notifications for new messages
- [x] Diagnostics and engine health screen
- [x] Image thumbnails and full-image download
- [ ] Video, audio, voice, and document media
- [x] Search across chats and messages
- [ ] Better group message attribution
- [ ] Battery and wake-lock settings

## Contributing

Issues and pull requests are welcome. Please keep changes focused, preserve the
two-process boundary, and avoid adding telemetry or third-party network services.

Before opening a PR:

```bash
./gradlew :app:assembleDebug :app:lintDebug
```

## License

Licensed under the **GNU General Public License v3.0 or later**. See [LICENSE](LICENSE).

---

<div align="center">

Built with Kotlin, Jetpack Compose, and the official WhatsApp Web client.

**Not affiliated with WhatsApp or Meta.**

</div>
