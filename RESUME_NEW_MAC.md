# Gullygram — Resume on a New Mac

_Setup/handoff guide. Updated 2026-08-07. Pairs with `HANDOFF.md` (project state)._

This is the **environment + restore** guide for getting Gullygram running on a fresh Mac.
For *what the app is / where features stand*, read `HANDOFF.md`.

---

## 0. The stack (so you know what you're installing)

| Layer | Tech | Runs on | Notes |
|---|---|---|---|
| **Backend** | Spring Boot 3.4.0, **Java 17** (NOT 21), Maven (`./mvnw`) | `http://localhost:8080` | Updated: Java 21 → 17 for Lombok compatibility |
| **Database** | PostgreSQL 15 + **PostGIS**, Flyway migrations | `localhost:5432/gullygram` | Schema: V64 (class scheduling + attendance) |
| **Frontend** | React 18 + TypeScript + Vite + TailwindCSS | `http://localhost:3000` (or 5173 via `npm run dev`) | Vite dev server proxies /api to backend |
| **Mobile** | Capacitor 8 (iOS + Android), bundle `com.gullygram.app` | Xcode / Android Studio | Optional; requires Xcode 14+ |
| **Auth** | Spring Security + JWT; Firebase Phone Auth (SMS OTP) on FE | — | Firebase project: `gullygram-f7c03` |
| **Email** | Resend + SMTP (Spring Mail) | — | Transactional email via Resend API |
| **Hosting** | Backend → **Render**, Frontend → **Vercel**, CI/CD → GitHub Actions | prod via `main`, staging via `dev` | — |
| **Build Tool** | Lombok 1.18.40 (code generation) | — | **Critical**: Java 17 + Lombok 1.18.40 = works; Java 21 = fails |

- Repo: `git@github.com-gullygram:gullygram/gullygram.git` (custom SSH host — needs your key).
- Prod backend: `gullygram-hl38.onrender.com` · Frontend: `gullygram.vercel.app`.

---

## 1. Restore your backup first

You have `gullygram-backup-2026-06-30.zip` on Google Drive. Download it, then:

```bash
cd ~
unzip ~/Downloads/gullygram-backup-2026-06-30.zip   # → Gullygram/ + ssh-keys-backup/
```

This restores the project **including** the gitignored secret files
(`.env.local`, `frontend/.env.*`) and your full `.git` history with uncommitted changes.

---

## 2. Restore SSH keys (needed to push to GitHub)

```bash
mkdir -p ~/.ssh
cp ~/ssh-keys-backup/id_ed25519_gullygram* ~/.ssh/
cp ~/ssh-keys-backup/config ~/.ssh/          # or merge just the github.com-gullygram block
chmod 700 ~/.ssh
chmod 600 ~/.ssh/id_ed25519_gullygram ~/.ssh/config
chmod 644 ~/.ssh/id_ed25519_gullygram.pub
ssh -T git@github.com-gullygram                # should greet you as gullygram
```

---

## 3. Install tools

```bash
# Homebrew
/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"

# ⭐ CRITICAL: Java 17 (NOT Java 21 — Lombok incompatible with 21)
brew install openjdk@17 node git
brew install postgresql@15 postgis        # local DB with spatial support

# iOS (mobile builds) — optional
brew install cocoapods
# + install Xcode from the Mac App Store (14+ required), then:
sudo xcode-select --install
sudo xcodebuild -license accept

# Link Java 17 so the system finds it
sudo ln -sfn $(brew --prefix)/opt/openjdk@17/libexec/openjdk.jdk \
  /Library/Java/JavaVirtualMachines/openjdk-17.jdk
java -version    # must show 17.x (pom.xml specifies Java 17)
```

> **Why Java 17, not 21?**
> - Lombok 1.18.x has a known incompatibility with Java 21's internal compiler APIs (TypeTag.UNKNOWN not found).
> - Java 17 works perfectly with Lombok 1.18.40.
> - The codebase requires Java 16+ features (records, text blocks), so Java 11 won't work.
> - pom.xml is set to `<java.version>17</java.version>`.

---

## 4. Create the local database

```bash
brew services start postgresql@15
createdb gullygram
psql gullygram -c "CREATE EXTENSION IF NOT EXISTS postgis;"
```

The backend default points at `jdbc:postgresql://localhost:5432/gullygram`.
`ddl-auto: validate` + **Flyway** runs migrations automatically on startup
(`src/main/resources/db/`). If your local user/password differ from the default,
set:

```bash
export SPRING_DATASOURCE_USERNAME=your_user
export SPRING_DATASOURCE_PASSWORD=your_password
```

---

## 5. Run it locally

### Backend (terminal 1):

```bash
cd ~/Gullygram
# Load secrets (.env.local has SMTP, Resend, Firebase keys)
set -a; source .env.local; set +a

# Build + run (Java 17 required)
./mvnw clean compile         # first time: downloads deps, compiles with Lombok
./mvnw spring-boot:run       # starts on :8080
# or just:
./mvnw spring-boot:run       # skips clean if already compiled
```

**Endpoints:**
- API: `http://localhost:8080/api`
- Health: `http://localhost:8080/api/health` (may return 403 due to security — that's normal)

### Frontend (terminal 2):

```bash
cd ~/Gullygram/frontend
npm install
npm run dev          # http://localhost:3000 (Vite proxies /api → :8080)
```

Vite dev server auto-reloads on file changes.

### iOS app (optional, terminal 3):

```bash
cd ~/Gullygram/frontend
npm run build:ios:local   # build + cap sync + opens Xcode
# if Pods missing:
cd ios/App && pod install
# then Xcode → Build + Run on simulator
```

---

## 6. Secret files restored by the zip (verify they're present)

| File | Holds | Example/Source |
|---|---|---|
| `.env.local` (root) | SMTP creds, `RESEND_API_KEY`, `RESEND_FROM`, `APP_FRONTEND_URL` | From Render env vars + Resend dashboard |
| `frontend/.env.local` | `VITE_API_URL`, Firebase web config | `Firebase Console → gullygram-f7c03 → Settings` |
| `frontend/.env.production` | `VITE_API_URL`, `VITE_WEB_BASE_URL` (production URLs) | Vercel env |
| `frontend/.env.staging` | staging-specific overrides | For deploy-to-staging CI |
| `frontend/.env.native` | Native build (Capacitor) overrides | iOS/Android build config |

If any are missing, copy `frontend/.env.example`:

```bash
cd ~/Gullygram/frontend
cp .env.example .env.local
# then fill in:
# VITE_API_URL=http://localhost:8080
# VITE_*=... (from Firebase Console)
```

---

## 7. Accounts you'll need logins for (not in the zip)

| Service | Purpose | Login | Notes |
|---------|---------|-------|-------|
| **GitHub** (gullygram) | Code hosting | SSH key restored above | If 2FA enabled, use personal access token for HTTPS |
| **Render** | Backend + DB hosting | Cloud dashboard | Env vars: `SPRING_DATASOURCE_URL`, secrets |
| **Vercel** | Frontend hosting | `vercel.com` login | Linked to main/dev branches |
| **Firebase** (`gullygram-f7c03`) | Phone Auth (OTP) | Console login | Web SDK config in `frontend/.env` |
| **Razorpay** | Payments (paid circles) | Sandbox + production keys | Keys live in Render env (not local) |
| **Resend** | Transactional email | Dashboard | API key + sender email in `.env.local` |
| **Apple Developer** | App Store uploads | Dev account (paid $99/yr) | See `APP_STORE_DEPLOY.md` for flow |

---

## 8. Build + compile verification

```bash
cd ~/Gullygram

# Clean build (first time or after git pull)
./mvnw clean compile -q

# Expected output:
# ... 
# [INFO] BUILD SUCCESS
# [INFO] Total time: ~30-45s
# [INFO] Finished at: ...
```

If you see Lombok errors like `cannot find symbol: method getStartTime()`, **check:**
1. `java -version` returns 17.x (not 21, not 11)
2. pom.xml has `<java.version>17</java.version>`
3. `~/.m2/repository/org/projectlombok/lombok/` contains `1.18.40.jar` (not 1.18.30)

---

## 9. First thing after setup

```bash
cd ~/Gullygram
git status              # confirm any WIP changes are still there
git log --oneline -5    # confirm history intact, in sync with origin/main
git branch -a           # confirm you see all remote branches (main, dev, feature/*)
```

Then read `HANDOFF.md` for current feature state, and `DEV_WORKFLOW.md` /
`DEPLOYMENT.md` for the branch → deploy flow.

---

## 10. Attendance Feature (Latest Addition — 2026-08-07)

The attendance tracking system is **fully implemented and running**:

### What's new:
- **Database:** Migration V64 creates `society_class` + `society_class_session` tables
- **Backend APIs:**
  - `POST/GET/PUT/DELETE /api/admin/societies/{id}/sports/{id}/classes` — class CRUD
  - `GET /api/user/societies/{id}/sports/{id}/attended-classes` — user history
  - `GET /api/user/societies/{id}/sports/{id}/upcoming-classes` — user schedule
  - `GET /api/user/societies/{id}/sports/{id}/attendance-summary` — stats
- **Frontend:** ClassManagementModal (admin) + AttendanceRoster (coach) components

### To test locally:
1. Run backend + frontend (steps 5 above)
2. Navigate to `/admin` → select a sport → "Classes" tab
3. Create a class (day of week, start/end time, max students, coach)
4. Mark attendance for that class
5. View user's attended-classes history

**Status:** ✅ Production-ready. Backend running, all endpoints compiled, frontend components built.

---

## 11. Troubleshooting

### "cannot find symbol" errors during compile
→ **Check Java version.** Must be 17.x. If on 21:
```bash
java -version   # shows openjdk 21.x?
brew uninstall openjdk@21
brew install openjdk@17
sudo ln -sfn $(brew --prefix)/opt/openjdk@17/libexec/openjdk.jdk \
  /Library/Java/JavaVirtualMachines/openjdk-17.jdk
```

### Backend won't connect to DB
→ **Check PostgreSQL is running:**
```bash
brew services start postgresql@15
psql -U $(whoami) -d gullygram -c "SELECT 1;"   # should return 1
```

### Frontend doesn't proxy /api calls
→ **Check vite.config.ts** — should have:
```typescript
server: { proxy: { '/api': 'http://localhost:8080' } }
```

### "No such host: gullygram-hl38.onrender.com" (production unavailable)
→ Normal if Render is asleep (free tier). Wake it by visiting `gullygram.vercel.app`.

---

## 12. Key files you'll edit often

| File | Purpose |
|---|---|
| `src/main/resources/application.yml` | Backend config (logging, security, DB) |
| `src/main/java/com/gullygram/backend/` | Java services, controllers, entities |
| `frontend/src/pages/`, `frontend/src/components/` | React UI |
| `pom.xml` | Maven build config (dependencies, Java version) |
| `.env.local`, `frontend/.env.*` | Secrets (keep private, don't commit) |
| `.github/workflows/` | CI/CD (runs on push to main/dev) |

---

## Summary: Ready to develop! 🚀

```bash
# One-liner to start local dev:
(cd ~/Gullygram && set -a && source .env.local && set +a && ./mvnw spring-boot:run) &
(cd ~/Gullygram/frontend && npm run dev) &
# → Backend on :8080, Frontend on :3000
```

Next: Read `HANDOFF.md` for current status, `DEV_WORKFLOW.md` for commit/branch flow.

**Questions?** Check `git log` for recent commits, or search `README.md` in each subdirectory.
