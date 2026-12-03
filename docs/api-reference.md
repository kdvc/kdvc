# API reference

Base URL: `http://localhost:8000` (local) · `https://kdvc.ogustavo.dev` (production). Interactive Swagger: `/docs`.

## Authentication

Protected routes require:

```
Authorization: Bearer <access_token>
```

Tokens are JWTs issued by the server, valid for **7 days** (access) and **30 days** (refresh).

**E-mail domain rules (Google sign-in):**

| Domain | Role assigned |
|---|---|
| `@ccc.ufcg.edu.br` | `STUDENT` |
| `@computacao.ufcg.edu.br` / `@dsc.ufcg.edu.br` | `TEACHER` |
| Others | ❌ Access denied |

> `+1` anywhere in the e-mail local part also maps to `TEACHER` (testing hook).

## Endpoints

### Auth — `/auth`

| Method | Route | Auth | Description |
|---|---|---|---|
| POST | `/auth/login` | ❌ | Login with e-mail and password (accounts with a password only; there is no public sign-up). Students must also send `deviceId`. Returns `access_token` and user data. |
| POST | `/auth/refresh` | ❌ | Exchange a valid `refresh_token` for a new `access_token`. |
| GET | `/auth/me` | ✅ | Profile of the authenticated user (from the token). |
| POST | `/auth/google/login` | ❌ | Mobile login: receives the Google `id_token` (Bearer header or body) and `deviceId` (body), and returns internal JWTs. Creates the user on first access. See [one phone per student](#one-phone-per-student). |
| GET | `/auth/google/callback` | ❌ | Web OAuth callback (receives `code` as query param). |

### One phone per student

A student account is bound to the first phone that signs in. The app sends `deviceId` (Android's `ANDROID_ID`) to `POST /auth/google/login`; the server stores it in `User.deviceId` (unique, so one phone also can't hold two student accounts) and puts it in the access and refresh tokens.

- Sign-in from another phone → **409** ("Esta conta já está vinculada a outro celular…").
- Phone already bound to another student → **409**.
- No `deviceId` (old app) → **403**.
- A student token whose `deviceId` isn't the bound phone → **401** on every route, including `/auth/refresh`. Raw Google `id_token`s are refused for students, since they carry no phone.
- A teacher of a course the student is enrolled in releases the phone with `DELETE /courses/:id/students/:studentId/device`; the next phone to sign in is bound, and the old phone's tokens stop working.

Teachers are not bound.

### Users — `/users`

| Method | Route | Auth | Description |
|---|---|---|---|
| GET | `/users/:id` | ✅ | Fetch a user by ID (never includes the password hash). |
| PATCH | `/users/:id` | ✅ | Update own profile (`name`, `displayName`, `enrollmentId`, `profilePicture`). Only the own user. Role and e-mail can't be changed. |
| DELETE | `/users/:id` | ✅ | Delete own account. |

### Courses — `/courses`

| Method | Route | Auth | Role | Description |
|---|---|---|---|---|
| POST | `/courses` | ✅ | TEACHER | Create a course. Authenticated teacher becomes the owner. Accepts optional schedules and student e-mails. Returns a 7-character `joinCode`. |
| GET | `/courses` | ✅ | Any | List courses: teachers see owned ones (with `activeClassId`/`lastClassId`); students see enrolled ones. |
| GET | `/courses/:id` | ✅ | Any | Course detail with students, classes and schedules. Owner only for teachers; enrolled only for students. Students see a `present` flag, a `presentCount` and the roster (name) per class. |
| PATCH | `/courses/:id` | ✅ | TEACHER | Update name, description or picture. Owner only. |
| DELETE | `/courses/:id` | ✅ | TEACHER | Delete the course. Owner only. |
| POST | `/courses/join` | ✅ | STUDENT | Enroll in a course with `{ "code": "ABC2345" }` (case-insensitive). 404 for unknown codes, 400 if already enrolled. |
| POST | `/courses/:id/join-code/rotate` | ✅ | TEACHER | Generate a new `joinCode` for the course. Owner only. |
| POST | `/courses/:id/students` | ✅ | TEACHER | Enroll a student by ID. |
| POST | `/courses/:id/students/batch` | ✅ | TEACHER | Batch-enroll by e-mail (`{ "emails": [...] }`). Creates missing `@ccc` accounts automatically. Returns `{ message, added, skipped }`; `skipped` lists e-mails that are not student e-mails. |
| GET | `/courses/:id/students` | ✅ | TEACHER | List enrolled students. |
| DELETE | `/courses/:id/students/:studentId` | ✅ | TEACHER | Unenroll a student. |
| DELETE | `/courses/:id/students/:studentId/device` | ✅ | TEACHER | Release an enrolled student's bound phone so they can sign in on another one. Owner only. |
| GET | `/courses/:id/classes` | ✅ | Any | All classes of the course with attendance records. Owner teacher or enrolled student only (403 otherwise). |

### Classes — `/classes`

| Method | Route | Auth | Role | Description |
|---|---|---|---|---|
| POST | `/classes` | ✅ | TEACHER | Create a class (`courseId`, `topic`, `date`). Own courses only. |
| GET | `/classes/:id` | ✅ | Any | Class detail with its attendances (student id/name only). Owner teacher or enrolled student only. |
| GET | `/classes/:id/attendance` | ✅ | Any | Present list of the class (`studentId`, `createdAt`, `student: {id, name, displayName}`). Owner teacher or enrolled student only. |
| PATCH | `/classes/:id` | ✅ | TEACHER | Update topic, date or course (to another own course). Owner only. |
| DELETE | `/classes/:id` | ✅ | TEACHER | Delete a class. Owner only. |
| POST | `/classes/:id/attendance` | ✅ | Any | Register presence. Teachers pass `{ "studentId": "..." }` (own courses only). Students pass `{ "token": "<12 hex>" }`, the current BLE beacon token. It is accepted only while attendance is open and for the current 30 s slot (2 slots of grace behind, 1 ahead); otherwise **403**. |
| POST | `/classes/:id/session/start` | ✅ | TEACHER | Open attendance (for 3 h) and return the beacon config `{ classId, beaconId, secret (base64), slotSeconds, serverTime }`. Owner teacher only. |
| POST | `/classes/:id/session/stop` | ✅ | TEACHER | Close attendance. |

### Attendance — BLE beacon v2

| Method | Path | Auth | Role | Description |
|---|---|---|---|---|
| GET | `/beacons/:beaconId` | ✅ | STUDENT | Resolve a beacon heard over BLE: `{ classId, courseId, topic, registered, blocked }`. **404** if attendance is closed, **403** if not enrolled. |
| POST | `/attendance/code` | ✅ | STUDENT | `{ "code": "123456" }`: register with the 6-digit code shown on the teacher's screen (open classes of the student's courses only). |

**Wire format** (`android/.../ble/BleProtocol.kt` ↔ `server/src/utils/beacon-token.ts`): non-connectable legacy advertisement with service data under UUID `6b647663-0002-4b44-9643-6b6476630002` = `0x02 | beaconId (int32 BE) | token (6 bytes)`. `token = HMAC-SHA256(secret, floor(unixSeconds / 30))[0..6]`, `code = uint32(token[0..4]) % 1 000 000`. The class UUID and the secret are never broadcast or returned to students.
| DELETE | `/classes/:id/attendance/:studentId?block=true` | ✅ | TEACHER | Remove a student's presence. With `block=true` the student can't register again in this class (token or code → **403**) until the teacher marks them present, which lifts the block. |

## Error format

Errors follow NestJS defaults:

```json
{ "statusCode": 403, "message": "You are not enrolled in this course" }
```

The Android app surfaces `message` (or `error`) directly in its error dialogs.
