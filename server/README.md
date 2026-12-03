# KDVC Server (NestJS)

REST API for the KDVC attendance system. PostgreSQL via Prisma, JWT auth, Google sign-in.

## Setup

```bash
docker run -d --name kdvc-db -p 5432:5432 -e POSTGRES_USER=kdvc -e POSTGRES_PASSWORD=kdvc -e POSTGRES_DB=kdvc postgres:17   # kdvc:kdvc@localhost:5432/kdvc
npm ci
npx prisma generate
npx prisma migrate dev
```

Create a `.env` in this directory (see the root [getting started guide](../docs/getting-started.md) for the full variable reference):

```
JWT_SECRET_KEY=<long random string>     # mandatory
GOOGLE_CLIENT_ID=<google web client id> # mandatory for Google login
```

## Run

```bash
npm run start:dev     # watch mode → http://localhost:8000
```

Swagger: `http://localhost:8000/docs`

## Tests

```bash
npm run test          # unit + e2e (requires the Postgres above)
```

## Notes

- The database connection uses `DATABASE_URL` when set, else `DB_HOST`/`DB_USER`/`DB_PASSWORD`/`DB_NAME` (defaults: `kdvc`). See `.env.example`.
- API reference: [`docs/api-reference.md`](../docs/api-reference.md) · Known issues: [`docs/limitations.md`](../docs/limitations.md)
