# PulseRelay — WhatsApp Automation Bot & Android Control App

PulseRelay is a two-part WhatsApp automation system consisting of:

1. **Android Control App (`/app`)** — A lightweight, iOS-inspired Jetpack Compose client (Kotlin, MVVM, Retrofit, OkHttp WebSocket, DataStore).
2. **Remote Automation Backend (`/backend`)** — A multi-user Node.js server powered by `@whiskeysockets/baileys` (WhatsApp Web Multi-Device), Express REST API, authenticated WebSockets, and SQLite with AES-256-GCM encrypted session storage.

---

## Architecture Overview

```
┌───────────────────────────┐        HTTPS REST + WSS         ┌─────────────────────────────────┐
│   PulseRelay Android App  │ ◄─────────────────────────────► │     PulseRelay Backend Server   │
│  (Kotlin / Compose UI)    │   Bearer JWT Auth + Live Events │  Express + ws + AutomationEngine│
└───────────────────────────┘                                 └────────────────┬────────────────┘
                                                                               │
                                                                               ▼
                                                              ┌─────────────────────────────────┐
                                                              │   Baileys Multi-Device Client   │
                                                              │  • Pairing Code / QR Linking    │
                                                              │  • AES-256-GCM SQLite Vault     │
                                                              │  • Silent Keyword Interceptor   │
                                                              └─────────────────────────────────┘
```

### Key Features
- **Official Pairing-Code Linking**: Link WhatsApp via phone number + 8-digit pairing code (`XXXX-XXXX`), persisted securely per user in encrypted SQLite so re-authentication isn't required on restarts.
- **Per-Sentence Script Splitting**: Multiline and multi-sentence scripts are parsed sequentially and queued in strict order with deduplication guards.
- **Automatic Suffix**: Optionally append `@everyone`, emojis (`🔥`, `❤️`), or custom signatures to every outgoing sentence.
- **Silent Secret Control Keyword**: Hashed with `scrypt` (never stored in plain text). When received from an authorized sender (self or configured chat), silently toggles `START` / `PAUSE` without sending any reply, reaction, or notification.
- **Hot-Reloadable Millisecond Delay**: Update `Sending Delay (ms)` (`0`, `20`, `100`, `500`, `1000`, or custom) while automation is running without restarting.
- **Pause / Resume Position Preservation**: Pausing via the UI or secret keyword preserves `currentIndex`; `STOP` resets to `0`.

---

## 1. Backend Server Deployment Instructions

### Prerequisites
- Node.js `>= 20.0.0` (or Docker + Docker Compose)
- OpenSSL (to generate secret keys)

### Configuration (`backend/.env`)
```bash
cd backend
cp .env.example .env
```
Generate strong 64-character hex secrets and set them in `backend/.env`:
```bash
# Example values (generate your own with `openssl rand -hex 32`)
PORT=8080
HOST=0.0.0.0
JWT_SECRET=<output-of-openssl-rand-hex-32>
SESSION_ENCRYPTION_KEY=<output-of-openssl-rand-hex-32>
DB_PATH=./data/pulserelay.db
```

### Option A: Run Directly with Node.js
```bash
cd backend
npm install
npm test
npm start
```

### Option B: Run with Docker Compose (Recommended for Production)
```bash
cd backend
docker compose up -d --build
```
Place Nginx, Caddy, or Cloudflare Tunnel in front of port `8080` to terminate TLS (`https://` and `wss://`).

---

## 2. Android APK Build Instructions

### Using Gradle CLI
```bash
# Debug APK
gradle :app:assembleDebug

# Release APK (configure release keystore environment variables if signing for distribution)
gradle :app:assembleRelease

# Run Unit & Robolectric Tests
gradle :app:testDebugUnitTest
```
The compiled debug APK will be written to `app/build/outputs/apk/debug/app-debug.apk`.

### Connecting the App to Your Server
1. Launch **PulseRelay** on your Android device or emulator.
2. Under **Remote Backend**, enter your server URL:
   - Android Emulator pointing to local backend: `http://10.0.2.2:8080`
   - Production server: `https://your-domain.example.com`
3. Create an account or sign in.
4. Select your **Country Code**, enter your **Phone Number**, and tap **Generate WhatsApp Pairing Code**.
5. On your phone's WhatsApp app: **Settings → Linked Devices → Link a Device → Link with phone number instead** and enter the 8-digit code.
6. Once status turns **Connected**, configure your Target Chat, Message Script, optional Automatic Suffix, Secret Control Keyword, and Sending Delay (ms), then tap **START**.

---

## 3. REST & WebSocket API Reference

### Authentication
- `POST /api/auth/register` — `{ email, password }` → `{ token, user }`
- `POST /api/auth/login` — `{ email, password }` → `{ token, user }`

### WhatsApp Connection (`Authorization: Bearer <token>`)
- `GET /api/whatsapp/status`
- `POST /api/whatsapp/connect`
- `POST /api/whatsapp/pairing-code` — `{ phoneNumber }` → `{ pairingCode }`
- `POST /api/whatsapp/disconnect`
- `GET /api/whatsapp/chats`

### Automation (`Authorization: Bearer <token>`)
- `GET /api/automation/state`
- `PUT /api/automation/config` — `{ targetJid, scriptText, suffix, delayMs, secretKeyword, caseSensitive, allowSelfTrigger, allowTargetChatTrigger }`
- `POST /api/automation/start`
- `POST /api/automation/pause`
- `POST /api/automation/stop`

### WebSocket (`/ws`)
Authenticate with `Authorization: Bearer <token>` header.
- Inbound events: `snapshot`, `whatsapp:status`, `whatsapp:pairing_code`, `whatsapp:qr`, `automation:state`, `error`
- Outbound commands: `ping`, `config:update`, `automation:start`, `automation:pause`, `automation:stop`
