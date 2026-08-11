# Circle Challenges — Implementation Plan

> A generic challenge system: a circle/club owner defines a challenge, posts it to
> the circle, members compete on a leaderboard over a period (bi-weekly / monthly /
> custom), and the top 3 are surfaced as winners with an owner-defined reward.
>
> **Architecture is metric-generic; v1 ships the Distance metric only.** Attendance /
> Streak / Pace are wired as enum values for later (the ranking lanes already exist).

## Context

`LeaderboardService` already ranks circle members on Distance / Pace / Attendance /
Streak for a week window, using
`HuddleParticipantRepository.findByCircleAndHuddleEndedBetween(circleId, from, to)`.
A challenge is therefore **(metric + period + reward)** over that same ranking engine,
just run over the challenge's window instead of "this week." No new data capture.

Decisions locked: metric = **Distance (km)** for v1; **owner sets each period + reward
text**; **auto top-3 winners**; reward fulfillment is **manual** (descriptive).

---

## Data model — migration `V44__create_circle_challenges.sql`

```sql
CREATE TABLE circle_challenges (
  id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  circle_id        UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
  title            VARCHAR(100) NOT NULL,
  description      TEXT,
  metric           VARCHAR(20) NOT NULL DEFAULT 'DISTANCE', -- DISTANCE (v1); ATTENDANCE/STREAK/PACE later
  goal_value       NUMERIC(9,2),        -- optional personal target → progress bar
  collective_goal  NUMERIC(11,2),       -- optional club total → club bar
  start_date       DATE NOT NULL,
  end_date         DATE NOT NULL,
  reward           VARCHAR(280),        -- e.g. "Top 3 → free month + medal"
  status           VARCHAR(12) NOT NULL DEFAULT 'ACTIVE',   -- ACTIVE | CLOSED
  created_by       UUID NOT NULL REFERENCES users(id),
  created_at       TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX idx_circle_challenges_circle_status ON circle_challenges (circle_id, status);
```

## Backend

**Entity** `CircleChallenge` (+ enums `Metric`, `Status`) — existing Lombok style.

**Repository** `CircleChallengeRepository`
- `findFirstByCircleIdAndStatusOrderByStartDateDesc(UUID, Status)` — the active one
- `findByCircleIdOrderByStartDateDesc(UUID)` — list incl. past

**Service** `ChallengeService`
- `createChallenge(caller, circleId, req)` — gate to circle **OWNER/ADMIN**; validate
  dates + `goalValue >= 0`. Save. Then **post to the circle**: reuse
  `circleService.broadcastToMembers(...)` to announce ("New challenge: <title> — <reward>")
  so it pushes + lands in the circle's announcements.
- `getActiveChallenge(circleId, caller)` → `ChallengeResponse` (or null) — compute
  standings for the challenge window:
  - `from = startDate.atStartOfDay()`, `to = endDate.plusDays(1).atStartOfDay()`
  - `metricValueByUser` via the metric:
    - **DISTANCE** → Σ `runDistanceKm` per user from
      `findByCircleAndHuddleEndedBetween` (same as the distance lane)
    - (future metrics map to the other leaderboard lanes)
  - response: ranked `standings[] {rank, alias, realName, value}`, **top 3 flagged as
    winners**, caller's `myValue/myRank`, `goalValue`+`myPct`, `collectiveGoal`+`clubPct`
    (when set), `reward`, `daysLeft`, `status`.
- `listChallenges(circleId)` — active + past (closed standings recompute fine; window ended).
- `closeChallenge(caller, challengeId)` — owner/admin; `status = CLOSED`.

**Controller** (circle-scoped, mirrors SkillController)
- `POST   /api/circles/{id}/challenges`            (owner/admin) create + auto-broadcast
- `GET    /api/circles/{id}/challenges/active`      active + standings + my progress
- `GET    /api/circles/{id}/challenges`             list (incl. past + winners)
- `PATCH  /api/circles/{id}/challenges/{cid}/close` (owner/admin)

**DTOs**: `CreateChallengeRequest` (title, description, metric, goalValue?,
collectiveGoal?, startDate, endDate, reward); `ChallengeResponse` (+ nested `Standing`).

## Frontend

- `types/challenge.ts`, `services/challengeService.ts`.
- **`ChallengeCard`** on `CircleDetails` (the club page): title + reward, optional
  **progress bars** (you / club) when a goal is set, **days left**, **top-3 standings
  with 🥇🥈🥉**, and a **"Log your run"** CTA (opens existing `LogRunModal`).
- **Create-challenge form** (owner/admin) in `CircleDetails`: title, description,
  metric (Distance selected; others shown "coming soon"), **period presets**
  (This fortnight / This month / Custom), optional personal + club goal, reward text.
- **Past challenges** list with frozen top-3 winners.

## Reuse (no new capture / aggregation)
`HuddleParticipant.runDistanceKm` · `findByCircleAndHuddleEndedBetween` ·
`LeaderboardService` ranking pattern · `circleService.broadcastToMembers` (posting) ·
`LogRunModal` (logging) · circle `OWNER/ADMIN` gate.

## Build order
1. V44 + `CircleChallenge` entity (+enums) + repository.
2. `ChallengeService` (create + auto-broadcast, getActive standings, list, close) + DTOs + endpoints.
3. `ChallengeServiceTest` — create gate; distance ranking + top-3; goal % + clamp; close.
4. Frontend types + service + `ChallengeCard` + create form + past list, wired into `CircleDetails`.
5. Verify: boot, seed circle + logged runs, assert standings/winners math; browser-check
   card + create + broadcast appears in the circle.

## Phase 2 (not v1)
- Auto-recurring bi-weekly/monthly periods (scheduler opens/closes + snapshots winners).
- Enable Attendance / Streak / Pace metrics (enum already present).
- Rich rewards: in-app badge or free paid-circle month for winners.
- "Goal reached / 3 days left" push nudges.
