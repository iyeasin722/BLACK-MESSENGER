# BLACK MESSENGER

**Powered by Yeasin XYZ** · Project Owner: **Yeasin Ali**  
**Android Package ID:** `com.aistudio.blackmessenger.yxz94k` (Debug: `.debug`)

BLACK MESSENGER is a native Android messaging application built with Kotlin and Jetpack Compose, inspired by Telegram's architecture, features, and user experience. The Android client runs directly on **Telegram's official MTProto infrastructure via TDLib `1.8.70`** alongside **NTgCalls `3.0.5`** for native peer-to-peer Telegram voice and video calls, hardware-backed Android Keystore encryption, offline Room caching, multi-account isolation, and SHA-256 verified GitHub APK updates.

The repository also contains **`black-server/`**, a standalone Node.js + TypeScript + PostgreSQL + Redis + WebSocket backend service for independent messaging, media, groups, channels, and notifications, plus **`web/`**, a static APK download landing page.

---

## Table of Contents

- [Core Architecture Boundaries](#core-architecture-boundaries)
  - [1. Telegram Integration (TDLib & MTProto)](#1-telegram-integration-tdlib--mtproto)
  - [2. BLACK Mode & Authentication Policy](#2-black-mode--authentication-policy)
- [Application Features & Implementation Status](#application-features--implementation-status)
- [Technology Stack](#technology-stack)
- [System Architecture Diagram](#system-architecture-diagram)
- [Project Structure](#project-structure)
- [Android Installation, Setup & Build Instructions](#android-installation-setup--build-instructions)
  - [Prerequisites](#prerequisites)
  - [Clone & Configure Credentials](#clone--configure-credentials)
  - [Build Debug APK & Run Unit Tests](#build-debug-apk--run-unit-tests)
  - [Build & Sign Release APK](#build--sign-release-apk)
  - [GitHub Releases APK Auto-Update System](#github-releases-apk-auto-update-system)
- [Backend Documentation (`black-server/`)](#backend-documentation-black-server)
  - [Active vs. Standalone / Planned Services](#active-vs-standalone--planned-services)
  - [REST API v1 Reference](#rest-api-v1-reference)
  - [WebSocket Gateway (`/ws`)](#websocket-gateway-ws)
  - [Backend Setup, Migrations & Verification](#backend-setup-migrations--verification)
- [Security](#security)
- [Development Roadmap](#development-roadmap)
- [Contributing](#contributing)
- [License](#license)

---

## Core Architecture Boundaries

### 1. Telegram Integration (TDLib & MTProto)
- **Genuine Telegram Client:** Powered by official **TDLib `1.8.70`** (`dev.g000sha256:tdl-coroutines:18.0.0`, bundling `libtdjsonjava.so`) communicating directly with Telegram's MTProto servers.
- **Official Authentication Flow:** Implements Telegram's native `AuthorizationState` state machine (`WaitTdlibParameters -> WaitPhoneNumber -> WaitCode -> WaitEmailAddress / WaitEmailCode / WaitRegistration / WaitPassword -> Ready`) including E.164 country selection, Telegram/SMS OTP verification, and optional Telegram Two-Step Verification password + recovery.
- **Real Session & Data Handling:** Accounts, chats, groups, channels, contacts, bots, Secret Chats, and active device sessions operate against Telegram servers—never simulated or mocked.
- **Native Telegram VoIP (`NTgCalls 3.0.5`):** End-to-end encrypted 1:1 Telegram voice and video calls combine TDLib MTProto call signaling (`Call`, `CallProtocol`, `CallServer`, key-verification emojis) with `io.github.pytgcalls:ntgcalls:3.0.5` (C++ WebRTC + Oboe + BoringSSL).

### 2. BLACK Mode & Authentication Policy
- **No Independent BLACK Mode Authentication:** BLACK MESSENGER does **not** use an independent BLACK Mode authentication flow on Android. There is:
  - No BLACK Mode phone-number registration or login
  - No BLACK Mode OTP verification
  - No BLACK Mode 2-Step Verification
  - No BLACK Mode JWT authentication on Android
- **Single Messaging Identity:** All messaging authentication on Android is handled strictly by Telegram's official TDLib MTProto flow.
- **Optional Firebase Cloud Sync (`CloudSyncRoute`):** Separately from Telegram messaging, the Android app includes an optional Google Sign-In (`CredentialManager`) + Cloud Firestore sync utility (`app/src/main/java/com/example/firebase/`) for syncing personal bookmarks and pinned Mini App shortcuts.

---

## Application Features & Implementation Status

| Feature | Status | Implementation Details (Verified in Source) |
| :--- | :--- | :--- |
| **Private Chats** | **Implemented** | 1:1 TDLib private chats (`ChatListScreen`, `ChatDetailScreen`, `TelegramRepository`) with text messaging, reply, forward, edit, delete, emoji reactions, pins, drafts, typing status, scheduled/silent send, message translation helper, auto-delete timers, and Room `tg_*` offline hydration. |
| **Groups** | **Implemented** | Basic groups and supergroups via TDLib: create groups, inspect group metadata & member rosters, copy invite links, promote/demote/restrict/ban members, mute, pin, archive, and leave chats. |
| **Channels** | **Implemented** | Broadcast channels via TDLib: create channels, join public channels or invite links, post messages when `canPostMessages` is granted, read-only subscriber view, mute/pin/archive. |
| **Voice Messages** | **Implemented** | `VoiceAudioHelper` records M4A/AAC voice clips via `MediaRecorder` (`RECORD_AUDIO`), plays audio via `MediaPlayer`, sends `InputMessageVoiceNote` via TDLib, and dispatches recording chat actions. |
| **Media Sharing** | **Implemented** | Zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`), `TelegramMediaStaging`, `UploadEngine`, and WorkManager `UploadWorker` for photos, videos, files, stickers, and saved GIF animations over TDLib MTProto, with an in-app `MediaViewerDialog`. |
| **File Downloads** | **Implemented** | TDLib `downloadFile` streaming via `UpdateFile` telemetry tracking live bytes transferred, EMA speed, ETA, cancellation, automatic avatar/thumbnail prefetching, and a unified `UploadManagerScreen` queue. |
| **Stories** | **Partial** | Viewing profile-posted and archived Telegram Stories and toggling archive visibility (`getChatPostedToChatPageStories`, `getChatArchivedStories`, `toggleStoryIsPostedToChatPage`) is **Implemented** in `BlackProfileScreen` & `PeerProfileSheet`. Creating/publishing new Stories and a main chat-list Stories bar are **Planned**. |
| **Bots & Mini Apps** | **Implemented** | Start bots (`/start`), render reply & inline keyboards, execute `callbackQuery` actions, vote in polls, add bots to groups, resolve `t.me` bot/app links, and launch Telegram Mini Apps inside an embedded `WebView` (`TelegramWebAppDialog`) with JS bridge and `sendWebAppData`. |
| **Voice & Video Calls** | **Implemented** | 1:1 E2EE Telegram P2P voice & video calls via TDLib MTProto signaling + `NtgCallsVoipEngine` (`NTgCalls 3.0.5`), `CallsScreen`, and `ActiveCallOverlay` (mute, speakerphone, camera toggle/flip, emoji verification, call rating). Multi-party group voice/video chats are **Planned**. |
| **Secret Chats** | **Implemented** | Device-to-device MTProto end-to-end encrypted 1:1 Telegram Secret Chats (`createSecretChat`, `closeSecretChatByChatId`, auto-delete timers). *(Note: `black-server/` does not provide E2EE Secret Chats.)* |
| **Saved Messages** | **Implemented** | Opens Telegram's self-chat Saved Messages directly via `TelegramRepository.openSavedMessages()`. (`black-server/` also provides `/api/v1/saved-messages`.) |
| **Notifications** | **Partial** | `POST_NOTIFICATIONS` runtime flow, notification channels (`black_messenger_uploads`, `black_messenger_messages`, `black_app_updates`), per-scope TDLib settings (`Private`, `Group`, `Channel` in `NotificationSettingsScreen`), and active WorkManager upload/update notifications are **Implemented**. FCM background push for killed-app incoming Telegram messages is **Planned**. |
| **Multiple Telegram Accounts** | **Implemented** | Add, switch, and remove multiple Telegram accounts (`SecureTokenStore` / `MultiAccountStore`) with isolated, canonical-path-confined filesystem directories (`filesDir/tdlib_isolated/{db,files,staging}` for the default account and `filesDir/tdlib_accounts/<safe_key>/{db,files}` for additional accounts via `TdLibStorageLayout`), per-account Keystore-encrypted DB keys, and `account_id`-partitioned Room cache with cascade deletion. |
| **Search** | **Implemented** | Local chat/filter search (`HomeViewModel`, `ChatListViewModel`), global Telegram public chat/username search (`searchPublicChats`), and in-chat message search (`searchChatMessages`). |
| **User Settings** | **Implemented** | `SettingsScreen`, `BlackProfileScreen`, `PrivacySecurityScreen`, `StorageScreen`, `NotificationSettingsScreen`, and `ArchitectureScreen` for themes, profile/birthdate/avatar editing, TDLib privacy rules, storage stats/cache cleanup, and OTA app updates. |
| **Session Management** | **Implemented** | Inspect active Telegram devices/sessions (`loadActiveSessions`), remotely terminate sessions (`terminateSession`), and clean local logouts (`logOut` + Keystore key clearing). |

---

## Technology Stack

| Technology | Status in Repository | Actual Role & Verified Version |
| :--- | :--- | :--- |
| **Kotlin** | **Implemented** | Primary Android language (`Kotlin 2.4.21` configured in `gradle/libs.versions.toml`). |
| **Jetpack Compose** | **Implemented** | Material 3 UI, Compose BOM `2024.09.00`, Navigation Compose `2.8.9` with `@Serializable` routes. |
| **Android SDK** | **Implemented** | `compileSdk 36.1`, `minSdk 24`, `targetSdk 36`, Android Keystore, WorkManager `2.11.2`, Room `2.7.0`, DataStore `1.1.7`, Coil `2.7.0`, Media3 `1.11.1` (video player in `videoplayer/`), DocumentFile `1.0.1`, Credential Manager `1.5.0`, Firebase BOM `35.1.0`. |
| **TDLib** | **Implemented** | Official Telegram Database Library `1.8.70` via `dev.g000sha256:tdl-coroutines:18.0.0`. |
| **MTProto** | **Implemented** | Official Telegram transport and Secret Chat / call encryption handled natively by TDLib. |
| **C++** | **Implemented (Prebuilt JNI)** | Consumed via prebuilt native `.so` binaries in `tdl-coroutines` (`libtdjsonjava.so`) and `io.github.pytgcalls:ntgcalls:3.0.5` (`libntgcalls.so`: C++ WebRTC + Oboe + BoringSSL). No custom `.cpp`/`.h` source files are authored in this repo. |
| **CMake** | **Not Available** | No `CMakeLists.txt` or `externalNativeBuild` configuration exists; native libraries ship inside Maven AAR dependencies. |
| **WebRTC** | **Implemented (via NTgCalls)** | Used inside `NTgCalls 3.0.5` for Telegram P2P voice/video calls (`NativeTelegramCallEngine.kt`). `black-server/` also includes WebRTC SDP/ICE signaling relay over `/ws`. (`stream-webrtc-android` in `app/build.gradle.kts` is commented out and unused.) |
| **Gradle** | **Implemented** | Kotlin DSL (`build.gradle.kts`) with Version Catalog (`gradle/libs.versions.toml`), Gradle `9.3.1`, AGP `9.1.1`, KSP `2.3.14`, Hilt `2.59.2`. |
| **Node.js** | **Implemented (`black-server/`)** | Standalone backend runtime (`engines.node >= 20.0.0`; tested on Node `22`). |
| **TypeScript** | **Implemented (`black-server/`)** | Strict TypeScript (`5.7.3`) compiled to `black-server/dist/` for `black-server/`. |
| **PostgreSQL** | **Implemented (`black-server/`)** | Primary relational database (`pg` `8.13.1`) with 3 up/down SQL migrations (`black-server/migrations/`), SSL/TLS verification, and `pg-mem` test verification. |
| **Redis** | **Implemented (`black-server/`)** | `ioredis` `5.4.2` for caching, sliding-window rate limiting, online presence sets, and WebSocket multi-instance Pub/Sub. |
| **WebSocket** | **Implemented (`black-server/`)** | `ws` `8.18.0` server at `/ws` in `black-server/` (not currently wired into the Android app). |

---

## System Architecture Diagram

```mermaid
flowchart LR
    subgraph Android["BLACK MESSENGER Android App (:app)"]
        UI["Jetpack Compose Material 3 UI<br/>(Home, Chats, ChatDetail, Calls, Profile, Settings)"]
        VM["Hilt ViewModels & StateFlow"]
        Repo["TelegramRepository &<br/>TdLibSessionDriver"]
        VoIP["NtgCallsVoipEngine<br/>(NTgCalls 3.0.5 WebRTC + Oboe)"]
        Sec["SecureTokenStore +<br/>Android Keystore AES-256-GCM"]
        LocalDB["Room v5 (SQLite)<br/>tg_* Cache & bm_* Local Workspace (12 tables)"]
        CoreTdLib[":core:tdlib Library Module<br/>TdLibStorageLayout, TdLibNativeBridge,<br/>Room v1 TelegramModeDatabase"]
        Workers["WorkManager<br/>(UploadWorker & UpdateCheckWorker)"]
        Cloud["FirebaseCloudRepository<br/>(Optional Bookmarks & Mini Apps)"]

        UI --> VM --> Repo
        UI --> Cloud
        Repo --> CoreTdLib
        Repo --> VoIP
        Repo --> Sec
        Repo --> LocalDB
        VM --> Workers --> Repo
    end

    subgraph External["External Production Services"]
        TG["Telegram MTProto Servers<br/>(Auth, Chats, Media, Secret Chats, Calls)"]
        GH["GitHub Releases & version.json<br/>(iyeasin722/BLACK-MESSENGER)"]
        FB["Google Sign-In &<br/>Cloud Firestore"]
    end

    subgraph Backend["Standalone Backend (black-server/)"]
        API["Express v1 API & /ws Gateway<br/>(Conversations, Messages, Groups,<br/>Channels, Media, Notifications)"]
        Outbox["OutboxWorker"]
        PG[("PostgreSQL 16+<br/>(001-003 Migrations)")]
        Redis[("Redis 7+<br/>(Cache, Rate Limit, Pub/Sub)")]
        Store["Local / S3 / R2<br/>Media Storage"]

        API --> PG
        API --> Redis
        API --> Store
        Outbox --> PG
    end

    Repo <-->|"TDLib 1.8.70 MTProto"| TG
    VoIP <-->|"P2P / Reflector UDP/TCP"| TG
    Workers -->|"HTTPS + SHA-256"| GH
    Cloud <-->|"TLS"| FB
```

---

## Project Structure

Verified repository layout (excluding generated `build/`, `dist/`, `.gradle/`, and `node_modules/` directories):

```text
BLACK-MESSENGER/
├── .github/
│   └── workflows/
│       ├── android-debug.yml               # Debug APK CI workflow (triggers on app/**, core/**, Gradle files)
│       ├── android-release.yml             # Signed Release APK & GitHub Release workflow
│       ├── android.yml                     # Builds & signs Release APK on pushes to main (does not run unit tests)
│       └── deploy-website.yml              # Static web/ deployment workflow
├── app/
│   ├── build.gradle.kts                    # App Gradle config (AGP 9.1.1, Compose, Hilt, Room, Media3, :core:tdlib, NTgCalls)
│   ├── google-services.json                # Firebase configuration (debug override in src/debug/)
│   ├── proguard-rules.pro
│   ├── schemas/                            # Exported Room schema (BlackMessengerDatabase v5)
│   └── src/
│       ├── androidTest/java/com/example/
│       ├── debug/google-services.json
│       ├── main/
│       │   ├── AndroidManifest.xml         # Permissions, FileProvider, SystemForegroundService
│       │   ├── res/                        # Drawables, mipmap adaptive icons, bundled fonts, strings, xml
│       │   └── java/com/example/
│       │       ├── BlackMessengerApp.kt    # @HiltAndroidApp + notification channels + WebRTC context init
│       │       ├── MainActivity.kt         # Edge-to-edge Compose host & update/auth bootstrap
│       │       ├── core/
│       │       │   ├── data/local/         # Room v5 DB (tg_* cache & bm_* entities/DAOs, 12 tables)
│       │       │   ├── designsystem/       # BLACK / CYAN Material 3 components
│       │       │   ├── model/              # Pure Kotlin messaging, chat, bot, poll, reaction models
│       │       │   └── security/           # KeystoreCryptoManager (AES-256-GCM) & SecureTokenStore
│       │       ├── di/AppModule.kt         # Hilt bindings (Room, OkHttp, WorkManager, TDLib, NTgCalls, Firestore)
│       │       ├── firebase/               # Optional Google Sign-In & Firestore bookmarks/mini-apps sync
│       │       ├── navigation/             # @Serializable Destinations, BlackMessengerNavHost, DrawerViewModel
│       │       ├── tdlib/                  # TDLib 1.8.70 gateway, session driver, DTO mappers, media staging, VoiceAudioHelper, TelegramRepository
│       │       ├── ui/
│       │       │   ├── auth/               # LoginScreen, TelegramAuthScreen, CountryPickerSheet
│       │       │   ├── black/              # BlackHubScreen
│       │       │   ├── calls/              # CallsScreen, CallsViewModel, ActiveCallOverlay
│       │       │   ├── chatdetail/         # ChatDetailScreen, BotAndPowerDialogs, MediaViewerDialog, PeerProfileSheet, StickerAndFolderComponents
│       │       │   ├── chats/              # ChatListScreen, ChatListViewModel
│       │       │   ├── contacts/           # ContactsScreen
│       │       │   ├── diagnostics/        # ArchitectureScreen
│       │       │   ├── home/               # HomeScreen, HomeViewModel
│       │       │   ├── onboarding/         # SplashScreen, OnboardingScreen
│       │       │   ├── profile/            # BlackProfileScreen
│       │       │   ├── settings/           # SettingsScreen, PrivacySecurityScreen, StorageScreen, NotificationSettingsScreen
│       │       │   ├── stories/            # TelegramStoryViewerDialog
│       │       │   ├── theme/              # Color.kt, Theme.kt, Type.kt
│       │       │   ├── update/             # AppUpdateViewModel, UpdateComponents
│       │       │   ├── uploads/            # UploadManagerScreen, UploadManagerViewModel
│       │       │   └── videoplayer/        # BlackVideoPlayerScreen, VideoPlayerLibraryScreen, VideoPlayerViewModel, PipController, VideoPlayerSheets
│       │       ├── update/                 # GitHub Releases VersionChecker, ApkDownloader, ApkInstaller, UpdateCheckWorker
│       │       ├── upload/                 # UploadEngine, UploadWorker, UploadModels
│       │       ├── videoplayer/            # Media3 playback engine, TdLibVideoDataSource, playback service, scanner, subtitles
│       │       └── voip/                   # NativeTelegramCallEngine (NTgCalls 3.0.5), coordinator, foreground service, audio router, notifications, permissions
│       └── test/java/com/example/          # Offline JVM & Robolectric unit test suites
├── core/
│   └── tdlib/                              # TDLib integration library module (:core:tdlib)
│       ├── build.gradle.kts
│       ├── schemas/                        # Exported Room schema (TelegramModeDatabase v1)
│       └── src/
│           ├── main/java/com/example/core/tdlib/
│           │   ├── config/                 # TdLibStorageLayout (canonical-path isolation) & configuration
│           │   ├── database/               # Isolated Room v1 TelegramModeDatabase (telegram_mode_secure.db)
│           │   ├── di/                     # Hilt bindings (TdLibCoreModule, TdLibCoreBindingsModule)
│           │   ├── jni/                    # TdLibNativeBridge & TdLibNativeLibraryLoader
│           │   ├── security/               # AndroidKeystoreTdLibCipher, TdLibDatabaseKeyManager, EncryptedPayloadCodec
│           │   └── wrapper/                # TdLibCoroutineClient & TdLibSessionManager (standalone wrappers)
│           └── test/                       # Offline JVM & Robolectric unit test suites
├── black-server/                           # Standalone Node.js + TypeScript backend
│   ├── docker/
│   │   ├── nginx.conf                      # Reverse proxy (HTTPS + /ws upgrade)
│   │   └── postgres-backup.sh              # Compressed pg_dump + SHA-256 backup script
│   ├── docs/
│   │   ├── API.md
│   │   ├── DEPLOYMENT.md
│   │   └── WEBSOCKET.md
│   ├── migrations/
│   │   ├── 001_auth_and_users.up.sql / .down.sql
│   │   ├── 002_messaging_groups_channels.up.sql / .down.sql
│   │   └── 003_media_notifications_outbox.up.sql / .down.sql
│   ├── src/
│   │   ├── config/                         # env.ts (dotenv + SSL/TLS & secret checks), logger.ts (Pino)
│   │   ├── database/                       # pool.ts, migrator.ts, cli.ts
│   │   ├── middleware/                     # error, rateLimit, requestId, validate, auth middlewares
│   │   ├── modules/                        # channels, conversations, devices, groups, media, messages, notifications, users, auth
│   │   ├── redis/redis.client.ts           # Redis cache, presence & Pub/Sub wrapper
│   │   ├── services/extensions.service.ts  # Saved Messages & capability flags
│   │   ├── utils/                          # appError, crypto, pagination
│   │   ├── websocket/                      # ws.gateway.ts, ws.types.ts
│   │   ├── workers/outbox.worker.ts        # Transactional outbox dispatcher
│   │   ├── app.ts
│   │   └── server.ts
│   ├── tests/                              # Vitest integration & migration test suites
│   ├── .env.example
│   ├── .gitignore
│   ├── Dockerfile
│   ├── docker-compose.yml
│   ├── package.json
│   ├── README.md
│   └── tsconfig.json
├── docs/
│   └── ARCHITECTURE.md
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── web/                                    # Static APK download & showcase website
│   ├── assets/
│   ├── app.js
│   ├── index.html
│   ├── styles.css
│   └── vercel.json
├── .env.example                            # Android Secrets Gradle Plugin template
├── build.gradle.kts
├── firebase-blueprint.json
├── firebase.json
├── firestore.rules
├── firestore.test.js
├── gradle.properties
├── gradlew
├── metadata.json
├── settings.gradle.kts
└── version.json                            # GitHub OTA update manifest
```

---

## Android Installation, Setup & Build Instructions

### Prerequisites
- **JDK:** Java 21 (Temurin or OpenJDK 21)
- **Android Studio:** Ladybug / Meerkat or newer supporting AGP `9.1.1` and Gradle `9.3.1`
- **Android SDK Components:**
  - `platforms;android-36.1` (`compileSdk 36.1`, `targetSdk 36`, `minSdk 24`)
  - `build-tools;36.0.0`
- **Telegram API Credentials:** `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` from [https://my.telegram.org](https://my.telegram.org)

### Clone & Configure Credentials
1. Clone the repository:
   ```bash
   git clone https://github.com/iyeasin722/BLACK-MESSENGER.git
   cd BLACK-MESSENGER
   ```
2. Configure Telegram API credentials securely via the **Secrets Gradle Plugin** (`app/build.gradle.kts` reads `.env` using `.env.example` as defaults—never commit `.env` or hardcode secrets in Kotlin files):
   ```bash
   cp .env.example .env
   ```
   Edit `.env` locally (or configure keys in the AI Studio Secrets panel) and set your real values from `my.telegram.org`:
   ```env
   TELEGRAM_API_ID=<your_integer_api_id>
   TELEGRAM_API_HASH=<your_telegram_api_hash>
   GITHUB_UPDATE_OWNER=iyeasin722
   GITHUB_UPDATE_REPO=BLACK-MESSENGER
   GITHUB_UPDATE_BRANCH=main
   ```
3. *(Optional for Android Studio)* Open the repository root folder in Android Studio and let Gradle sync using the included Gradle Wrapper (`./gradlew`).

### Build Debug APK & Run Unit Tests
- **Build Debug APK** (package ID `com.aistudio.blackmessenger.yxz94k.debug`):
  ```bash
  ./gradlew :app:assembleDebug
  ```
  Output: `app/build/outputs/apk/debug/app-debug.apk`
- **Run Offline JVM & Robolectric Unit Tests** (both `:app` and `:core:tdlib`):
  ```bash
  ./gradlew testDebugUnitTest
  ```

### Build & Sign Release APK
> **Signing Key Continuity:** Every production release **must** preserve `applicationId = "com.aistudio.blackmessenger.yxz94k"` and be signed with the **same release keystore (`my-upload-key.jks`, alias `upload`)**. Never distribute debug-signed builds (`debug.keystore`) as updates, and never commit keystores or passwords to Git.

1. Export signing environment variables locally (outside the repository):
   ```bash
   export KEYSTORE_PATH="/secure/path/to/my-upload-key.jks"
   export STORE_PASSWORD="<your-keystore-password>"
   export KEY_PASSWORD="<your-upload-key-password>"
   ```
2. Build the signed release APK with a strictly higher `versionCode` (current `version.json` is `versionCode: 7`, `versionName: "1.0.21"`):
   ```bash
   ./gradlew :app:assembleRelease \
     -PblackVersionCode=8 \
     -PblackVersionName=1.0.22
   ```
   Output: `app/build/outputs/apk/release/app-release.apk`
3. Compute the SHA-256 checksum for verification:
   ```bash
   sha256sum app/build/outputs/apk/release/app-release.apk
   ```

### GitHub Releases APK Auto-Update System
BLACK MESSENGER checks [`version.json`](version.json) on the `main` branch of `iyeasin722/BLACK-MESSENGER` on startup, periodically via WorkManager (`UpdateCheckWorker`, every 12 hours), and manually from **Settings -> Software Updates**:
- **Automated CI Release (`.github/workflows/android-release.yml`):** Configure `ANDROID_KEYSTORE_BASE64`, `ANDROID_STORE_PASSWORD`, `ANDROID_KEY_PASSWORD` (and `TELEGRAM_API_ID`, `TELEGRAM_API_HASH`) in GitHub Actions Secrets, then push a tag such as `git tag v1.0.22 && git push origin v1.0.22`. The workflow signs the APK, verifies the package ID and non-debug certificate via `aapt2`/`apksigner`, publishes the GitHub Release, and updates `version.json`.
- **Verified Installation:** `ApkDownloader` streams APKs only from trusted `https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/...` URLs, verifies the exact SHA-256 digest, checks signing certificate compatibility, and launches Android's `PackageInstaller` via `FileProvider`.

---

## Backend Documentation (`black-server/`)

The standalone backend lives in **`black-server/`** (Node.js `>=20`, TypeScript, Express `v1`, PostgreSQL, Redis, `ws`). It is designed to operate independently of the Android app's Telegram TDLib session engine.

> **Integration Status:** `black-server/` is a complete, independently tested Node.js service (`black-server/tests/`), **not currently wired into the Android app's runtime networking**. The Android client communicates directly with Telegram MTProto servers via TDLib.

### Active vs. Standalone / Planned Services

| Component (`black-server/`) | Status | Notes |
| :--- | :--- | :--- |
| **Health & Readiness (`/health`, `/ready`)** | **Implemented (Standalone)** | Liveness check (`GET /health`) and live PostgreSQL + Redis readiness check (`GET /ready`). |
| **Conversations & Messages** | **Implemented (Standalone)** | Private & Saved Messages conversations, `clientMessageId` idempotency, replies, forwards, edits, soft-delete, reactions, read/delivery receipts, search, and sync. |
| **Groups & Channels** | **Implemented (Standalone)** | Group creation, role management (`owner`/`admin`/`member`), broadcast channel creation, and public channel subscribe/unsubscribe. |
| **Media Upload & Storage** | **Implemented (Standalone)** | Multipart & signed upload flows, resumable base64 chunk uploads (`/media/:id/chunks`), MIME allowlist, path confinement, and Local / S3 / Cloudflare R2 adapters. |
| **Notifications & Outbox Worker** | **Implemented (Standalone)** | Transactional `outbox_events` polling with exponential retry backoff and FCM v1 HTTP dispatch (`src/workers/outbox.worker.ts`). |
| **Real-Time WebSocket (`/ws`)** | **Implemented (Standalone)** | Authenticated WebSocket gateway with heartbeat, `ackId` frames, live message fanout, typing indicators, online/offline presence, WebRTC `call.signal` relay, and Redis Pub/Sub. |
| **Secret Chats E2EE on `black-server/`** | **Not Available / Planned** | `extensions.service.ts` explicitly reports `secretChatsEndToEndEncrypted: false`. True backend E2EE requires client-side Double Ratchet key exchange. |
| **Android Client <-> `black-server` Wiring** | **Planned / Not Wired** | Android uses TDLib MTProto for all messaging and calls, plus optional Firebase Firestore for bookmarks/Mini App pins. |

### REST API v1 Reference

Base prefix: `/api/v1` (see [`black-server/docs/API.md`](black-server/docs/API.md) for full request/response schemas).

| Domain | Method & Path | Description |
| :--- | :--- | :--- |
| **Health** | `GET /health` · `GET /ready` | Public liveness and PostgreSQL/Redis readiness probes. |
| **Users & Safety** | `GET /api/v1/users/search` · `GET /api/v1/users/:id` · `PATCH /api/v1/users/me` · `DELETE /api/v1/users/me` | User search, privacy-filtered profiles, preferences, soft-delete, plus `/block` & `/report` endpoints. |
| **Devices** | `GET /api/v1/devices` · `PATCH /api/v1/devices/current/push` · `DELETE /api/v1/devices/:id` | Device inventory, FCM/APNs push token registration, notification toggles, and remote device revocation. |
| **Conversations** | `POST /api/v1/conversations` · `GET /api/v1/conversations` · `GET /api/v1/conversations/:id` · `DELETE /api/v1/conversations/:id` | Private & Saved conversations, unread counters, mute state, and member inspection. |
| **Messages** | `POST /api/v1/messages` · `GET /api/v1/conversations/:id/messages` · `PATCH /api/v1/messages/:id` · `DELETE /api/v1/messages/:id` | Send, search/paginate, edit, soft-delete, plus `POST /messages/:id/{reactions,read,delivered}`. |
| **Groups** | `POST /api/v1/groups` · `GET /api/v1/groups/:id` · `PATCH /api/v1/groups/:id` · `POST/DELETE /api/v1/groups/:id/members` | Group lifecycle, visibility, and member role management. |
| **Channels** | `POST /api/v1/channels` · `GET /api/v1/channels/:id` · `POST/DELETE /api/v1/channels/:id/subscribe` | Broadcast channel creation and public subscription counters. |
| **Media** | `POST /api/v1/media/upload` · `POST /api/v1/media/:id/chunks` · `GET /api/v1/media/:id` · `GET /api/v1/media/:id/download` · `DELETE /api/v1/media/:id` | Multipart/signed uploads, chunked uploads, streaming downloads, and owner deletion. |
| **Notifications & Utils** | `GET /api/v1/notifications` · `POST /api/v1/notifications/:id/read` · `GET /api/v1/capabilities` · `POST /api/v1/saved-messages` | In-app notification inbox, read markers, modular capability discovery, and Saved Messages bootstrap. |

*(Legacy standalone backend route definitions in `black-server/src/modules/auth/` remain isolated inside `black-server/` for independent server deployments only and are not used for BLACK Mode authentication on Android.)*

### WebSocket Gateway (`/ws`)
Documented in [`black-server/docs/WEBSOCKET.md`](black-server/docs/WEBSOCKET.md):
- **Connection & Heartbeat:** Ping/pong interval (`WS_HEARTBEAT_INTERVAL_MS`), session validation on connect (close code `4001` on unauthorized connections), and `connection.ready` handshake frame.
- **Client -> Server Events:** `message.send`, `message.edit`, `message.delete`, `message.read`, `typing.start`, `typing.stop`, `user.online`, `user.offline`, `call.signal` (`offer` | `answer` | `ice` | `hangup` | `ringing`), and `ping`.
- **Server -> Client Events:** `connection.ready`, `ack`, `message.new`, `message.updated`, `message.deleted`, `message.delivered`, `message.read`, `typing.start`, `typing.stop`, `user.status`, `call.signal`, `pong`, and `error`.

### Backend Setup, Migrations & Verification
1. Configure environment variables from `black-server/.env.example` (set `DATABASE_URL`, `PG_SSL=true`, `PG_SSL_REJECT_UNAUTHORIZED=true`, `REDIS_URL`, `JWT_ACCESS_SECRET`, `JWT_REFRESH_SECRET`, `OTP_HMAC_SECRET`, and `CORS_ORIGINS` securely via your runtime environment or local Git-ignored `black-server/.env`):
   ```bash
   cd black-server
   npm ci --include=dev
   ```
2. Type-check, build compiled JavaScript (`dist/`), and run the Vitest suites (`pg-mem` + in-memory Redis harness):
   ```bash
   npm run typecheck
   npm run build
   npm test
   ```
3. Run PostgreSQL migrations (`001` -> `002` -> `003`) or check status against a configured PostgreSQL instance:
   ```bash
   npm run migrate:status
   npm run migrate
   ```
4. Start the production server (listens on `0.0.0.0` and `process.env.PORT`, automatically runs pending up-migrations after connecting to Redis and PostgreSQL):
   ```bash
   npm start
   ```
   See [`black-server/docs/DEPLOYMENT.md`](black-server/docs/DEPLOYMENT.md) for Docker Compose, Nginx TLS proxy, and backup scripts.

---

## Security

### Android & Telegram MTProto Security
- **Official Telegram Authentication:** Login, OTP verification, and 2FA run directly against Telegram servers through TDLib; BLACK MESSENGER never intercepts or stores Telegram account passwords.
- **Transport & Secret Chat Encryption:** All TDLib traffic uses Telegram's MTProto encryption; 1:1 Secret Chats use end-to-end MTProto device keys. The Android manifest enforces `android:usesCleartextTraffic="false"` and `android:allowBackup="false"`, paired with explicit `backup_rules.xml` and `data_extraction_rules.xml` exclusions for both cloud backup and device-to-device transfer.
- **Hardware-Backed Keystore Vault:** `KeystoreCryptoManager` uses `AndroidKeyStore` (alias `black_messenger_session_aes_key`, `AES/GCM/NoPadding`, 256-bit randomized IV, synchronized key creation) to wrap per-account 32-byte TDLib database encryption keys stored in `SecureTokenStore` (Jetpack DataStore, mutex-guarded). Plaintext 32-byte key buffers are zeroized in memory inside `finally` blocks immediately after `setTdlibParameters`. The `:core:tdlib` module maintains its own separate Keystore alias (`black_messenger_tdlib_module_aes_key`) and DataStore (`telegram_mode_tdlib_keys`), plus AES-256-GCM payload encryption (`EncryptedPayloadCodec`) for `telegram_mode_secure.db`.
- **Multi-Account Isolation:** Each Telegram account has a dedicated, canonical-path-confined directory (`filesDir/tdlib_isolated/{db,files,staging}` for the default account and `filesDir/tdlib_accounts/<safe_key>/{db,files}` for additional accounts via `TdLibStorageLayout`), a normalized per-account encryption key, and `account_id`-scoped Room cache with `ON DELETE CASCADE` removal on logout.
- **Secret & Update Hygiene:** `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` are injected via the Secrets Gradle Plugin (`.env`, Git-ignored), and OTA APK updates enforce HTTPS host validation, SHA-256 checksum matching, and release signing certificate verification.

### Independent Backend (`black-server/`) Security
- **Transport & App Hardening:** `helmet` HTTP security headers, explicit `CORS_ORIGINS` allowlist (no wildcard `*`), `trust proxy` support, Redis-backed rate limiting, Zod request schema validation, and Pino log redaction for headers/tokens.
- **Database & Storage Controls:** Parameterized `pg` queries, strict `PG_SSL=true` / `PG_SSL_REJECT_UNAUTHORIZED=true` TLS enforcement in production, and path-confinement checks on local media uploads.
- **Protocol Honesty:** `black-server/` is completely decoupled from Android TDLib sessions and explicitly reports `secretChatsEndToEndEncrypted: false` until a client-side Double Ratchet protocol is added.

---

## Development Roadmap

- **Implemented:** Telegram TDLib `1.8.70` auth/messaging/groups/channels/Secret Chats, `:core:tdlib` library module, multi-account isolation, Room v5 offline cache, `NTgCalls 3.0.5` P2P voice & video calls, Media3 video player, Bots & Mini Apps WebView, voice messages, WorkManager transfers, GitHub APK OTA updater, optional Firebase Cloud Sync, and standalone `black-server/` API/WebSocket/PostgreSQL foundation.
- **Planned:**
  - Creating/publishing Telegram Stories and top-bar Stories feed (currently profile Story viewing & archive toggling only)
  - Telegram group voice & video chats
  - Firebase Cloud Messaging (`FirebaseMessagingService`) push wake-up for incoming Telegram messages when the app is closed
  - Connecting `black-server/` PostgreSQL + Redis deployment on Render/Docker if optional companion cloud services are enabled

---

## Contributing

1. Fork the repository and create a descriptive feature branch from `main`.
2. Keep Telegram MTProto logic (`app/src/main/java/com/example/tdlib/`) cleanly separated from local workspace/backend helpers and never hardcode API hashes, keystores, or `.env` secrets.
3. Verify changes before opening a pull request:
   - Android: `./gradlew :app:assembleDebug` and `./gradlew testDebugUnitTest`
   - Backend (`black-server/`): `npm run typecheck && npm run build && npm test`
4. Describe verified behavior accurately and clearly distinguish implemented functionality from planned work.

---

## License

No `LICENSE` file is currently included in the repository root. Copyright and project ownership belong to **Yeasin Ali** (**Yeasin XYZ**). Please contact the repository owner or add an explicit `LICENSE` file before redistributing source code.
