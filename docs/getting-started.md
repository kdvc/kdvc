# Getting started (developers)

KDVC has two deployable parts: a NestJS server and a native Android app. This guide takes you from clone to running on both, plus tests and CI.

## Prerequisites

| Component | Requirement |
|---|---|
| Server | Node.js 20+, Docker (for PostgreSQL) |
| Android app | JDK 17, Android SDK (API 35), Android Studio (recommended) or bare Gradle |
| Device for BLE | Physical Android device, **Android 8.0+ (API 26)**. BLE advertising/scanning does not work on emulators; everything else (including the 6-digit code) does |
| JDK | **17** for the Android build. Gradle 8.10 fails with a bare `27` error on newer JDKs, so set `JAVA_HOME` to a JDK 17 |

## 1. Server

### 1.1 Database

For local development run Postgres on its own, with its port open to the host:

```bash
docker run -d --name kdvc-db -p 5432:5432 -e POSTGRES_USER=kdvc -e POSTGRES_PASSWORD=kdvc -e POSTGRES_DB=kdvc postgres:17
```

The compose file inside `server/` is for production (see [deployment](./deployment.md)): it needs `server/.env` and keeps Postgres off the host, so the API and tests on your machine can't reach it.

This starts PostgreSQL 17 with user/password/database `kdvc` — the same values Prisma expects by default (`server/src/database/prisma.service.ts`).

### 1.2 Environment variables

No `.env` is committed. Copy `server/.env.example` to `server/.env`, or create it:

```bash
# Mandatory — JWT signing (the app fails hard without it)
JWT_SECRET_KEY=change-me-to-a-long-random-string

# Mandatory for Google sign-in (the only login the app uses)
GOOGLE_CLIENT_ID=396493098070-9p9p64ms4c9qsdv8v8hsgdfqgbcmtotp.apps.googleusercontent.com

# Only needed for the web OAuth code-exchange flow (not used by the Android app)
# GOOGLE_CLIENT_SECRET=...
# GOOGLE_REDIRECT_URI=http://localhost:8000/auth/google/callback

# Optional — server port (default 8000)
# PORT=8000

# Optional — database: DATABASE_URL wins; otherwise these (defaults shown)
# DATABASE_URL=postgresql://kdvc:kdvc@localhost:5432/kdvc
# DB_HOST=localhost
# DB_PORT=5432
# DB_USER=kdvc
# DB_PASSWORD=kdvc
# DB_NAME=kdvc
```

> **Pitfall:** the code reads `JWT_SECRET_KEY`, not `JWT_SECRET`. The app and the Prisma CLI both use `DATABASE_URL` when it is set.

### 1.3 Install, generate, migrate, run

```bash
cd server
npm ci
npx prisma generate        # required — prisma/generated is gitignored
npx prisma migrate dev     # creates/updates the schema
npm run start:dev          # watch mode
```

The API listens on `http://localhost:8000`. Interactive Swagger docs: `http://localhost:8000/docs`.

### 1.4 Server tests

```bash
npm run test               # runs unit AND e2e specs (needs the DB running; loads .env.test)
npm run test:cov
```

`npm test` is what CI runs (unit + e2e). `npm run test:e2e` runs only the e2e suites; both load `.env.test`.

## 2. Android app

### 2.1 Open and run

```bash
cd android
./gradlew assembleDebug    # CLI build
./gradlew testDebugUnitTest
./gradlew lintDebug
```

Or open `android/` in Android Studio and press Run on an emulator/device.

### 2.2 API base URL

The base URL is a `BuildConfig` field injected at build time from a Gradle property in `android/app/build.gradle.kts` — nothing machine-specific is committed to git:

| Property | Default | Purpose |
|---|---|---|
| `API_URL` | `http://192.168.101.108:8000/` | Fallback used when no property is set (dev convenience) |
| `GOOGLE_WEB_CLIENT_ID` | `396493098070-…apps.googleusercontent.com` | Google OAuth web client |

To point a build at another server, set the property (highest precedence first):

```bash
# One-off build
./gradlew assembleRelease -PAPI_URL=https://api.your-domain/

# Or persist per machine (gitignored): ~/.gradle/gradle.properties or android/local.properties
echo 'API_URL=http://192.168.1.50:8000/' >> android/local.properties
```

Debug builds allow cleartext HTTP via a debug-only manifest; release builds should use HTTPS.

Release builds are minified (R8) and signed with your release key when these are set (in `~/.gradle/gradle.properties` or `android/local.properties`, never committed); otherwise with the debug keystore:

```properties
RELEASE_STORE_FILE=/path/to/release.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=...
RELEASE_KEY_PASSWORD=...
```

A new key's SHA-1 must be added to the Android OAuth client in the Google Cloud console, or Google sign-in fails in that build.

### 2.3 Google Sign-In

The app exchanges a Google `id_token` for internal JWTs at `POST /auth/google/login`. The web client ID is in `BuildConfig.GOOGLE_WEB_CLIENT_ID` (same ID as the server's `GOOGLE_CLIENT_ID`). The project reuses the original debug keystore (`android/app/debug.keystore`, package `com.kdvc.mobile`) so the registered SHA-1 keeps working — do not replace it without updating the Google Cloud console.

### 2.4 BLE attendance flow (protocol v2)

- **Teacher:** `POST /classes/:id/session/start` returns a beacon id and secret. `TeacherSessionManager` broadcasts `beaconId + HMAC token` as non-connectable service data (`BleAdvertiser`, an `AdvertisingSet` updated in place every 30 s), shows the matching 6-digit code, and runs `AttendanceService` (foreground service) so it keeps going with the screen off. Stopping calls `session/stop`.
- **Student:** `StudentAttendanceManager` scans with a hardware service-data filter while the home screen is visible, resolves new beacons with `GET /beacons/:beaconId`, and registers with the freshest token (`POST /classes/:id/attendance { token }`). Without Bluetooth, the student types the code (`POST /attendance/code`).
- **Permissions** are requested in context by `rememberBluetoothGate` (`ble/BlePermissions.kt` picks the right set per Android version): scan on Android 12+, location (plus location services on) on Android 8–11, advertise/connect/notifications for teachers.

All protocol constants live in `ble/BleProtocol.kt`; the server side is `server/src/utils/beacon-token.ts`.

### 2.5 Architecture (android/)

```
app/src/main/java/com/kdvc/mobile/
  KdvcApp.kt / MainActivity.kt     # Hilt app, Compose host
  data/remote/                     # Retrofit ApiService, DTOs, AuthInterceptor, apiCall error mapping
  data/local/                      # Room (courses, students, schedules, classes, attendances)
  data/preferences/                # DataStore session (tokens + profile)
  data/repository/                 # AuthRepository, CourseRepository, ClassRepository (API + Room write-through)
  ble/                             # BleProtocol (v2 wire format + HMAC), BleAdvertiser, BleScanner, BlePermissions
  attendance/                      # StudentAttendanceManager, TeacherSessionManager (token rotation + polling), AttendanceService (foreground)
  export/                          # CSV generation + FileProvider share
  ui/                              # Compose screens: login, student, professor (+ live session) + shared components
  ui/theme/                        # Light/dark/dynamic theme, Spacing, KdvcIcons (instead of material-icons-extended)
```

Stack: Jetpack Compose (Material 3), Hilt, Retrofit + kotlinx.serialization, Room, DataStore, Coroutines/Flow, Credential Manager (Google). Min SDK 26 (Android 8.0).

## 3. CI

`.github/workflows/ci.yml` runs on pushes/PRs to `main`:

- **`server-test`** — Postgres via `server/docker-compose.yaml`, `prisma migrate dev`, `npm run test`.
- **`android-test`** — JDK 17, `./gradlew testDebugUnitTest lintDebug`.
