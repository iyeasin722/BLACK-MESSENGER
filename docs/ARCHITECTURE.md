# BLACK MESSENGER — Technical Architecture (Stage 4)

**Project Owner:** Yeasin Ali  
**Brand:** BLACK MESSENGER · *Powered by Yeasin XYZ*

## 1. Hybrid Dual-System Separation
BLACK MESSENGER runs two **strictly isolated** messaging and communication engines inside one native Kotlin + Jetpack Compose application:

1. **System 1 — Telegram Mode (`com.example.tdlib`)**
   - Uses official **Telegram TDLib 1.8.70** via `dev.g000sha256:tdl-coroutines:18.0.0` (`TdlClient` + bundled `libtdjsonjava.so` ABIs for `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) over **Telegram MTProto**.
   - Supports real phone + OTP + registration + 2FA authentication, chat lists, history pagination, send/reply/forward, contacts, and live `UpdateFile` media transfers.
   - **Calling Capability (`TdLibCallCapabilityStatus`):** `Pending (Blocked by missing libtgcalls)`. While TDLib exposes call signaling DTOs (`Call`, `CallServer`, `CallState*`), `dev.g000sha256:tdl-coroutines:18.0.0` does not package `libtgcalls` / `libtgvoip`. Telegram VoIP is never simulated or routed through BLACK Mode.

2. **System 2 — BLACK Mode (`com.example.data.black` + `com.example.call` + `/backend/black-server`)**
   - Independent **Node.js + TypeScript** backend using **Express REST**, **`ws` WebSockets**, **PostgreSQL**, and **JWT** sessions (`scrypt` password hashing, parameterized `pg` queries).
   - Android client encrypts BLACK JWT access & refresh tokens with **Android Keystore AES-256-GCM** (`KeystoreCryptoManager`) before persisting in Jetpack DataStore.

## 2. Stage 4 Real-Time WebRTC Calling Architecture (`com.example.call`)
- **WebRTC Engine (`AndroidWebRtcPeerManager`):**
  - Uses `io.getstream:stream-webrtc-android:1.3.10` with shared `EglBase`, hardware AEC/NS `JavaAudioDeviceModule`, `DefaultVideoEncoderFactory` / `DefaultVideoDecoderFactory`, and `Camera2Enumerator` capture & front/back switch.
  - Buffers remote ICE candidates until `remoteDescription` is set and triggers ICE restart (`iceRestart = true`) on transient media disconnects.
- **Signaling Protocol (`CallSignalingEngine` & `BlackCallSignalingClient`):**
  - Authenticated `/ws` validates JWT `sub` and derives sender identity server-side.
  - Events: `call.invite`, `call.invite.ack`, `call.ringing`, `call.accept`, `call.reject`, `call.offer`, `call.answer`, `call.ice_candidate`, `call.end`, `call.busy`, `call.timeout`, `call.error`.
  - Supports peer lookup by `calleeId`, `calleeUsername`, or `PRIVATE` `conversationId` membership; enforces blocklists (`user_blocks`), single-active-call busy detection, 45s ring timeout, 12s WSS reconnect grace window, and `POST /api/v1/calls/:callId/end` REST fallback.
- **STUN/TURN (`iceConfig.ts` + `GET /api/v1/calls/ice-servers`):**
  - Serves configured STUN URLs plus ephemeral Coturn HMAC-SHA1 credentials (`username = "<expiry>:<userId>"`, `credential = base64(hmac_sha1(TURN_SECRET, username))`) when `TURN_SECRET` is configured.
- **State Machine, Audio & Foreground Service:**
  - `BlackCallRepository` drives `CallState` (`Idle`, `OutgoingRinging`, `IncomingRinging`, `Connecting`, `Active`, `Reconnecting`, `Ended`) with 1s call duration ticker and Room `CallHistoryDao` persistence (DB v2 `call_history`, synced with `GET /api/v1/calls/history` / PostgreSQL `call_sessions`).
  - `AndroidCallAudioController` manages `AudioFocusRequest` and `AudioManager.MODE_IN_COMMUNICATION` across earpiece, speakerphone, and Bluetooth headsets.
  - `BlackCallForegroundService` runs with `foregroundServiceType="microphone|camera"` (only after runtime permissions are granted) with Return and Hangup notification actions.

## 3. Security & Play Policy Controls
- `usesCleartextTraffic="false"` in `AndroidManifest.xml` — HTTPS/WSS enforced.
- Zero broad storage permissions (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_*` omitted); uses Android Photo Picker (`PickVisualMedia`) and `OpenDocument`.
- Runtime permissions (`RECORD_AUDIO`, `CAMERA`) requested just-in-time on call initiation or incoming call acceptance.
- Zero hardcoded TURN credentials or user tokens in source code; ProGuard preserves `org.webrtc.**`, `org.drinkless.tdlib.**`, and `dev.g000sha256.tdl.**`.

## 4. GitHub APK Auto-Update Architecture (`com.example.update`)
- **Distribution Source:** GitHub Releases at [`iyeasin722/BLACK-MESSENGER`](https://github.com/iyeasin722/BLACK-MESSENGER) (`main` branch) using `version.json` (`versionCode`, `versionName`, `apkUrl`, `sha256`, `mandatory`, `minSupportedVersion`, `changelog`) plus optional `release-info.json` and release asset byte-size lookup (target `v1.0.1` asset URL: `https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/v1.0.1/BLACK-MESSENGER-v1.0.1.apk`, active once published).
- **Version Checking (`VersionChecker` & `UpdateCheckWorker`):**
  - Checks on startup (past Splash/Onboarding), manually in **Settings -> Updates**, and periodically every 12h via WorkManager.
  - Uses a 1-hour automatic cooldown + HTTP `ETag` (`If-None-Match`) caching in DataStore to prevent excessive GitHub requests, and cleanly distinguishes offline, rate-limited (403/429), missing release asset (404), invalid JSON, and untrusted URL states.
- **Secure Downloading (`ApkDownloader` & `Sha256Verifier`):**
  - Enforces HTTPS + trusted GitHub Release domains only, blocks duplicate downloads for the same asset URL, streams into app-confined `filesDir/updates/`, tracks byte/percentage progress, verifies SHA-256 checksums, and automatically deletes invalid or incomplete files.
- **Verified Installation (`ApkInstaller` & `UpdateInstallReceiver`):**
  - Handles Android 8+ `REQUEST_INSTALL_PACKAGES` permission, pre-checks package ID (`com.aistudio.blackmessenger.yxz94k`), `versionCode` monotonicity, and signing certificate SHA-256 continuity before launching Android `PackageInstaller` user consent. Never attempts silent installation and never reports updated until `STATUS_SUCCESS` + installed `versionCode` are confirmed.

