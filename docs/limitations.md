# Known limitations

Honest list of caveats, split into **server** and **Android app**. What is left here is by design, an OS rule, or a known trade-off.

## Server

### Security

- **Attendance proximity is checked with a rotating token, not measured.** Students must send the current beacon token (or the 6-digit code), which changes every 30 s and is only valid while the teacher's session is open. A student in the room can still relay the current code to someone outside within that window. The token proves recent contact, not physical presence.
- **One phone per student is enforced by `ANDROID_ID`.** It survives reinstalls but not a factory reset (the teacher then releases the old phone). On a rooted phone it can be faked; stronger proof would need Android Key Attestation or Play Integrity. It also binds an account to a phone, not to a person: a student can still hand their phone to someone else.
- **A student can delete their own account** (`DELETE /users/:id`) and sign in again on another phone. The new account starts with no courses and no attendance, so it shows up to the teacher.

### Behavior notes

- E-mail domain rules (`+1` in the local part → TEACHER; `computacao`/`dsc` → TEACHER; `ccc` → STUDENT) are applied only at account creation; existing users are never re-validated.
- Batch enrollment is a partial success: invalid or non-student e-mails are skipped and returned in `skipped`, and the app lists them.

## Android app

- **Android-only by design.** The Kotlin app replaced the React Native client entirely; there is no iOS target. The BLE protocol has no iOS implementation.
- **Physical device required for BLE.** Advertising/scanning cannot be exercised on emulators; the 6-digit code path and the rest of the app can. Some low-end phones can't advertise (no BLE peripheral mode); the teacher screen says so and the class runs on the code alone.
- **Student BLE scanning runs only while the home screen is visible** (by design, for battery). The teacher's beacon runs in a foreground service and keeps broadcasting with the screen off.
- **Android 8–11 need location services on** for students to receive BLE scan results (an OS rule). The app prompts for it; Android 12+ doesn't need it.
- **Attendance modal/presence registration requires network.** The Room cache shows last-known courses/classes offline, but registering presence and starting classes need the API.
- **Access token expiry (7 days) triggers a silent re-login** unless a refresh token is present — the app stores the refresh token and uses `POST /auth/refresh`, but if the server session is gone the login screen is shown again.
- **Pictures are stored as base64 data URIs** in a Postgres `TEXT` column. The app downsizes them to 512 px JPEG before upload and the API rejects anything over 500 000 characters, so this is fine for avatars, not for photo galleries.
- **Release builds use the debug keystore unless `RELEASE_STORE_FILE` and the related properties are set** (see [getting started](./getting-started.md#22-api-base-url)).
- **Google Sign-In requires the registered SHA-1.** The project reuses the original debug keystore so the existing Google web client keeps working; a new keystore would need its SHA-1 added in the Google Cloud console.

## Server ↔ app contract notes

- BLE protocol v2 is documented in [api-reference.md](./api-reference.md#attendance--ble-beacon-v2). Both sides share a test vector (`BleProtocolTest` / `beacon-token.spec.ts`); change them together.
- Clients from before protocol v2 can't register student presence anymore (the server now requires a token).
- `GET /courses` returns `activeClassId`/`lastClassId` only for the teacher view (based on today's date, not on the attendance session).
