# KDVC — Keep Daily Virtual Check-in

Attendance management system for in-person classes at UFCG (Universidade Federal de Campina Grande), composed of:

- **`android/`** — native Android app (Kotlin, Jetpack Compose). Teachers start a class and advertise a BLE beacon; students nearby register their presence.
- **`server/`** — REST API (NestJS + Prisma + PostgreSQL). Issues JWTs, enforces e-mail domain rules, stores courses/classes/attendances.

## Documentation

| Doc | Contents |
|---|---|
| [Getting started](./docs/getting-started.md) | Developer orientation: run the server and the Android app from scratch, tests, CI |
| [Limitations](./docs/limitations.md) | Known issues and caveats (server setup pitfalls, security notes, app constraints) |
| [User guide](./docs/user-guide.md) | How students and teachers use the app |
| [API reference](./docs/api-reference.md) | REST endpoints, auth, and e-mail domain rules |

## Quickstart

**Server** (requires Docker + Node 20):

```bash
cd server
docker run -d --name kdvc-db -p 5432:5432 -e POSTGRES_USER=kdvc -e POSTGRES_PASSWORD=kdvc -e POSTGRES_DB=kdvc postgres:17   # PostgreSQL on :5432 (user/pass/db: kdvc)
cp .env.test .env             # then edit — see docs/getting-started.md for required vars
npm ci
npx prisma generate
npx prisma migrate dev
npm run start:dev             # → http://localhost:8000 (Swagger: /docs)
```

**Android app** (requires Android Studio / SDK 35, JDK 17):

```bash
cd android
./gradlew assembleDebug       # or open the folder in Android Studio and Run
```

By default the **debug** build talks to `http://10.0.2.2:8000/` (local server through the Android emulator) and the **release** build to `https://kdvc.ogustavo.dev/`. See [getting started](./docs/getting-started.md) for details.

## Access rules

Sign-in is Google-only. The e-mail domain decides the role:

| Domain | Role |
|---|---|
| `@ccc.ufcg.edu.br` | `STUDENT` |
| `@computacao.ufcg.edu.br` / `@dsc.ufcg.edu.br` | `TEACHER` |
| Others | ❌ Access denied |

Tokens are JWTs issued by the server (7-day access / 30-day refresh). Protected routes require `Authorization: Bearer <access_token>`.
