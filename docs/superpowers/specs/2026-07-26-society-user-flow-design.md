# Society User Flow (Phase 1) — Design

**Date:** 2026-07-26
**Repos:** `gullygram` (backend), `gullygram-frontend` (frontend)
**Status:** Approved

## Goal

A USER selects a society and sees its coaches and supported sports. Per sport
they can Request a Demo or Enroll, selecting members from a saved "My Family"
list that is auto-categorized by age (INFANT / CHILD / ADULT). The screen also
shows a recent-activity log. Enroll/demo button state is derived per sport.

## Scope

**Phase 1 (this spec):** society select, coaches list, sports list (derived
from coaches), demo/enroll with My Family members, activity log, button-state
logic.

**Deferred to later phases (shown in mockup, no backing data yet):** coach
rating / review count / years-experience / photo / chat, sport "N classes",
active-players stat, bookings nav, and the rich social feed with images and
reactions. Recent Activity is a real activity log now, upgraded to the social
feed later.

## Decisions (agreed)

- **Coach↔Society:** many-to-many, set by the admin from the Coach form.
  Sports supported in a society = distinct sport names across its assigned
  coaches.
- **Age bands are config-driven** (change frequently): two thresholds in
  `application.yml`. Category is computed live from age on every read, never
  stored — changing thresholds reflects everywhere instantly.
  - `app.age-bands.child-min-age: 10` → age < 10 → INFANT
  - `app.age-bands.adult-min-age: 18` → 10..17 → CHILD, 18+ → ADULT
- **My Family:** persistent per-user member list (name, age). Selected during
  demo/enroll. Age stored as entered (DOB-based aging is a future refinement).
- **Request:** targets a sport within a society; no coach chosen; status
  PENDING (approval UI is a future phase).
- **Button state per sport:** any ENROLL request → both buttons hidden, show
  "Enrolled"; else any pending DEMO → Demo disabled ("Demo Requested"), Enroll
  clickable; else both active.
- **Recent Activity:** real per-society activity log, one row auto-written per
  demo/enroll event.
- Legacy Academy / MySociety flow is untouched; this is a new screen in the
  new roles world.

## Data model (new tables)

- **`coach_societies`** — (coach_profile_id, society_id) join, many-to-many.
- **`family_members`** — (id, user_id, name, age INT, created_at).
- **`enrollment_requests`** — (id, user_id, society_id, sport_name,
  type `DEMO|ENROLL`, status `PENDING`, created_at).
- **`enrollment_request_members`** — (id, request_id, name, age, category)
  snapshot rows, so a request is stable if the family member later changes.
- **`society_activity`** — (id, society_id, user_id, message, created_at).

## API

USER-authenticated (`/api/**`).

Societies (read-only):
- `GET /api/societies` — list active societies.
- `GET /api/societies/{id}` — header detail.
- `GET /api/societies/{id}/coaches` — assigned coaches (name, sports[]).
- `GET /api/societies/{id}/sports` — each `{ sportName, coachCount, userState }`
  where `userState = NONE | DEMO_REQUESTED | ENROLLED`.
- `GET /api/societies/{id}/activity` — paged activity log.

My Family:
- `GET /api/me/family` — list (name, age, category).
- `POST /api/me/family` — `{ name, age }`.
- `PUT /api/me/family/{id}` — edit.
- `DELETE /api/me/family/{id}` — remove.

Demo / Enroll:
- `POST /api/societies/{id}/requests` — `{ sportName, type, memberIds: [] }`.
  Validates member ownership, snapshots members, creates PENDING request,
  writes one activity row.

Admin:
- Coach create/edit gains `societyIds: []` to set assignments; Coach form gets
  a societies multi-select.

`userState` computed server-side: any ENROLL → ENROLLED; else pending DEMO →
DEMO_REQUESTED; else NONE.

## Frontend

New USER screens (legacy `MySociety.tsx` / `/my-society/:id` untouched):

- **`SelectSociety`** (`/societies`) — society list; last-selected id in
  localStorage so a returning user lands on their society.
- **`SocietyHome`** (`/society/:id`) — header (banner, name + switcher,
  location); Coaches card; Sports card with `userState`-driven Demo/Enroll;
  My Family card; Recent Activity card.
- **`MemberPicker` modal** — select family members (or add inline) then submit;
  on success the sport's `userState` + activity refresh.

Services: `societyUserService` + `familyService`, TanStack Query for reads,
invalidating sports + activity after a request. Screens live under
`ProtectedRoute`; USER root lands on `/societies` or the remembered society.

## Error handling

- Invalid/absent age → 400.
- Duplicate ENROLL → 409 "Already enrolled"; duplicate pending DEMO → 409
  "Demo already requested".
- Member IDs not owned by caller → 403.
- Society with no coaches → empty sports list, UI "No sports offered yet."
- Deleting a family member snapshotted in a past request is allowed; the
  request keeps its snapshot.

## Verification (no automated tests, per user preference)

- Backend `mvnw compile`; migrations apply on restart.
- Frontend `type-check` clean; production `build` succeeds.
- Manual E2E: admin assigns coach to society → user selects society → sees
  coach + sport → adds members (ages 8/3/32 → CHILD/INFANT/ADULT) → requests
  demo (Demo→"Demo Requested", Enroll stays) → enrolls (both → "Enrolled") →
  activity log shows both events.
