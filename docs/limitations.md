# Known limitations

Honest list of caveats, split into **server** and **Android app**. Several of these are inherited from the original system and were deliberately left untouched when the app was rewritten in Kotlin.

## Server

### Setup pitfalls

- **`DATABASE_URL` is read only by the Prisma CLI** (migrations, via `server/prisma.config.ts`); the app builds its connection from `DB_HOST/DB_USER/DB_PASSWORD/DB_NAME/DB_PORT` at runtime. Setting `DATABASE_URL` alone has no effect on the running API.
- **`npm run test:e2e` does not load `.env.test`** (`test/jest-e2e.json` lacks `setupFilesAfterEnv`), so JWT-dependent specs fail unless env vars are exported in the shell. Use `npm run test`, which CI runs.
- **`npm run nodemon` is an infinite recursion** (`nodemon` script calls itself) and never works.
- **No `.env.example` is committed** — the required variables are documented in [getting started](./getting-started.md) and [deployment](./deployment.md).

### Security (known, unfixed)

These affect any client of the API, including the Kotlin app:

- **`POST /users` is public and unrestricted** — anyone can create a user with any e-mail/role (domain checks apply only to Google sign-in and batch enrollment).
- **Privilege escalation** — `PATCH /users/:id` accepts a `role` field and only checks that you edit yourself, so a student can promote themselves to `TEACHER`.
- **`GET /users/:id` returns the password hash** (only `GET /auth/me` strips it).
- **No ownership checks on classes** — any `TEACHER` can update/delete any course's classes; any authenticated user can read any class's attendance list.
- **Attendance proximity is checked with a rotating token, not measured.** Students must send the current beacon token (or the 6-digit code), which changes every 30 s and is only valid while the teacher's session is open. A student in the room can still relay the current code to someone outside within that window. The token proves recent contact, not physical presence.

### Behavior notes

- E-mail domain rules (`+1` in the local part → TEACHER; `computacao`/`dsc` → TEACHER; `ccc` → STUDENT) are applied only at account creation; existing users are never re-validated.
- Batch enrollment silently skips invalid/non-`ccc` e-mails (partial success).
- Unused dependencies (`sequelize`, `@nestjs/websockets`, `ws`) are installed but not used.

## Android app

- **Android-only by design.** The Kotlin app replaced the React Native client entirely; there is no iOS target. The BLE protocol has no iOS implementation.
- **Physical device required for BLE.** Advertising/scanning cannot be exercised on emulators; the 6-digit code path and the rest of the app can. Some low-end phones can't advertise (no BLE peripheral mode); the teacher screen says so and the class runs on the code alone.
- **Student BLE scanning runs only while the home screen is visible** (by design, for battery). The teacher's beacon runs in a foreground service and keeps broadcasting with the screen off.
- **Android 8–11 need location services on** for students to receive BLE scan results (an OS rule). The app prompts for it; Android 12+ doesn't need it.
- **Attendance modal/presence registration requires network.** The Room cache shows last-known courses/classes offline, but registering presence and starting classes need the API.
- **Access token expiry (7 days) triggers a silent re-login** unless a refresh token is present — the app stores the refresh token and uses `POST /auth/refresh`, but if the server session is gone the login screen is shown again.
- **Course pictures are stored as base64 data URIs** in a Postgres `TEXT` column — fine for small images, not suitable for large photos.
- **Release builds are not minified/signed for distribution** — the release build type currently signs with the debug keystore.
- **Google Sign-In requires the registered SHA-1.** The project reuses the original debug keystore so the existing Google web client keeps working; a new keystore would need its SHA-1 added in the Google Cloud console.

## Server ↔ app contract notes

- BLE protocol v2 is documented in [api-reference.md](./api-reference.md#attendance--ble-beacon-v2). Both sides share a test vector (`BleProtocolTest` / `beacon-token.spec.ts`); change them together.
- Clients from before protocol v2 can't register student presence anymore (the server now requires a token).
- `GET /courses` returns `activeClassId`/`lastClassId` only for the teacher view (based on today's date, not on the attendance session).
