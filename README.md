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
| Native chat list and conversation view | Done |
| Lazy per-chat message sync | Done |
| Cross-process cache reads | Done |
| Text send | Done |
| Replies, forward, reactions, delete for me/everyone | Done |
| Delivery/read acks | Done |
| Notifications | Done |
| Diagnostics screen | Done |
| Chat and message search | Done |
| Image thumbnails and full-image download | Done |
| Outgoing media upload (photos, documents, audio) | Done (up to 100 MB) |
| Voice note recording and sending | Done |
| Media captions | Done |
| Audio and voice note playback | Done (in-app `MediaPlayer`) |
| Persisted downloaded-media paths | Done |
| Request correlation for send/download results | Done |
| Status feed and viewer | Done (cache/view-only) |
| Contact and group profile info + avatars | Done |
| 1:1 voice calls | Done (gated by WebView `SharedArrayBuffer` support) |
| Raw WhatsApp Web viewer | Done |
| Startup sync and offline overlay | Done |
| Redesigned native UI | Done |
| Group calling | Planned / not exposed |
| Video and document download | Planned / placeholders only |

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
  path crosses IPC. Downloaded paths are persisted in `DownloadedMediaStore` (SharedPreferences)
  and missing files are pruned when the app next loads.
- Outgoing media (photo, document, audio) is copied into the app cache and sent through
  WhatsApp Web's own send pipeline. The engine serves each file to the hidden WebView via a
  one-shot tokenized URL intercepted in-process (never fetched over the network), avoiding
  embedding large payloads in JavaScript. Outgoing files are capped at 100 MB.
- Voice notes are recorded locally with `MediaRecorder` into an `.m4a` file and sent with
  the voice-note (`ptt`) flag; text already in the composer becomes the media caption for
  non-voice uploads.
- Message actions (reply, forward, react, delete for me / delete for everyone) are delegated
  to WhatsApp Web's Store modules and report back through `MessageActionResult`.
- Audio and voice-note bubbles download on demand and play in-app with `MediaPlayer`. Video
  and document bubbles render metadata placeholders; if a local file is already present they
  open it through a `FileProvider` URI in an external viewer.
- Status snapshots are read from WhatsApp Web's Store into Room and shown in a native status
  feed and viewer. Statuses are cache/view-only: posting status updates and viewed/mark-seen
  sync are not implemented.
- Contact and group profile dialogs show cached name, phone/about (or group description) and
  avatar URLs rendered with Coil. Avatars are fetched through WhatsApp Web's profile-picture
  pipeline and cached lazily in the Store bridge.
- Send and download requests carry a `requestId` through `Messenger` IPC, and results echo it
  back so responses are correlated with the originating action (including text send, media
  upload, and media download).
- 1:1 voice calling goes through WhatsApp Web's VOIP modules after the engine allowlists the
  WhatsApp origin for cross-origin isolation and checks WhatsApp Web's own calling gate and
  `SharedArrayBuffer` availability. `CallActivity` requests microphone permission before
  accepting, manages audio focus/mode, mute, and speaker, and ends the call when finished.
  Incoming calls post a `CallStyle` notification whose full-screen intent opens the call
  screen. Group calling is not exposed.
- `RawWebActivity` re-parents the engine's live WebView into a full-screen raw WhatsApp Web
  view and restores the hidden viewport when closed.
- A startup sync/offline overlay covers the UI while the Store snapshot is still loading and
  dismisses when the app goes offline or the user skips it.
- Opening a chat while the app is visible marks it read in WhatsApp Web, clears its
  notification, and updates the local unread count.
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
- [x] **M6b** - Image thumbnails and full-image download, outgoing media/voice notes,
  captions, audio playback, and video/document placeholders
- [x] **M6c** - Replies, forward, reactions, delete for me / delete for everyone
- [x] **M7** - Status feed/viewer, contact/group profiles and avatars, startup sync/offline
  overlay, and raw WhatsApp Web viewer
- [x] **M8** - 1:1 voice calls with SharedArrayBuffer / cross-origin isolation gating
- [x] **M9** - Redesigned native UI with emoji picker, request correlation, and persisted
  downloaded-media paths
- [ ] **M10** - Video/document download, group calling, group message attribution, and
  battery/wake-lock settings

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
| Emoji | AndroidX Emoji2 emoji picker |
| Images / avatars | Coil |
| Audio / files | Platform `MediaPlayer`, `MediaRecorder`, `FileProvider` |
| Build | Gradle 9.8.2 + AGP 9.5.0 |
| Min / target SDK | 26 / 33 |
| Compile SDK | 37.2 |

## Requirements

- Android 8.0 (API 26) or newer
- A modern System WebView (Chromium 100+ recommended; older WebViews cannot render
  current WhatsApp Web)
- For voice calls, a WebView that exposes `SharedArrayBuffer` through cross-origin
  isolation or the cross-origin isolation allowlist. Without it, calls stay visually
  gated and report the WebView reason in Diagnostics.
- Microphone permission (requested on demand) for voice calls and voice-note recording, and
  notification permission for message/call alerts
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

Unit tests cover Room database migrations and Store-event parsing.

### Voice call testing on an emulator

Voice calls need `SharedArrayBuffer`. On a **userdebug/eng** emulator only, you can enable
it for WebView for local testing:

```bash
adb shell "echo '_ --enable-features=SharedArrayBuffer' > /data/local/tmp/webview-command-line"
adb shell am force-stop com.ahamviraj.whatsapp
```

This file is ignored on production `user` builds. Do not ship a build that depends on it;
the diagnostics screen reports when calls are gated by the WebView provider.

## First run

1. Launch the app and tap **Start engine**.
2. Wait for the QR code to appear.
3. On your phone, open **WhatsApp → Linked devices → Link a device**.
4. Scan the QR code shown in the app.
5. Once the engine reports `Store: ready`, the native chat list appears.
6. Allow notifications when prompted so background messages can alert you.
7. Tap a chat to open the conversation. Messages are synced lazily per chat.
8. Use the attachment menu to send photos, documents, or audio, hold the mic button to
   record a voice note, and long-press a message for reply, forward, reactions, or delete.
9. Open the status row to view cached status updates, tap a chat header for profile info,
   or use the call button in a 1:1 chat to start a voice call.

## Project layout

```text
.
├── app/              UI process: Compose screens, media/call UI, repository, EngineClient
├── core/             Shared IPC contract, Room entities/DAOs, ContentProvider contract
├── engine/           :engine process: foreground service, WebView, Store bridge, cache
├── design/branding/  Launcher/branding assets (not bundled into the app build)
├── gradle/           Version catalog and wrapper
└── .github/          CI workflow
```

Key files:

| File | Purpose |
| --- | --- |
| `engine/.../WebViewEngine.kt` | Hidden WebView lifecycle, QR polling, origin-restricted bridge, upload serving, renderer recovery |
| `engine/.../StoreScript.kt` | Injected JavaScript for chats, messages, statuses, avatars, send/actions, media transfers, calls |
| `engine/.../EngineService.kt` | Foreground service, IPC, Room writes, notifications, call state/service, size caps, cache invalidation |
| `engine/.../WaviContentProvider.kt` | Read-only cross-process cache bridge (chats, messages, search, statuses, stats) |
| `core/.../ipc/EngineIpc.kt` | Messenger contract, `EngineUiState`, `SendResult`, `MediaResult`, `MessageActionResult`, `CallStateInfo` |
| `core/.../WaviContract.kt` | ContentProvider authority and URI contract |
| `core/.../db/WaviDatabase.kt` | Room database (version 4) and migrations |
| `app/.../client/EngineClient.kt` | UI-process IPC client, state flow, and request-id-correlated results |
| `app/.../data/ChatRepository.kt` | ContentResolver-backed chat/message/status flows |
| `app/.../ui/WhatsViApp.kt` | App shell: onboarding, chat list, search, conversation, statuses, overlays |
| `app/.../ui/ConversationScreen.kt` | Message bubbles, composer, attachments, voice notes, actions, call button |
| `app/.../ui/MediaFiles.kt` | Outgoing media staging, voice-note files, external file opening |
| `app/.../ui/MediaViewer.kt` | Full-screen image viewer |
| `app/.../ui/DownloadedMediaStore.kt` | Persists downloaded-media paths and prunes missing files |
| `app/.../CallActivity.kt` | Call screen, microphone permission flow, audio focus/mode, mute/speaker |
| `app/.../RawWebActivity.kt` | Raw WhatsApp Web viewer that re-parents the engine WebView |
| `app/.../ui/StatusScreens.kt` | Status row and status viewer |
| `app/.../ui/ContactProfileDialog.kt` | Contact/group profile dialog |
| `app/.../ui/StartupSyncOverlay.kt` | Startup sync and offline overlay |
| `app/.../ui/DiagnosticsScreen.kt` | Diagnostics, notification permission, call gating, recent activity |

## Privacy and security

- The app does not operate a server, proxy, or relay. The WebView connects directly to
  `web.whatsapp.com`.
- The WhatsApp session lives in the app-private WebView data directory.
- Cached chats, messages, and status snapshots live in an app-private Room database.
- The `WaviContentProvider` cache bridge is not exported and runs only in the app's
  `:engine` process, so other apps cannot query it.
- The Store bridge is registered with an origin allow-list for `https://web.whatsapp.com`
  only and ignores messages from non-main-frame content. WebView media permission requests
  are granted only when the requesting origin is WhatsApp and the corresponding Android
  permission is already held; all other requests are denied.
- Outgoing media files are staged in app-private cache storage and served to the page through
  a one-shot, expiring token intercepted inside the engine WebView; no local HTTP server or
  network relay is used.
- Downloaded media stays in the app-private cache and the downloaded-media path map is kept
  in app-private SharedPreferences.
- Calls and voice notes request `RECORD_AUDIO` on demand. Call audio uses Android's
  communication audio mode and audio focus while a call is active.
- QR payloads are sensitive and are never logged.
- Android's `allowBackup` is currently left enabled (`android:allowBackup="true"`), with no
  custom backup rules configured. Depending on OS/OEM behavior and the user's backup
  settings, eligible app data such as the Room cache and SharedPreferences may be included in
  device backups; the cache can be cleared by uninstalling the app.
- No analytics, crash reporting, or telemetry SDKs are included.
- Uninstalling the app clears the local cache and the linked WebView session.

## Known limitations

- **Media is image/audio-first.** Image, sticker, and GIF bubbles show thumbnails and can
  download/open full images. Voice notes and audio messages can be downloaded (12 MB cap) and
  played in-app with `MediaPlayer`. Video and document messages render as metadata
  placeholders without a native download action; if a local file is already present they open
  in an external viewer via `FileProvider`. Outgoing media supports photos, documents, and
  audio (including recorded voice notes) up to 100 MB, with captions for non-voice uploads.
- **Statuses are cache/view-only.** The status feed and viewer render snapshots read from
  WhatsApp Web's Store; posting status updates and viewed/mark-seen sync are not implemented.
- **Calls are limited.** Calling is 1:1 only and gated by the WebView exposing
  `SharedArrayBuffer` through cross-origin isolation plus WhatsApp Web's own calling gate. The
  incoming-call notification uses `CallStyle` for accept/reject, while its full-screen intent
  opens `CallActivity`, which requests microphone permission before accepting. Group calling
  is not exposed, and starting video calls is not offered in the native UI.
- **Wake lock is always held while the engine runs.** `HOLD_WAKE_LOCK` is currently `true`, so
  the partial wake lock is acquired with the engine service and released only when the
  service is destroyed. This is a battery trade-off until a user-facing setting exists.
- WhatsApp Web's internal module names can change at any time; the Store bridge is
  best-effort and may need updates after a WhatsApp Web release.
- Image and audio downloads depend on WhatsApp Web's internal download manager and are capped
  at 12 MB. Outgoing media files above 100 MB are rejected before send.
- Search covers the local Room cache only (chat names and message bodies from snapshots and
  the latest 200 messages per conversation); media content is not indexed.
- Background survival depends on Android's foreground-service and battery policies.
- Notifications are best-effort: they require the system permission, are suppressed while
  the app is visible, and depend on WhatsApp Web's Store emitting the message event.
- A modern WebView is mandatory. Devices stuck on an old WebView cannot run current
  WhatsApp Web.

## Roadmap

- [x] Text send with delivery status
- [x] Notifications for new messages
- [x] Diagnostics and engine health screen
- [x] Search across chats and messages
- [x] Image thumbnails and full-image download
- [x] Outgoing media upload (photos, documents, audio) with captions
- [x] Voice note recording and sending, in-app audio playback
- [x] Replies, forward, reactions, delete for me/everyone
- [x] Status feed and viewer (cache/view-only), contact/group profiles and avatars
- [x] 1:1 voice calls with microphone permission handling and gating diagnostics
- [x] Raw WhatsApp Web viewer, startup sync/offline overlay, redesigned UI
- [ ] Video and document download/playback in-app
- [ ] Status posting and viewed/mark-seen sync
- [ ] Video call start, group calling, and better group message attribution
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
