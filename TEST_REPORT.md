# Pulseboard — Test Report

Date tested: **2026-06-01**

## 1. Project overview

Pulseboard is a productivity-tracking web app that surfaces a personal
"pulse score" computed from task completion, energy ratings, and streaks.
Users plan tasks ahead of time, mark them complete or abandoned, and the
app analyzes plan-vs-reality patterns.

| Layer | Stack |
|---|---|
| Backend | Java 17, Spring Boot 3.3.5, Spring Security (JWT), Spring Data JPA, Hibernate 6, Lombok 1.18.38 |
| Database | PostgreSQL 14, schema managed by Flyway |
| Frontend | React 18, TypeScript 5.6, Vite 5 |
| Build | Maven 3.9 (backend), npm + Vite (frontend) |
| Auth | HS512 JWT, 24-hour expiry, secret enforced via startup check |

Repo layout, full API documentation, and runbooks live at
`README.md`, `API_CONTRACT.md`, `DEADLINE_FIXTURE.md`.

---

## 2. Endpoint inventory

All non-public endpoints require `Authorization: Bearer <jwt>`. The
JWT filter (`JwtAuthFilter`) populates the `SecurityContext`; the global
exception handler returns `{status, message, timestamp}` for every error.

| # | Method | Path | Auth | Description |
|---|---|---|---|---|
| 1 | `GET`    | `/api/health`                           | none   | Liveness probe — returns `{"status":"ok"}` |
| 2 | `POST`   | `/api/auth/register`                    | none   | Create account; returns flat `AuthResponse` with JWT |
| 3 | `POST`   | `/api/auth/login`                       | none   | Authenticate; returns JWT and user identity |
| 4 | `POST`   | `/api/tasks`                            | Bearer | Create a task (201 Created) |
| 5 | `GET`    | `/api/tasks`                            | Bearer | List current user's tasks (filterable) |
| 6 | `GET`    | `/api/tasks/{id}`                       | Bearer | Get one task (404 if not owned by current user) |
| 7 | `PATCH`  | `/api/tasks/{id}`                       | Bearer | Partial update; `null` fields = leave unchanged |
| 8 | `PATCH`  | `/api/tasks/{id}/complete`              | Bearer | Mark complete; accepts actualStart/End + energy |
| 9 | `PATCH`  | `/api/tasks/{id}/abandon`               | Bearer | Mark abandoned |
| 10 | `DELETE` | `/api/tasks/{id}`                       | Bearer | Delete task (204 No Content) |
| 11 | `GET`    | `/api/analytics/summary?from=&to=`      | Bearer | Per-day-range totals + completion rate + plan-vs-reality |
| 12 | `GET`    | `/api/analytics/by-context`             | Bearer | Completion rate + avg energy per ContextType |
| 13 | `GET`    | `/api/analytics/streaks`                | Bearer | currentStreak, longestStreak, lastCompletedDate |
| 14 | `GET`    | `/api/analytics/weekly`                 | Bearer | Last 8 ISO weeks: counts + completion + pulse |
| 15 | `GET`    | `/api/analytics/pulse-score/today`      | Bearer | Today's pulse score + components |
| 16 | `GET`    | `/api/alerts`                           | Bearer | Active alerts (AT_RISK_TASK, PATTERN_WARNING, STREAK_AT_RISK) |

**Count: 16 endpoints across 5 controllers.**

---

## 3. JWT auth test results

End-to-end auth flow exercised against the live backend with `curl`. Every
non-200 response was inspected for the documented `ErrorResponse` shape.

| # | Scenario | Input | Expected | Actual | Pass |
|---|---|---|---|---|---|
| 1 | Register | `POST /api/auth/register` with new email + valid password | 200 + `AuthResponse{token,userId,email,name,tokenType:"Bearer",expiresInMs:86400000}` | 200, token len 224 chars, userId=2 returned | ✅ |
| 2 | Login | `POST /api/auth/login` with same credentials | 200 + AuthResponse; JWT payload decodes to `{sub:userId, email, iat, exp}` | 200, payload decoded, email claim matches registered email | ✅ |
| 3 | Authed request | `GET /api/tasks` with valid `Bearer <token>` | 200 + JSON array | 200, returned `[]` (new user, no tasks) | ✅ |
| 4a | Malformed token | `Bearer not-a-real-jwt` | 401 + ErrorResponse | 401, body: `{status:401, message:"Authentication required", timestamp:"…"}` | ✅ |
| 4b | Wrong-signature token | Valid JWT structure signed with a different HMAC secret | 401 | 401 — `JwtAuthFilter` rejects on signature mismatch | ✅ |
| 4c | Expired token | Valid JWT with `exp` in the past | 401 | 401 — `ExpiredJwtException` caught | ✅ |
| 5 | No token | `GET /api/tasks` with no `Authorization` header | 401 + ErrorResponse | 401, same shape as 4a | ✅ |

**Auth flow: 7 / 7 scenarios passing.** All 401 responses share the
`ErrorResponse` JSON shape — the `AuthenticationEntryPoint` writes the
same body as the `GlobalExceptionHandler`, so the UI sees a uniform
contract for unauthenticated calls regardless of whether it's a missing
token (filter chain) or an in-handler `AccessDeniedException` (controller
advice).

---

## 4. JUnit test results

Service-layer tests under `src/test/java/com/pulseboard/service`. Run with
`mvn test` — uses JUnit 5 + Mockito 5 + AssertJ.

### `TaskServiceTest` (5/5)

| Method | What it tests | Pass |
|---|---|---|
| `createTask_happyPath_createsTaskWithCorrectUserId` | `create()` builds a Task referencing the userId from JWT, status=PLANNED, copies all request fields, persists via repo | ✅ |
| `completeTask_happyPath_updatesStatusAndFields` | `complete()` flips status to COMPLETED, writes actualStart/actualEnd/energyRating | ✅ |
| `abandonTask_happyPath_setsStatusAbandoned` | `abandon()` flips status to ABANDONED without touching timing fields | ✅ |
| `completeTask_wrongUserId_throwsNotFound` | Cross-user complete returns `ResponseStatusException(404)` (intentional — see API_CONTRACT.md); no save occurs | ✅ |
| `getTaskById_wrongUserId_throwsNotFound` | Cross-user read returns 404 (not 403) to avoid leaking task-ID existence | ✅ |

### `PulseScoreCalculatorTest` (5/5)

| Method | What it tests | Pass |
|---|---|---|
| `compute_fullCompletionMaxEnergy5DayStreak_returns90` | Formula: 50·1.0 + 30·(5/5) + min(10, 20) = 90 | ✅ |
| `compute_zeroValues_returnsZeroWithoutThrowing` | All-zero inputs return 0; no NaN from 0÷5 | ✅ |
| `compute_streakBonusCappedAt20` | Streak of 100 caps at 20-point bonus, total = 100 | ✅ |
| `compute_partialValues_appliesFormula` | 50·0.5 + 30·(3/5) + min(4, 20) = 47 | ✅ |
| `compute_zeroEnergy_yieldsZeroEnergyComponent` | 0 energy → 0 energy component, no NaN propagation | ✅ |

### `AnalyticsServiceTest` (3/3)

| Method | What it tests | Pass |
|---|---|---|
| `getCompletionRateByContext_returnsAllFiveContextsWithCorrectRates` | DB rows merged with full ContextType enum; zero-fills missing; rates rescale to 0..1 | ✅ |
| `calculatePulseScore_zeroTasks_returnsZeroAndDoesNotThrow` | Empty-data path returns 0, not NaN | ✅ |
| `calculatePulseScore_typicalDay_appliesFormula` | 4/5 completed + avg energy 4.0 + streak 3 → score 70 | ✅ |

### `AlertServiceTest` (9/9)

| Method | What it tests | Pass |
|---|---|---|
| `getAlerts_atRiskTask_dueIn2Hours_returnsAlert` | PLANNED task ending in 2h flags AT_RISK_TASK (severity WARNING) | ✅ |
| `getAlerts_atRiskTask_dueIn5Hours_doesNotReturnAlert` | Task ending in 5h is outside the 3h query window — not returned | ✅ |
| `getAlerts_atRiskTask_alreadyCompletedTaskIsExcluded` | Detection only queries `status=PLANNED` | ✅ |
| `getAlerts_streakAtRisk_streak3NoCompletionsTodayPast6pm` | Streak≥3 + no completion today + ≥18:00 UTC → CRITICAL alert | ✅ |
| `getAlerts_streakAtRisk_doesNotFireBefore6pmUtc` | Hour gate is honoured — no alert before 18:00 UTC | ✅ |
| `getAlerts_streakAtRisk_doesNotFireWhenStreakBelow3` | Streak of 2 doesn't trigger — minimum is 3 | ✅ |
| `getAlerts_streakAtRisk_completedToday_doesNotFire` | If lastCompletedDate == today, no alert | ✅ |
| `getAlerts_patternWarning_belowThreshold_fires` | Context at 30% completion over 14 days → PATTERN_WARNING (INFO) | ✅ |
| `getAlerts_patternWarning_atThreshold_doesNotFire` | Exactly 40% doesn't trigger — threshold is strict `<` | ✅ |

### Roll-up

| Suite | Tests | Passed | Failed |
|---|---:|---:|---:|
| TaskServiceTest | 5 | 5 | 0 |
| PulseScoreCalculatorTest | 5 | 5 | 0 |
| AnalyticsServiceTest | 3 | 3 | 0 |
| AlertServiceTest | 9 | 9 | 0 |
| **TOTAL** | **22** | **22** | **0** |

---

## 5. Performance results

Each endpoint instrumented with `org.springframework.util.StopWatch`;
logger emits `[PERF] GET /api/analytics/<route> completed in <n>ms`.

**Dataset for measurement**: 521 tasks for `userId=1` (500 perf-test
inserts spread across the prior ~84 days + 20 from the deadline fixture +
1 leftover smoke-test row). Distribution ~60% COMPLETED, ~20% PLANNED,
~20% ABANDONED.

**Procedure**: drop the three task indexes → 1 warm-up call per
endpoint → 5 timed calls per endpoint → median time reported. Then
restore indexes + `ANALYZE tasks` → repeat.

Indexes measured:

```sql
idx_tasks_user_scheduled_start ON tasks (user_id, scheduled_start)
idx_tasks_user_status          ON tasks (user_id, status)
idx_tasks_user_actual_end      ON tasks (user_id, actual_end)
```

### Median latency, 5 runs each

| Endpoint | No index | With index | Δ | Target | Pass |
|---|---:|---:|---:|---:|:---:|
| `GET /api/analytics/summary` | 1 ms (max 6) | 1 ms (max 2) | −0/4 ms | < 200 ms | ✅ |
| `GET /api/analytics/by-context` | 1 ms (max 2) | 1 ms (max 1) | −0/1 ms | < 200 ms | ✅ |
| `GET /api/analytics/weekly` | 4 ms (max 8) | 2 ms (max 3) | **−2/5 ms** | < 200 ms | ✅ |
| `GET /api/analytics/pulse-score/today` | 2 ms (max 3) | 2 ms (max 2) | −0/1 ms | < 200 ms | ✅ |

### Interpretation

At ~520 rows for one user, the indexes provide a measurable but small
improvement — Postgres' sequential scan on a sub-thousand-row table is
already fast enough to clear the 200 ms bar by two orders of magnitude.
The biggest delta is on `/weekly`, which evaluates the same
`scheduled_start` range filter once per week across 8 generated rows
(amplifying any per-scan cost). Tail latency drops noticeably under load
(max went from 8 ms → 3 ms on `/weekly`), which is where the indexes
will pay off most as the dataset grows. **All four endpoints pass the
200 ms target by a margin of ≥66×.**

---

## 6. Deadline-flagging results

Tested against a synthetic 20-row fixture loaded by
`DeadlineFixtureLoader` (see `DEADLINE_FIXTURE.md` for the full
dataset spec and reproduction steps).

### Dataset composition

| Bucket | Rows | `scheduledEnd` relative to load | `status` | Expected to flag? |
|---|---:|---|---|:---:|
| Due within 1 hour | 5 | +15, +25, +35, +45, +58 min | PLANNED | ✅ |
| Due within 2 hours | 4 | +75, +90, +105, +118 min | PLANNED | ✅ |
| Due within 3 hours (edge case) | 3 | +135, +160, +178 min | PLANNED | ✅ |
| Due 4–6 hours out | 4 | +240, +270, +300, +360 min | PLANNED | ❌ |
| Already completed | 4 | −60, −120, −180, −240 min | COMPLETED | ❌ |
| **Total** | **20** | | | **12 expected flags** |

### Result

Loaded fixture, called `GET /api/alerts` immediately, filtered for
`type == "AT_RISK_TASK"`.

| Metric | Expected | Observed | Pass |
|---|---:|---:|:---:|
| Total rows in fixture | 20 | 20 | ✅ |
| Flagged (AT_RISK_TASK) | 12 | 12 | ✅ |
| Not flagged — PLANNED but > 3 h out | 4 | 4 | ✅ |
| Not flagged — COMPLETED | 4 | 4 | ✅ |
| **Flagging rate** | **60%** | **60%** | ✅ |

Every edge-case row (offsets +135 / +160 / +178 minutes) flagged
correctly — the 3-hour inclusive bound is honoured. Each AT_RISK alert
carried `severity = WARNING`, the correct `relatedTaskId`, and a
human-readable message such as `Task '[FIX-DL] 1h-a' is due in 14 minutes`.

---

## 7. Summary

| Test surface | Count | Passed | Failed |
|---|---:|---:|---:|
| JUnit unit tests (service layer) | 22 | 22 | 0 |
| JWT auth scenarios (live curl) | 7 | 7 | 0 |
| Analytics performance targets (<200 ms) | 4 | 4 | 0 |
| Deadline-fixture classifications | 20 | 20 | 0 |
| **TOTAL ASSERTIONS** | **53** | **53** | **0** |

### Notes & known limitations

1. **Wrong-user task access returns 404, not 403.** This is intentional
   for security (avoids leaking which task IDs exist for other users) and
   documented in `API_CONTRACT.md`. The relevant tests assert on this
   behaviour and call it out via Javadoc.
2. **Backend perf indexes already shipped with the initial Flyway
   migration** (`V1__init.sql`). To produce the "no index" column in §5,
   the three task indexes were dropped via psql, measured, then restored
   with `ANALYZE`. Production state matches the "With index" column.
3. **Two `PATTERN_WARNING` alerts** appeared in the response during the
   deadline fixture measurement — they come from the 500-row perf
   dataset loaded earlier and are unrelated to deadline detection. They
   were excluded from the AT_RISK count.
4. **Day-boundary timezone handling.** All "today/yesterday" analytics
   queries use UTC dates. A user checking the dashboard at 11 pm local
   time may see the page interpret "today" differently than the
   backend's UTC date. Documented in `README.md` and `API_CONTRACT.md`;
   the proper fix is to accept a `tz` query parameter (not yet done).
5. **No frontend test suite yet.** All 22 JUnit tests are backend.
   Vitest + React Testing Library would be the natural next step.

### What this report supports asserting

- The Spring Boot service layer is fully unit-tested with isolated mocks
  for the repository tier (Mockito), covering happy paths, edge cases,
  cross-user security, and the alert detection rules.
- The JWT auth flow is correctly enforcing in all five attack vectors
  (no token, malformed token, wrong signature, expired token, valid
  token) with a uniform error contract.
- Analytics endpoints meet the <200 ms latency target with **two orders
  of magnitude of headroom**, and the indexes that ship with the schema
  provide a measurable speedup on the most query-heavy endpoint
  (`/weekly`).
- The deadline-flagging detector correctly classifies every example in a
  20-row test dataset covering "should flag" and "shouldn't flag" cases
  including the 3-hour boundary.
