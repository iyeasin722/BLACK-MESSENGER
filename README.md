# BLACK MESSENGER
**Powered by Yeasin XYZ** | Project Owner: **Yeasin Ali**

A native Kotlin + Jetpack Compose hybrid messaging and calling application combining **Telegram Mode (genuine TDLib MTProto)** and **BLACK Mode (independent Node.js + TypeScript + PostgreSQL + WebSocket + WebRTC backend)**, with **Android Keystore AES-256-GCM** session/database protection.

---

## Stage 4 — Real-Time Voice & Video Calling

### 1. BLACK Mode — Native Android WebRTC P2P Calling (`com.example.call` + `backend/black-server`)
- **Native WebRTC Media Engine (`io.getstream:stream-webrtc-android:1.3.10`):**
  - Peer-to-peer DTLS-SRTP audio and video calling using `PeerConnectionFactory`, `EglBase`, hardware AEC/NS (`JavaAudioDeviceModule`), `DefaultVideoEncoderFactory` / `DefaultVideoDecoderFactory`, and `Camera2Enumerator` front/back switching.
  - Remote candidate queueing before `remoteDescription`, audio focus + `AudioManager.MODE_IN_COMMUNICATION` earpiece/speaker/Bluetooth routing (`AndroidCallAudioController`), and Android 14+ typed foreground service (`BlackCallForegroundService`, `foregroundServiceType="microphone|camera"`).
- **Authenticated WebSocket Signaling (`CallSignalingEngine` & `BlackCallSignalingClient`):**
  - Events routed over authenticated `/ws` using server-verified JWT `sub` (`call.invite`, `call.invite.ack`, `call.ringing`, `call.accept`, `call.reject`, `call.offer`, `call.answer`, `call.ice_candidate`, `call.end`, `call.busy`, `call.timeout`, `call.error`).
  - Supports 45s unanswered ring timeout, caller/callee busy detection, blocklist enforcement, 12s WSS reconnect grace window + ICE restart, and REST fallback (`POST /api/v1/calls/:callId/end`).
- **STUN / Self-Hosted Coturn TURN Configuration:**
  - `GET /api/v1/calls/ice-servers` issues STUN defaults and ephemeral HMAC-SHA1 TURN credentials compatible with Coturn `use-auth-secret` (`STUN_URLS`, `TURN_URLS`, `TURN_SECRET`, `TURN_TTL_SECONDS`) without hardcoding secrets.
- **Calling UI & Entry Points:**
  - `CallsScreen` (dial by `@username` or searched BLACK peer, call history synced between PostgreSQL `call_sessions` and Room `call_history`), 1-tap Voice/Video buttons inside live BLACK `ChatDetailScreen` and `ContactsScreen`, global `IncomingCallScreen` overlay, full-screen `ActiveCallScreen` (with PiP local preview, mute, speakerphone, camera toggle, camera flip, `MM:SS` timer, and ended summary), and minimized active-call return strip.
- **Permissions (`AndroidManifest.xml`):**
  - Runtime-requested: `RECORD_AUDIO`, `CAMERA`, `BLUETOOTH_CONNECT` (API 31+, for Bluetooth headset call routing).
  - Install-time: `MODIFY_AUDIO_SETTINGS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `FOREGROUND_SERVICE_CAMERA`.

### 2. Telegram Mode Calling Status (Honest Capability Disclosure)
- **Status:** `Pending (Blocked by missing libtgcalls)` — surfaced via `TelegramRepository.callCapabilityStatus`, `CallsScreen`, `ContactsScreen`, and `ChatDetailScreen`.
- Direct artifact inspection of `dev.g000sha256:tdl-coroutines:18.0.0` (TDLib **1.8.70**) shows MTProto call signaling DTOs (`Call`, `CallServer`, `CallState*`) are present, but the bundled native library is `libtdjsonjava.so` only (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) with **no `libtgcalls` / `libtgvoip` native media binary**.
- BLACK MESSENGER never fakes Telegram calls and never routes Telegram calls through the BLACK backend.

---

## Project Structure

```text
├── app/
│   ├── build.gradle.kts                 # AGP 9.1.1, Kotlin 2.4, Compose, Hilt, Room, tdl-coroutines 18.0.0, WebRTC 1.3.10
│   └── src/main/
│       ├── AndroidManifest.xml          # Permissions + BlackCallForegroundService (microphone|camera)
│       ├── res/font/                    # Bundled Space Grotesk, Plus Jakarta Sans, JetBrains Mono
│       ├── res/drawable/                # Adaptive icon + generated brand artwork
│       └── java/com/example/
│           ├── BlackMessengerApp.kt     # @HiltAndroidApp + notification channels (calls, uploads)
│           ├── MainActivity.kt          # Edge-to-edge Compose host
│           ├── call/                    # Stage 4: model/, signaling/, webrtc/, service/, repository/
│           ├── core/                    # Room v2 (call_history), M3 components, Keystore AES-256-GCM
│           ├── data/black/              # BLACK REST API, WSS client & repository
│           ├── di/                      # Hilt singleton bindings
│           ├── navigation/              # @Serializable Navigation Compose + ActiveCallRoute & incoming overlay
│           ├── tdlib/                   # Genuine TDLib 1.8.70 MTProto repository, driver & media staging
│           ├── ui/                      # Home, Chats, ChatDetail, Calls, CallIncoming, CallActive, Contacts, Uploads, Profile, Settings
│           └── upload/                  # Resumable UploadEngine & WorkManager UploadWorker
├── backend/black-server/                # Node.js + TypeScript + PostgreSQL + WSS chat, upload & call signaling server
├── docs/ARCHITECTURE.md
├── .env.example
└── README.md
```

---

## Setup, Migration & Two-Device Testing

### 1. Android Build & Telegram API Credentials
1. Obtain **`TELEGRAM_API_ID`** and **`TELEGRAM_API_HASH`** from [https://my.telegram.org](https://my.telegram.org) and add them to the **AI Studio Secrets panel** (or local `.env` copied from `.env.example`).
2. Build debug APK:
   ```bash
   gradle :app:assembleDebug
   ```
3. Run offline JVM unit tests:
   ```bash
   gradle :app:testDebugUnitTest --tests com.example.ExampleUnitTest --tests com.example.Stage2ModelsUnitTest --tests com.example.UploadModelsUnitTest --tests com.example.TelegramRepositoryTest --tests com.example.TelegramAuthViewModelTest --tests com.example.BlackCallSignalingCodecTest --tests com.example.BlackCallRepositoryTest
   ```

### 2. BLACK Backend, PostgreSQL Migration & Coturn TURN
1. Apply the base schema (fresh DB) or Stage 4 migration (existing DB):
   ```bash
   psql "$DATABASE_URL" -f backend/black-server/sql/schema.sql
   # OR for an existing Stage 1-3 database:
   psql "$DATABASE_URL" -f backend/black-server/sql/migrations/002_stage4_calling.sql
   ```
2. Configure `backend/black-server/.env` from `backend/black-server/.env.example`:
   - `DATABASE_URL`, `JWT_SECRET`, `JWT_REFRESH_SECRET`
   - `STUN_URLS=stun:stun.l.google.com:19302`
   - For NAT/cellular traversal, run Coturn with `--use-auth-secret` and set `TURN_URLS=turn:turn.yourdomain.com:3478?transport=udp,turns:turn.yourdomain.com:5349?transport=tcp` and `TURN_SECRET=<coturn-static-auth-secret>`.
3. Build, test, and run backend:
   ```bash
   npm --prefix backend/black-server install
   npm --prefix backend/black-server run build
   npm --prefix backend/black-server test
   npm --prefix backend/black-server start
   ```

### 3. Testing Real Calls Between Two Physical Android Devices
1. Host `backend/black-server` behind HTTPS/WSS (e.g., Nginx/Caddy TLS proxy forwarding `/api/*` and `/ws`).
2. On **Device A** and **Device B**, open **Profile -> BLACK SERVER -> BLACK Settings / Account**, set the HTTPS server URL, and register/sign in with two distinct accounts (e.g., `@device_a` and `@device_b`).
3. Verify the WSS status dot shows **WSS LIVE** on Home/Calls on both devices.
4. On **Device A**, open **Profile -> BLACK Voice & Video Calls** (or Home -> New Signal -> **BLACK Voice & Video Calls**, or select `@device_b` in **CONNECT** / a live BLACK 1:1 chat), tap **Voice Call** or **Video Call**, and grant `RECORD_AUDIO` (+ `CAMERA` for video).
5. On **Device B**, accept the full-screen `IncomingCallScreen` overlay (granting mic/camera permissions), and verify bidirectional audio, remote + PiP video, mute, speaker toggle, camera toggle, front/back switch, `MM:SS` duration timer, background foreground notification, network drop reconnection, and call history persistence after hangup.

---

## GitHub APK Auto-Update System

BLACK MESSENGER distributes signed Android APKs directly via **GitHub Releases** (not Google Play In-App Updates) from [`iyeasin722/BLACK-MESSENGER`](https://github.com/iyeasin722/BLACK-MESSENGER) (`main` branch) for package ID `com.aistudio.blackmessenger.yxz94k`.

### Signing Key Continuity (Critical)
- Every release APK **must** keep `applicationId = "com.aistudio.blackmessenger.yxz94k"` and **must** be signed with the **same original release keystore (`my-upload-key.jks`, alias `upload`)** used for the installed app.
- Never publish debug-signed builds (`debug.keystore`) and never regenerate a new keystore per release—Android rejects upgrades if the signing certificate differs.
- Keep `my-upload-key.jks`, `STORE_PASSWORD`, and `KEY_PASSWORD` strictly out of Git. If the original release keystore is lost, existing installations cannot be updated cleanly without uninstalling first.

### Option A: Automated Release via GitHub Actions (`.github/workflows/android-release.yml`)
1. In [`iyeasin722/BLACK-MESSENGER`](https://github.com/iyeasin722/BLACK-MESSENGER) **Settings -> Secrets and variables -> Actions**, add these repository secrets:
   - `ANDROID_KEYSTORE_BASE64`: Base64-encoded contents of your original `my-upload-key.jks` (`base64 -w0 my-upload-key.jks`)
   - `ANDROID_STORE_PASSWORD`: Keystore password
   - `ANDROID_KEY_PASSWORD`: Key password for alias `upload`
   - Optional app config secrets: `TELEGRAM_API_ID`, `TELEGRAM_API_HASH`, `BLACK_API_BASE_URL`, `BLACK_WS_URL`
2. Push a release tag (or trigger `workflow_dispatch` manually):
   ```bash
   git tag v1.0.1
   git push origin v1.0.1
   ```
3. The workflow validates `iyeasin722/BLACK-MESSENGER` and signing secrets, builds `:app:assembleRelease`, verifies `com.aistudio.blackmessenger.yxz94k` and non-debug certificate via `aapt2`/`apksigner`, computes `sha256sum`, creates the GitHub Release, uploads `BLACK-MESSENGER-v1.0.1.apk` and `release-info.json`, updates `version.json` on `main` with the real release asset URL and SHA-256 hash, and publishes the release.

### Option B: Manual Release & `version.json` Update
1. Export signing credentials locally (never commit them):
   ```bash
   export KEYSTORE_PATH=/secure/path/to/my-upload-key.jks
   export STORE_PASSWORD='your-store-password'
   export KEY_PASSWORD='your-key-password'
   ```
2. Build the signed APK with a strictly higher `versionCode`:
   ```bash
   ./gradlew :app:assembleRelease -PblackVersionCode=2 -PblackVersionName=1.0.1
   cp app/build/outputs/apk/release/app-release.apk BLACK-MESSENGER-v1.0.1.apk
   sha256sum BLACK-MESSENGER-v1.0.1.apk
   ```
3. In [`iyeasin722/BLACK-MESSENGER`](https://github.com/iyeasin722/BLACK-MESSENGER) -> **Releases -> Draft a new release**, create tag `v1.0.1`, upload `BLACK-MESSENGER-v1.0.1.apk`, and publish the release.
4. Once the `v1.0.1` release and APK asset are published, update `version.json` on `main` with the **real** SHA-256 hash and file size (target APK URL shown below — only valid after publishing):
   ```json
   {
     "versionCode": 2,
     "versionName": "1.0.1",
     "apkUrl": "https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/v1.0.1/BLACK-MESSENGER-v1.0.1.apk",
     "sha256": "<64-char-sha256-hex>",
     "fileSizeBytes": 12345678,
     "mandatory": false,
     "minSupportedVersion": 1,
     "changelog": [
       "Improved performance",
       "Bug fixes",
       "New features"
     ]
   }
   ```

### How Users Receive & Install Updates
- **Startup, Periodic WorkManager (every 12h), & Manual Check:** `VersionChecker` fetches `https://raw.githubusercontent.com/iyeasin722/BLACK-MESSENGER/main/version.json` over HTTPS using ETag (`If-None-Match`) and cooldown caching (`GITHUB_UPDATE_OWNER=iyeasin722`, `GITHUB_UPDATE_REPO=BLACK-MESSENGER`, `GITHUB_UPDATE_BRANCH=main`).
- **Notification & UI:** Newer releases show the BLACK Update Dialog (with version comparison, changelog, file size, **Update Now**, and **Later**) and optionally post a notification on `black_app_updates`. If `mandatory` is `true` and installed `versionCode < minSupportedVersion`, incompatible live BLACK features display a non-trapping update guard directing users to **Settings -> Software Updates**.
- **Verified Download & Android PackageInstaller:** `ApkDownloader` streams from verified `https://` GitHub Release URLs under `iyeasin722/BLACK-MESSENGER` only, shows progress `%` + bytes, enforces SHA-256 verification, and deletes invalid/incomplete files. `ApkInstaller` prompts for Android 8+ **Install unknown apps** permission if needed, performs pre-flight package ID & certificate matching, and runs Android's system `PackageInstaller` consent flow.

### Troubleshooting Failed Updates
- **"APK signature mismatch" / `STATUS_FAILURE_CONFLICT`:** The release APK was signed with a different keystore than the currently installed APK (for example, `debug.keystore` vs `my-upload-key.jks`). Re-sign with the original release keystore or uninstall the differently signed build first.
- **"SHA-256 verification failed":** The `sha256` field in `version.json` does not match the uploaded `.apk` asset, or the download was corrupted. Recompute `sha256sum BLACK-MESSENGER-vX.Y.Z.apk` and update `version.json`.
- **"version.json was not found" (HTTP 404):** Verify `version.json` exists on the `main` branch of `iyeasin722/BLACK-MESSENGER` and verify `GITHUB_UPDATE_OWNER=iyeasin722`, `GITHUB_UPDATE_REPO=BLACK-MESSENGER`, `GITHUB_UPDATE_BRANCH=main`.
- **Android blocks install dialog:** Grant **Allow from this source** when prompted on Android 8+ (`REQUEST_INSTALL_PACKAGES`).
- **Rate limit (HTTP 403/429):** Background checks throttle via a 1-hour cooldown and HTTP `ETag`; wait until the GitHub rate-limit window resets and retry manually in Settings.

