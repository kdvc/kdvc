# Deploying the KDVC server in Docker

The server ships as a multi-stage Docker image (`server/Dockerfile`) and a Compose stack (`server/docker-compose.yaml`) with three services:

| Service   | Image target | Purpose                                                        |
| --------- | ------------ | -------------------------------------------------------------- |
| `db`      | `postgres:17` | Database, named volume `kdvc_pg_data`, healthchecked           |
| `migrate` | `migrate`     | One-shot `prisma migrate deploy`; `app` waits for it to finish |
| `app`     | `runtime`     | NestJS API on port `8000` (non-root user)                      |

Migrations run once per deploy via the `migrate` service — not on every app boot.

## 1. Prerequisites

- A Linux VM with Docker Engine + Compose plugin (`docker compose version` ≥ 2.x)
- Ports `8000` (API) open; `443` if you put nginx/Certbot in front (recommended)
- A Google Cloud OAuth **Web client** whose Authorized redirect URI points at your domain (see step 4)

## 2. Environment

Create `server/.env` on the VM (never commit it):

```bash
# Required
JWT_SECRET_KEY=change-me-to-a-long-random-string
GOOGLE_CLIENT_ID=your-web-client-id.apps.googleusercontent.com

# Database (defaults shown; used by both db service and app)
DB_USER=kdvc
DB_PASSWORD=change-me
DB_NAME=kdvc

# Optional
GOOGLE_CLIENT_SECRET=          # only needed for the web OAuth code flow
GOOGLE_REDIRECT_URI=https://api.your-domain/auth/google/callback
APP_PORT=8000                  # host port for the API
```

All Compose variable references read this file automatically (Compose loads `.env` from the project directory).

## 3. Build and start

```bash
cd server
docker compose up -d --build
```

Verify:

```bash
docker compose ps          # db healthy, migrate exited 0, app running
curl http://localhost:8000/docs   # Swagger UI
```

Logs:

```bash
docker compose logs -f app
```

## 4. Google Console

For the mobile app the redirect URI is irrelevant (`POST /auth/google/login` exchanges an `id_token` directly). If you ever use the web OAuth flow, add to the Web client:

```
https://api.your-domain/auth/google/callback
```

and set `GOOGLE_REDIRECT_URI` to the same value. `GOOGLE_CLIENT_ID` in the app (`BuildConfig.GOOGLE_WEB_CLIENT_ID`) must match the server's `GOOGLE_CLIENT_ID`.

## 5. HTTPS with nginx + Certbot (recommended)

Point DNS at the VM, then:

```bash
sudo apt install -y nginx certbot python3-certbot-nginx
sudo tee /etc/nginx/sites-available/kdvc <<'EOF'
server {
    listen 80;
    server_name api.your-domain;

    client_max_body_size 4m;   # app sends base64 images in JSON (2 MB body limit server-side)

    location / {
        proxy_pass http://127.0.0.1:8000;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
EOF
sudo ln -s /etc/nginx/sites-available/kdvc /etc/nginx/sites-enabled/
sudo nginx -t && sudo systemctl reload nginx
sudo certbot --nginx -d api.your-domain
```

Then point the Android release `API_URL` (`-PAPI_URL=https://api.your-domain/`) at it.

## 6. Updating a deployment

```bash
cd server
git pull
docker compose up -d --build   # migrate runs automatically before the new app starts
```

## 7. Backups

Postgres data lives in the Docker volume `kdvc_pg_data` (project-prefixed: `server_kdvc_pg_data` if the compose project is `server`).

```bash
docker compose exec db pg_dump -U kdvc kdvc > backup_$(date +%F).sql
# restore:
cat backup_2026-10-09.sql | docker compose exec -T db psql -U kdvc kdvc
```

## 8. Notes

- The app container runs as the unprivileged `node` user and listens on `8000` inside the network; only `APP_PORT` is published to the host.
- `db` is not published to the host by default (internal Docker network only). To poke it locally: `docker compose exec db psql -U kdvc kdvc`.
- The runtime image omits dev dependencies; the Prisma CLI used by `migrate` comes from the separate `migrate` target that keeps the full `node_modules`.
- `DATABASE_URL` is only consumed by the Prisma CLI (migrations); the app itself connects with `DB_HOST`/`DB_USER`/`DB_PASSWORD`/`DB_NAME`/`DB_PORT`.
