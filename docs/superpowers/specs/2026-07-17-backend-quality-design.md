# Backend Code Structure & Quality — Design

**Date:** 2026-07-17
**Scope:** Backend only (`src/main/java`, `pom.xml`, backend CI). Frontend, mobile and infra are out of scope.
**Status:** Approved design, pending implementation plan.

---

## 1. Context

The backend is Spring Boot 3.2.5 / Java 21, ~259 Java files, deployed to Render and
live on the App Store. It is organised package-by-layer:

| Layer | Files |
|---|---|
| `controller` | 31 (167 REST endpoints) |
| `service` | 42 |
| `repository` | 41 |
| `entity` | 43 |
| `dto/request` + `dto/response` | 40 + 32 |
| `scheduler` | 6 |

**What is already good** — and is therefore not being changed:

- Request/response DTOs are separate; entities do not leak to the wire.
- A uniform `ApiResponse<T>` envelope across all controllers.
- `GlobalExceptionHandler` plus typed exceptions (`BadRequest`, `ResourceNotFound`, `Unauthorized`).
- `@ManyToOne(fetch = LAZY)` used consistently.
- 50 backend test files already exist.

**What is measurably weak:**

| Problem | Evidence |
|---|---|
| No automated quality gates at all | `pom.xml` has no Spotless, Checkstyle, SpotBugs, JaCoCo, ArchUnit |
| CI does not gate on tests | `ci.yml` (PR→main) runs only `./mvnw clean compile` |
| Lint step silently passes | `ci-cd.yml` runs `npm run lint --if-present`; no `lint` script exists |
| Two overlapping workflows | `ci.yml` and `ci-cd.yml` both trigger on PR→main |
| Tests do not exercise migrations | `src/test/resources/application-test.yml` uses H2 + `ddl-auto: create-drop` |
| God classes | `HuddleService` 1132 LOC, `CircleService` 633, `AuthService` 593 |
| Secrets defaulted in config | `application.yml:53` → `${RAZORPAY_KEY_SECRET:hsmE8ob42En5qW0WGmMbyH3t}` |

The H2 `create-drop` setup is the root cause of a real, already-observed defect: the
schema under test is generated from entities, so Flyway never runs and migration bugs
are invisible. A bootstrap bug in `DatabaseMigrationConfig` (V1..V24 marked applied on
an empty database) reached `main` precisely because no test could see it.

## 2. Goals

1. Raise baseline code quality via **automation**, not convention or discipline.
2. Improve structure so features can be added without reading unrelated code.
3. Keep every step small, independently shippable, and reversible.
4. Never let a step depend on verification we do not have.

## 3. Non-goals (YAGNI)

Explicitly excluded. Revisit only when a concrete need appears:

- Multi-module Maven (`api`/`domain`/`infra`) — ArchUnit gives ~80% of the enforcement
  at ~5% of the cost. Reconsider once feature seams exist.
- Hexagonal architecture, CQRS, event sourcing.
- Rewriting the Haversine proximity queries or adopting PostGIS spatial types.
- The in-memory feed scoring/pagination in `FeedService`.
- The single-instance STOMP `SimpleBroker`.
- Any frontend, Capacitor, or infrastructure change.

## 4. Constraint: no test investment in this cycle

The owner has deferred test work: *"I don't want test case overhead now. later we will
include test case."*

This constraint drives the phase ordering and is the single most important thing in
this document.

**Consequence.** Work splits cleanly by how it is verified:

| Verified by | Safe without tests? | Work |
|---|---|---|
| Compiler | Yes | package moves, config binding, static analysis, formatting |
| Tests | **No** | splitting god classes, changing control flow |

Formatting, static analysis, config hygiene and **package moves** are all
compiler-verified: if they are wrong, the build fails. They proceed now.

Splitting `HuddleService` is a *behavioural* change. The compiler cannot tell whether
extracted methods preserve semantics — only tests can, and the current tests do not
even execute migrations. **Therefore god-class decomposition is deferred to Phase 7,
behind the test work**, despite being the largest maintainability win.

Existing tests are not removed and continue to run in CI. Keeping a suite that already
exists green is not "test overhead"; it is free signal.

## 5. Approach

Chosen: **quality gates first, structure follows** (strangler).

Rejected alternatives:

- *Big-bang package-by-feature.* A ~259-file diff on a live app, verified by tests that
  do not test migrations. Conflicts with every in-flight branch; too large to bisect.
- *Multi-module Maven now.* Strongest boundaries, heaviest daily cost; premature for a
  solo maintainer with no feature seams yet.

## 6. Phases

Each phase is one PR, independently shippable and revertible.

### Phase 0 — Baseline
Run the full suite in Docker (host JDK is 25; the build requires 21). Record pass/fail.
No fixes, no new tests — information only.

- **Acceptance:** a written record of which of the 50 test files pass today.
- **Risk:** none.
- **Note:** if the suite is red, Phase 1 must land tests as *non-blocking* (report-only)
  rather than gate on a red suite. Decide when the result is known.

### Phase 1 — Make CI tell the truth
Collapse `ci.yml` and `ci-cd.yml` into one workflow. The PR gate runs compile + tests.
Delete the `--if-present` lint step that always passes. Reconcile branch naming
(`RESUME_ON_NEW_MAC` says staging = `dev`; `ci-cd.yml` says `staging`).

- **Acceptance:** exactly one workflow on PR→main; a deliberately failing test fails the PR.
- **Risk:** low. May reveal a pre-existing red suite (see Phase 0).

### Phase 2 — Formatting & style
Spotless with google-java-format, plus Checkstyle for what a formatter cannot fix.
Bind `spotless:check` to the build.

- One isolated, mechanical reformat commit — no logic changes.
- Add `.git-blame-ignore-revs` with that commit SHA so `git blame` stays usable.
- **Acceptance:** `./mvnw spotless:check` passes; badly formatted code fails the PR.
- **Risk:** none to runtime. Large diff; land when no branch is in flight.

### Phase 3 — Config & secrets hygiene
Remove fallback defaults for secrets in `application.yml` so a missing env var fails
fast at startup instead of silently using a committed test key.

- `${RAZORPAY_KEY_SECRET}` and `${RAZORPAY_KEY_ID}` — no defaults.
- `${JWT_SECRET}` — no default.
- Replace scattered `@Value` with typed `@ConfigurationProperties`.
- **Acceptance:** app fails at startup with a clear message when a required secret is
  absent; local Docker still boots (compose supplies values).
- **Risk:** medium — a missing prod env var turns a silent fallback into a hard failure.
  Verify Render's env before merging. That is the point, but it must be checked first.
- **Note:** the committed Razorpay test secret must be rotated separately; removing the
  default does not un-publish it from git history.

### Phase 4 — Static analysis
Error Prone + NullAway on the compiler; SpotBugs optional.

- Introduce at a warning threshold first, ratchet to error once the backlog is cleared.
- **Acceptance:** build fails on new high-severity findings.
- **Risk:** low. Expect an initial backlog; do not fix it all in this PR.

### Phase 5 — Architecture rules (ArchUnit)
Encode the layering the code already follows, so it cannot silently erode:

- Controllers must not depend on repositories.
- Entities must not appear in controller signatures.
- `service` must not depend on `controller`.
- Naming: `*Controller`, `*Service`, `*Repository` live in their packages.

ArchUnit rules run as JUnit tests. This is *not* the deferred test work: they assert
structure, not behaviour, and are written once rather than per feature.

- **Acceptance:** rules pass on current code; a deliberate violation fails the build.
- **Risk:** low. Existing violations are either fixed or explicitly grandfathered with
  a comment naming the reason.

### Phase 6 — Package slicing (compiler-verified)
Move from package-by-layer to `com.gullygram.backend.<feature>.{web,domain,data}`,
with `shared/` for cross-cutting concerns. Candidate seams, from the existing model:
`academy` (Academy, AcademyStaff, Program, StudentSkill*, GuardianInvite, Facility*),
`circle`, `huddle`, `social` (Post, Comment, Relationship, Feed), `karma`, `payment`,
`messaging`, `notification`, `auth`.

Rules:
- One feature per PR. Never a big-bang move.
- Base package unchanged, so Spring component/entity scanning is unaffected.
- Phase 5 ArchUnit rules extended to forbid cross-feature imports as each lands.

- **Acceptance:** app boots; endpoints unchanged; ArchUnit passes.
- **Risk:** low-medium. Compiler catches broken imports. The real risk is runtime
  reflection/scanning, mitigated by keeping the base package fixed and smoke-testing
  `/api/health` plus one endpoint per moved feature.

### Phase 7 — DEFERRED until tests exist
Blocked on the owner's future test work. In order:

1. Testcontainers Postgres replacing H2, so Flyway migrations actually execute.
2. A migration test: empty DB → all migrations apply → schema matches entities.
   (This is the test that would have caught the V1..V24 bug.)
3. Convert some of the 19 `@SpringBootTest` to `@DataJpaTest` / `@WebMvcTest` slices.
4. JaCoCo with a *ratchet* — baseline at the then-current number, forbid regression.
   Not an arbitrary 80%, which produces assertion-free tests.
5. **Then** decompose god classes behind characterization tests:
   `HuddleService` (1132 → lifecycle / participants / series / check-in / queries),
   then `CircleService` (633), `AuthService` (593).

### Phase 8 — Optional
springdoc/OpenAPI over the 167 endpoints; generated docs replace the hand-maintained
Postman collections.

## 7. Sequencing rationale

```
0 baseline ──▶ 1 CI truth ──▶ 2 format ──▶ 3 config ──▶ 4 static ──▶ 5 archunit ──▶ 6 slice
                                                                                      │
                                                    (owner adds tests) ───────────────┘
                                                                │
                                                                ▼
                                                  7 testcontainers ──▶ god-class split
```

Gates before cleanup: a gate added after a cleanup cannot prove the cleanup was safe.
Structure before behaviour: package moves are compiler-verified; splitting services is not.

## 8. Success criteria

- A formatting or style violation cannot reach `main`.
- A failing test cannot silently pass CI.
- A missing production secret fails loudly at startup rather than defaulting.
- A controller cannot import a repository without the build failing.
- Adding a feature touches one feature package, not five layer packages.
- Every change above is enforced by a machine, not by remembering.

## 9. Open questions

1. **Phase 0 result** — do the 50 test files currently pass? Gates Phase 1's decision on
   blocking vs report-only.
2. **Render env vars** — are `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` / `JWT_SECRET` all
   set in Render today? Must be confirmed before Phase 3 removes their defaults.
3. **Branch naming** — is staging `dev` or `staging`? The guide and `ci-cd.yml` disagree.
4. **Formatter choice** — google-java-format (opinionated, zero config) vs palantir
   (slightly roomier). Default: google-java-format.
