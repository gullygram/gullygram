# Role-Based Login/Signup — Design

**Date:** 2026-07-22
**Repos:** `gullygram` (backend), `gullygram-frontend` (frontend)
**Status:** Approved

## Goal

Add a global role system — `USER`, `COACH`, `ADMIN` — to GullyGram. Role is chosen
at signup (User/Coach only), carried in the JWT, enforced on the backend, and
drives which experience the frontend shows after login. Role-specific features
come later; this phase delivers the plumbing plus skeleton dashboards.

## Decisions (agreed)

- **Extend GullyGram**, not a new project.
- **Approach A:** single `role` column on `users`. No RBAC tables. `AccountType`
  (INDIVIDUAL/COMPANY) and `AcademyStaff.StaffRole` (academy-scoped) remain
  untouched and orthogonal.
- **Role at signup:** signup offers User/Coach. Admins are never self-signup —
  seeded or promoted by an existing admin.
- **Coach is instant:** no approval gate; admins can verify/suspend later.
- **Role picker before auth:** a "Join as" step ahead of all signup methods
  (email, Google, phone OTP) carries the choice into each auth request.
- **Post-login:** Users keep the current app; Coach and Admin get new skeleton
  shells (`/coach`, `/admin`) with role-aware routing wired end-to-end.
- **JWT carries role:** role changes take effect on next login/token refresh —
  accepted trade-off.

## Backend

### Data model

- Flyway `V56__user_roles.sql`:
  `ALTER TABLE users ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER';`
- `User` gains `Role { USER, COACH, ADMIN }` enum + `@Enumerated(STRING)` field,
  default `USER` (matches existing enum style on the entity).
- Admin seed migration following the `V54__seed_app_review_account.sql` pattern.

### JWT

- `JwtUtil.generateToken(userId)` → `generateToken(userId, role)`; adds a `role`
  claim.
- `JwtAuthenticationFilter` reads the claim and grants authority `ROLE_<role>`.
  Tokens without the claim (issued pre-deploy) default to `ROLE_USER` — no
  forced logouts.

### API changes

- `SignupRequest`, Firebase phone signup, and Google auth requests accept
  optional `role` restricted to `USER | COACH`; `ADMIN` → 400. Omitted → `USER`.
- `AuthResponse` and `/me` response include `role`.

### Enforcement

- `@EnableMethodSecurity` on config.
- Matchers before `anyRequest().authenticated()`:
  - `/api/admin/**` → `hasRole("ADMIN")` (existing `/api/admin/seed/**`
    permitAll stays ordered first, with a comment, matching the existing
    `/api/circles` ordering style).
  - `/api/coach/**` → `hasAnyRole("COACH","ADMIN")`.
- Existing endpoints stay role-agnostic for now.

### New controllers (skeletons)

- `AdminController` (`/api/admin`):
  - `GET /users` — paged list, optional role filter.
  - `PATCH /users/{id}/role` — promote/demote USER↔COACH, grant ADMIN.
  - `PATCH /users/{id}/status` — suspend/activate via existing `UserStatus`.
  - Guard: an admin cannot demote or suspend themselves.
- `CoachController` (`/api/coach`):
  - `GET /overview` — stub payload for the coach shell.

## Frontend

### Signup flow

- "Join as" step (two cards: User / Coach; no Admin) ahead of signup; choice
  stored in `onboardingStore` and sent as `role` by email, Google, and phone-OTP
  signup calls. Login flows unchanged.

### State

- `authStore` gains `role: 'USER' | 'COACH' | 'ADMIN' | null`; set from
  `AuthResponse`, refreshed from `/me` on session restore (pre-existing
  sessions resolve to `USER`).

### Routing

- New `RoleRoute` wrapper (alongside `ProtectedRoute`):
  `<RoleRoute allow={['ADMIN']}>`. Wrong role → redirect to that role's home.
- The existing post-auth landing function in `App.tsx` becomes role-aware:
  USER → current behavior; COACH → `/coach`; ADMIN → `/admin`.

### Shells

- `/coach` — `CoachShell`: brand-styled nav placeholders (Overview, My
  Students, Sessions, Profile), working logout, calls `GET /api/coach/overview`.
- `/admin` — `AdminShell`: nav placeholders (Overview, Users, Reports) plus a
  **working Users page** (list, filter by role, promote/demote, suspend) using
  the AdminController endpoints.

## Error handling

- `role=ADMIN` at signup → 400 with clear message.
- Insufficient role on an endpoint → 403 JSON via existing exception handling;
  `RoleRoute` prevents users normally reaching it.
- Suspended account login → existing `UserStatus` handling, unchanged.
- Legacy JWT without role claim → `USER`, never an error.

## Testing

Backend (existing test conventions):

- Signup default USER; signup as COACH; signup ADMIN rejected (400).
- JWT round-trip carries role; legacy token defaults to USER.
- `/api/admin/**` → 403 for USER/COACH, 200 for ADMIN.
- `/api/coach/**` → 403 for USER, 200 for COACH and ADMIN.
- Promote/demote flow; self-demotion/self-suspension guard.

Frontend:

- `npm run type-check` clean.
- Manual E2E: signup each role → correct shell; admin promotes a user →
  re-login → coach shell.