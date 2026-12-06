# BLACK MESSENGER — High-Level Technical Architecture & Folder Structure

**Project Owner:** Yeasin Ali  
**Brand:** BLACK MESSENGER · *Powered by Yeasin XYZ*  
**Package / Application ID:** `com.aistudio.blackmessenger.yxz94k` (`namespace = "com.example"`)  
**Stack:** Kotlin, Jetpack Compose (Material 3), Coroutines & StateFlow, Hilt DI, Navigation Compose (`@Serializable` routes), Room v4 (SQLite), WorkManager, OkHttp/Serialization, Official Telegram TDLib `1.8.70` (`dev.g000sha256:tdl-coroutines:18.0.0`).

---

## 1. Clean Architecture Overview (Presentation / Domain / Data)

BLACK MESSENGER is structured around a strict **three-layer Clean Architecture** with unidirectional data flow (UDF) and isolated dual-system boundaries:

```text
+-----------------------------------------------------------------------+
|                         PRESENTATION LAYER                            |
|  Jetpack Compose Screens, Adaptive Layouts, Navigation Compose,       |
|  Material 3 Theme, StateFlow ViewModels                               |
|  (com.example.ui.*, com.example.navigation.*, com.example.core.designsystem) |
+-----------------------------------+-----------------------------------+
                                    | observes UI state & dispatches intents
                                    v
+-----------------------------------------------------------------------+
|                            DOMAIN LAYER                               |
|  Pure Kotlin Domain Models, Repository Interfaces, Account-Isolation  |
|  Contracts & Use Cases (No Android Framework / TDLib DTO / Room deps) |
|  (com.example.core.model.*, domain/usecase/* & domain/repository/*)   |
+-----------------------------------+-----------------------------------+
                                    ^ implements interfaces & maps DTOs
                                    |
+-----------------------------------+-----------------------------------+
|                             DATA LAYER                                |
|  +-------------------------------+ +--------------------------------+ |
|  | System 1: TDLib MTProto Engine| | System 2: BLACK Backend & Local| |
|  | (data/tdlib | :core:tdlib)    | | (data/black + Room bm_*)       | |
|  | - TdlClient / libtdjsonjava.so| | - Custom chats, folders, tasks | |
|  | - Multi-account TDLib folders | | - Isolated BLACK API / WSS     | |
|  | - Room tg_* read-through cache| | - Room bm_* local persistence  | |
|  +-------------------------------+ +--------------------------------+ |
|  +-------------------------------+ +--------------------------------+ |
|  | Security & Keystore           | | Background & App Updates       | |
|  | - Keystore AES-256-GCM        | | - WorkManager UploadWorker     | |
|  | - Per-account encrypted keys  | | - GitHub Release VersionChecker| |
|  +-------------------------------+ +--------------------------------+ |
+-----------------------------------------------------------------------+
```

### Dependency Rule
- **Presentation** depends only on **Domain** models/contracts (and Hilt-injected repositories/ViewModels via DI bindings).
- **Domain** has zero dependencies on Compose, Room entities, Retrofit/OkHttp, or TDLib C++/JNI DTOs.
- **Data** depends on **Domain**, maps external sources (TDLib DTOs, Room entities, BLACK API JSON) into Domain models, and is wired in via **Hilt (`com.example.di.AppModule`)**.

---

## 2. Where TDLib and BLACK Backend Modules Reside

| Subsystem | Current Package Location (Single-Module `:app`) | Target Multi-Module Location | Responsibility & Isolation Boundary |
| :--- | :--- | :--- | :--- |
| **TDLib Engine (System 1)** | `app/src/main/java/com/example/tdlib/` | `:core:tdlib` (Android Library module) | Encapsulates `TdlClient` & `libtdjsonjava.so` (`1.8.70`), `TdLibClientGateway`, `TdLibSessionDriver`, `TdLibDtoMappers`, `TelegramMediaStaging`, `CountryCodeCatalog`, and `TelegramRepository`. Each Telegram account gets isolated TDLib DB/file directories + a Keystore-encrypted DB key. |
| **Telegram Room Cache (`tg_*`)** | `app/src/main/java/com/example/core/data/local/` (`TgCacheEntities.kt`, `TgCacheDao.kt`, `TelegramLocalCacheStore.kt`) | `:core:database` (Data Layer) | Account-scoped read-through offline cache (`tg_accounts`, `tg_users`, `tg_chats`, `tg_messages`) hydrated on startup/account-switch before `AuthorizationStateReady` arrives. TDLib MTProto remains the authoritative source of truth. |
| **BLACK Client Data & Local Workspace (System 2)** | `app/src/main/java/com/example/core/data/local/` (`BmCustomEntities.kt`, `BmCustomDao.kt`) + `app/src/main/java/com/example/upload/` | `:core:black-data` (Android Library module) | Holds BLACK-specific local features (`bm_custom_chats`, `bm_custom_messages`, `bm_chat_folders`, `bm_folder_chat_refs`, `bm_upload_tasks`) and the BLACK REST/WebSocket client (`data/black/remote/`). **Zero SQLite foreign keys** cross into `tg_*` tables—links use loose keys (`origin_system`, `tg_account_id`, `target_chat_id`). |
| **BLACK Server Backend** | Separate server root `/backend/black-server/` (outside `:app` APK) | `backend/black-server/` (Standalone Node.js / TypeScript service) | Hosts BLACK custom auth (JWT), REST APIs, WebSocket real-time signaling, PostgreSQL persistence, and Coturn/STUN orchestration independently of Telegram servers. Never touches TDLib sessions or Telegram credentials. |
| **Shared Pure Kotlin Contracts** | `app/src/main/java/com/example/core/model/` | `:core:domain` (Pure JVM Kotlin module) | Pure domain models (`ChatType`, `AttachmentKind`, `MessageReactionUi`, etc.), repository interfaces, and use cases shared safely between Presentation, TDLib, and BLACK modules. |

---

## 3. Clean Architecture Folder Structure

Below is the organized project tree mapping the active codebase and Clean Architecture expansion layout (`presentation/`, `domain/`, `data/`, `:core:tdlib`, and `backend/black-server/`):

```text
BLACK-MESSENGER/
├── app/                                      # Android Application module (:app)
│   ├── build.gradle.kts                      # AGP, Kotlin, Compose, Hilt, Room KSP, Secrets plugin, TDLib
│   ├── schemas/                              # Exported Room schemas (e.g., BlackMessengerDatabase/4.json)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── res/                          # Drawables, bundled fonts (Space Grotesk, Plus Jakarta Sans, JetBrains Mono), strings
│       │   └── java/com/example/
│       │       ├── BlackMessengerApp.kt      # @HiltAndroidApp + Notification channels
│       │       ├── MainActivity.kt           # Edge-to-edge Compose host + update/auth checks
│       │       │
│       │       ├── di/                       # Hilt Dependency Injection bindings
│       │       │   └── AppModule.kt          # Wires Room DB, DAOs, Keystore, TDLib Gateway, UploadEngine
│       │       │
│       │       ├── presentation/             # [PRESENTATION LAYER] (active code in ui/, navigation/, core/designsystem/)
│       │       │   ├── navigation/           # BlackMessengerNavHost.kt, Destinations.kt (@Serializable routes), DrawerViewModel.kt
│       │       │   ├── designsystem/         # core/designsystem/Components.kt & ui/theme/ (M3 Theme, Typography, Color)
│       │       │   ├── onboarding/           # SplashScreen, OnboardingScreen, PermissionsScreen
│       │       │   ├── auth/                 # LoginScreen, LoginViewModel, CountryPickerSheet, TelegramAuthScreen
│       │       │   ├── home/                 # HomeScreen, HomeViewModel (multi-account switcher + live overview)
│       │       │   ├── chats/                # ChatListScreen, ChatListViewModel (folders, search, archive, unread)
│       │       │   ├── chatdetail/           # ChatDetailScreen, ChatDetailViewModel (history, reply, forward, reactions, media)
│       │       │   ├── contacts/             # ContactsScreen, ContactsViewModel
│       │       │   ├── calls/                # CallsScreen (honest TDLib libtgcalls status disclosure)
│       │       │   ├── profile/              # ProfileScreen, ProfileViewModel
│       │       │   ├── settings/             # Settings, Privacy & Security, ChatAppearance, DataStorage, Notifications
│       │       │   ├── uploads/              # UploadManagerScreen, UploadManagerViewModel (real TDLib MTProto queue)
│       │       │   ├── diagnostics/          # ArchitectureScreen, DiagnosticsScreen
│       │       │   └── update/               # UpdateDialog & Software Updates UI
│       │       │
│       │       ├── domain/                   # [DOMAIN LAYER] Pure Kotlin contracts (current models in core/model/)
│       │       │   ├── model/                # MessagingModels.kt, AccountSummary, Chat, Message, UploadTask
│       │       │   ├── repository/           # MessagingRepository, AuthRepository, CustomWorkspaceRepository, UploadRepository
│       │       │   └── usecase/              # Auth/, Chat/, Account/, Folder/, MediaUpload/ use cases
│       │       │
│       │       └── data/                     # [DATA LAYER]
│       │           ├── tdlib/                # System 1 — Telegram TDLib 1.8.70 engine (currently com.example.tdlib)
│       │           │   ├── TdLibClientGateway.kt      # TdlClient lifecycle & libtdjsonjava.so loader
│       │           │   ├── TdLibSessionDriver.kt      # Typed suspend wrappers over TDLib functions/updates
│       │           │   ├── TdLibDtoMappers.kt         # Maps TDLib DTOs <-> Domain models
│       │           │   ├── TdLibModels.kt             # Auth states, transfers, capability flags
│       │           │   ├── TelegramMediaStaging.kt    # Scoped storage / Photo Picker URI -> local staging
│       │           │   ├── CountryCodeCatalog.kt      # E.164 calling codes & validation
│       │           │   ├── VoiceAudioHelper.kt        # OGG/Opus recording & waveform extraction
│       │           │   └── TelegramRepository.kt      # Multi-account TDLib orchestrator + cache sync
│       │           │
│       │           ├── local/                # Room v4 Database (currently core/data/local)
│       │           │   ├── BlackMessengerDatabase.kt  # Room v4, MIGRATION_3_4, UploadDao
│       │           │   ├── TgCacheEntities.kt         # tg_accounts, tg_users, tg_chats, tg_messages
│       │           │   ├── TgCacheDao.kt              # Account-isolated queries & @Upsert
│       │           │   ├── TelegramLocalCacheStore.kt # Offline read hydration & write-through store
│       │           │   ├── BmCustomEntities.kt        # bm_custom_chats, bm_custom_messages, bm_chat_folders, bm_folder_chat_refs, bm_upload_tasks
│       │           │   └── BmCustomDao.kt             # BLACK custom folders, notes & upload task DAOs
│       │           │
│       │           ├── black/                # System 2 — BLACK Backend Client (future/isolated REST + WSS)
│       │           │   ├── remote/           # BlackApiService (Retrofit/Ktor), BlackWebSocketClient, DTOs
│       │           │   └── repository/       # BlackWorkspaceRepositoryImpl (never mixed with TDLib)
│       │           │
│       │           ├── security/             # Keystore & Multi-Account Store (currently core/security)
│       │           │   ├── KeystoreCryptoManager.kt   # Android Keystore AES-256-GCM encryption
│       │           │   └── SecureTokenStore.kt        # Per-account TDLib keys & DataStore prefs
│       │           │
│       │           ├── upload/               # Background Transfers (currently com.example.upload)
│       │           │   ├── UploadEngine.kt   # Queues media/file transfers strictly via TDLib MTProto
│       │           │   ├── UploadWorker.kt   # WorkManager resilient upload runner
│       │           │   └── UploadModels.kt
│       │           │
│       │           └── update/               # Self-Hosted GitHub APK Updater (currently com.example.update)
│       │               ├── checker/          # VersionChecker (version.json + ETag caching)
│       │               ├── downloader/       # ApkDownloader + Sha256Verifier
│       │               ├── installer/        # ApkInstaller + PackageInstaller receiver
│       │               └── worker/           # UpdateCheckWorker (12h periodic check)
│       │
│       └── test/java/com/example/            # Offline JVM unit tests (Room isolation, Multi-account, TDLib auth/repo)
│
├── backend/                                  # [STANDALONE BACKEND] Outside Android APK
│   └── black-server/                         # Independent BLACK server (Node.js / TypeScript / PostgreSQL)
│       ├── src/                              # Auth, REST routes, WebSocket signaling, Coturn ICE config
│       └── sql/                              # Server PostgreSQL schemas & migrations
│
├── docs/
│   └── ARCHITECTURE.md                       # This technical architecture reference
├── .env.example                              # Secrets template (TELEGRAM_API_ID, TELEGRAM_API_HASH)
└── version.json                              # GitHub Releases update manifest
```

---

## 4. Key Architectural Principles

1. **System Isolation (`tg_*` vs `bm_*`):** Telegram MTProto state (`tdlib/` + `tg_*` Room tables) and BLACK features (`bm_*` Room tables + `backend/black-server`) are strictly decoupled. Custom BLACK folders reference Telegram chats by logical keys without cross-system SQLite foreign keys.
2. **Multi-Account Isolation:** Each Telegram account receives its own filesystem directories (`filesDir/tdlib/accounts/<accountId>/`), Keystore-protected database encryption key, and partitioned Room cache rows keyed by `account_id` with `ON DELETE CASCADE` cleanup on logout/removal.
3. **Offline-First Hydration, Authoritative TDLib:** On startup or account switch, `TelegramRepository` hydrates `_chats` and `_messagesByChat` immediately from `tg_*` Room tables, then reconciles seamlessly once TDLib reaches `AuthorizationStateReady`.
4. **BuildConfig Secrets Protection:** `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` are injected via the Secrets Gradle Plugin from `.env` / AI Studio Secrets—never hardcoded in source files or Git.
