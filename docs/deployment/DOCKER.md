# Running Gullygram in Docker

Full local stack — Postgres+PostGIS, Spring Boot API, Vite dev server. No JDK,
Maven, Node or Postgres needed on the host; only Docker Desktop.

```bash
docker compose up --build      # first run pulls images + builds the jar (~3-5 min)
```

| Service  | URL                                | Notes |
|---|---|---|
| Frontend | http://localhost:3000              | Vite dev server, HMR on |
| API      | http://localhost:8080/api/health   | `{"status":"UP"}` when ready |
| Postgres | `localhost:5432`                   | `gully_user` / `gully_pass` / `gullygram` |

The frontend proxies `/api`, `/uploads` and `/ws` to the backend container, so
the browser only ever talks to port 3000.

## Everyday commands

```bash
docker compose up -d              # start detached
docker compose logs -f backend    # tail API logs
docker compose down               # stop, keep data
docker compose down -v            # stop and WIPE the database
docker compose up --build backend # rebuild after Java changes
```

Backend code is baked into the image — rebuild it after Java changes. Frontend
source is bind-mounted, so edits hot-reload with no rebuild.

## Env vars

Nothing is required to boot: `application.yml` has working defaults and compose
supplies the datasource. Optional extras (put them under `backend.environment`
in `docker-compose.yml`, or use an `.env` file):

- `VITE_FIREBASE_*` (in `frontend/.env.local`) — needed for **phone OTP login**.
  Without them the app runs but SMS sign-in won't work.
- `RESEND_API_KEY`, `SMTP_*` — transactional email.
- `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` — paid circles (test keys are the default).
- `CLOUDINARY_*` — only when `STORAGE_TYPE=cloudinary`; local Docker stores
  uploads in the `uploads_data` volume.

## Notes / gotchas

- **Profile.** The image defaults to `SPRING_PROFILES_ACTIVE=prod` (what Render
  uses). Compose overrides it to `default`; `prod` expects an already-migrated
  database and would skip V1..V24 here.
- **Fresh database.** `DatabaseMigrationConfig` backfills V1..V24 as
  already-applied for the pre-Flyway prod DB. It now detects an empty database
  and runs the full migration set instead — that check is what makes a
  from-scratch bootstrap work.
- **Apple Silicon.** `postgis/postgis:15-3.3` is amd64-only and runs under
  emulation. It works, just slower; harmless for local dev.
- **Reset everything:** `docker compose down -v && docker compose up --build`.
