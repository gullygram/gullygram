# Saved Routes + Auto-Credit — Implementation Plan

> A circle owner saves named routes (with a map path + distance). Attach a route
> to a session (or a recurring schedule); when the session **completes**, every
> **QR-checked-in** attendee is **auto-credited the route distance** — no
> self-report. Coach-defined distance + QR attendance = inherently verified.

## Why
Group-run distance becomes trustworthy and effortless: no typing, no Strava
paste, no pace-flagging needed. It's the "verified runs" path for the challenge
leaderboard. Solo runs keep the self-log + pace-flag path.

Decisions locked: **credit on session completion**; **route library WITH a map
polyline**. Map lib already present: `react-leaflet` + `leaflet`.

---

## Data — migration `V46__create_routes.sql`
```sql
CREATE TABLE routes (
  id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  circle_id   UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
  name        VARCHAR(100) NOT NULL,
  distance_km NUMERIC(6,2) NOT NULL,
  path        TEXT,                 -- JSON array of [lat,lon] points (the polyline)
  start_lat   DOUBLE PRECISION,
  start_lon   DOUBLE PRECISION,
  created_by  UUID NOT NULL REFERENCES users(id),
  created_at  TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX idx_routes_circle ON routes (circle_id);

ALTER TABLE huddle        ADD COLUMN IF NOT EXISTS route_id UUID REFERENCES routes(id);
ALTER TABLE huddle_series ADD COLUMN IF NOT EXISTS route_id UUID REFERENCES routes(id);

-- de-dupe guard so completion-credit runs once per participant
ALTER TABLE huddle_participant ADD COLUMN IF NOT EXISTS route_credited BOOLEAN NOT NULL DEFAULT FALSE;
```

## Backend
- **Entity/repo**: `Route` (+ `RouteRepository.findByCircleId`). Add nullable
  `route` to `Huddle` and `HuddleSeries`; add `routeCredited` to `HuddleParticipant`.
- **RouteService**: `createRoute(owner/admin, circleId, name, path[], distanceKm?)`
  — if `distanceKm` omitted, compute it from `path` via haversine. `listRoutes(circleId)`.
- **Attach**: `routeId` added to `CreateHuddleRequest` + `CreateSeriesRequest`;
  `HuddleSeriesService.materialize` copies the series' `route` onto each generated huddle.
- **Auto-credit hook** — in the completion path (`HuddleService.completeHuddle` and
  the `HuddleExpiryScheduler` sweep that flips OPEN→COMPLETED). For a completed
  huddle with a route, for each participant `checkedIn && !routeCredited`:
  - `runDistanceKm = route.distanceKm`, `runSource = "ROUTE_VERIFIED"`, `routeCredited = true`
    → flows into the existing distance **leaderboard**.
  - if the circle has an **active challenge**, insert a `ChallengeRunLog`
    (`source = "ROUTE"`, `flagged = false`) → counts in the **challenge** as verified.
  Idempotent via `routeCredited`.
- **Endpoints**: `POST/GET /api/circles/{id}/routes`.

## Frontend (react-leaflet)
- **Route editor** (owner): a Leaflet map where the owner **taps to drop points**
  → renders a live `<Polyline>` and **auto-computes distance** (haversine) shown
  live; "undo last point" + manual distance override. Optional **GPX import**
  (parse track → points → distance). Save to the library.
- **Route library** in the circle (owner): list saved routes (name · distance ·
  mini-map), edit/delete.
- **Route picker** in the single-huddle modal *and* the Auto-schedule modal →
  attach a saved route (its distance rides along).
- **Session view**: show the route name + distance + the `<Polyline>` on a map,
  and "auto-credited on check-in" note; checked-in attendees need not log.

## Reuse
`react-leaflet` (already used in HuddleMap) · QR check-in (`checkedIn`) ·
`ChallengeRunLog` (challenge sink) · `huddle_participant.runDistanceKm` +
`LeaderboardService` (leaderboard sink) · `HuddleExpiryScheduler` (completion).

## Build order
1. V46 + `Route` entity/repo + `huddle`/`series` `route_id` + `route_credited`.
2. `RouteService` (create w/ haversine distance, list) + endpoints + attach `routeId` on huddle/series create + series materialize copies route.
3. Completion auto-credit hook (leaderboard + challenge sinks, idempotent) + tests.
4. Frontend: route editor (tap-to-draw + GPX import), library, pickers, session polyline display.
5. Verify: boot; create a route; schedule a session with it; check members in; complete the session (or run the expiry sweep); assert each attendee credited the route distance in both the leaderboard and the active challenge; browser-check the map + credit.

## Phase 2
Drag-to-edit points, elevation/segments, route distance from GPS auto-track,
"route of the week" discovery.
