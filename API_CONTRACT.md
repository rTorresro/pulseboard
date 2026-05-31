# Pulseboard API Contract

Base URL (dev): `http://localhost:8080`
Content-Type: `application/json` for all bodies (request + response).
All timestamps are ISO-8601 in UTC (`2026-05-30T18:00:00Z`).
All dates are ISO-8601 calendar dates (`2026-05-30`).

## Authentication

Most endpoints require a Bearer JWT obtained from `/api/auth/login` or `/api/auth/register`:

```
Authorization: Bearer <token>
```

- Tokens expire 24 hours after issue (`expiresInMs = 86_400_000`).
- The token encodes `userId` (as the JWT `sub` claim) and `email`.
- Missing/invalid token on a protected endpoint → `401` with `ErrorResponse` body.

## CORS

Allowed origin (dev): `http://localhost:5173`
Allowed methods: `GET, POST, PATCH, PUT, DELETE, OPTIONS`
Credentials: allowed
Exposed headers: `Authorization`

## Enums

- `ContextType`: `DEEP_FOCUS` | `ADMIN` | `CREATIVE` | `MEETING` | `OTHER`
- `TaskStatus`: `PLANNED` | `COMPLETED` | `ABANDONED`
- `AlertType`: `AT_RISK_TASK` | `PATTERN_WARNING` | `STREAK_AT_RISK`
- `AlertSeverity`: `INFO` | `WARNING` | `CRITICAL`

## Shared shapes

### ErrorResponse (any 4xx / 5xx)
```json
{
  "status": 400,
  "message": "Validation failed: email must be a well-formed email address",
  "timestamp": "2026-05-30T18:00:00Z"
}
```

### AuthResponse
```json
{
  "token": "eyJhbGciOi...",
  "tokenType": "Bearer",
  "expiresInMs": 86400000,
  "userId": 1,
  "email": "user@example.com",
  "name": "Test User"
}
```

### TaskResponse
```json
{
  "id": 42,
  "userId": 1,
  "title": "Write proposal",
  "description": "Q3 product proposal",
  "contextType": "DEEP_FOCUS",
  "status": "PLANNED",
  "scheduledStart": "2026-05-30T14:00:00Z",
  "scheduledEnd":   "2026-05-30T16:00:00Z",
  "actualStart":    null,
  "actualEnd":      null,
  "energyRating":   null,
  "createdAt":      "2026-05-30T10:00:00Z"
}
```
Nullable fields: `description`, `scheduledStart`, `scheduledEnd`, `actualStart`, `actualEnd`, `energyRating`.
`energyRating` is an integer `1..5` when set.

### AlertResponse
```json
{
  "type": "AT_RISK_TASK",
  "message": "Task 'Write proposal' is due in 47 minutes",
  "severity": "WARNING",
  "relatedTaskId": 42
}
```
`relatedTaskId` is `null` for `PATTERN_WARNING` and `STREAK_AT_RISK`.

---

## Endpoints

### Health

#### `GET /api/health`
Auth: **none**
Request body: none
Response `200`:
```json
{ "status": "ok" }
```

---

### Auth

#### `POST /api/auth/register`
Auth: **none**
Request body:
```json
{
  "name": "Test User",         // required, max 100
  "email": "user@example.com", // required, valid email, max 255, unique
  "password": "password123"    // required, 8..100 chars
}
```
Response `200`: `AuthResponse`
Errors:
- `400` validation failure
- `409` email already registered

#### `POST /api/auth/login`
Auth: **none**
Request body:
```json
{
  "email": "user@example.com",
  "password": "password123"
}
```
Response `200`: `AuthResponse`
Errors:
- `400` validation failure
- `401` invalid credentials

---

### Tasks

All task endpoints are user-scoped: a task only resolves if it belongs to the JWT's user. Accessing another user's task returns `404` (not `403`) so existence is not leaked.

#### `POST /api/tasks`
Auth: **Bearer**
Request body:
```json
{
  "title": "Write proposal",        // required, max 255
  "description": "Q3 proposal",     // optional, max 5000
  "contextType": "DEEP_FOCUS",      // required, ContextType
  "scheduledStart": "2026-05-30T14:00:00Z", // optional
  "scheduledEnd":   "2026-05-30T16:00:00Z"  // optional
}
```
Response `201`: `TaskResponse` (status defaults to `PLANNED`)
Errors: `400` validation

#### `GET /api/tasks`
Auth: **Bearer**
Query params (all optional):
- `status` — `TaskStatus`
- `contextType` — `ContextType`
- `from` — ISO-8601 datetime (filters by `scheduledStart >= from`)
- `to`   — ISO-8601 datetime (filters by `scheduledStart <= to`)

Response `200`: `TaskResponse[]`

#### `GET /api/tasks/{id}`
Auth: **Bearer**
Response `200`: `TaskResponse`
Errors: `404` if not found or not owned by current user

#### `PATCH /api/tasks/{id}`
Auth: **Bearer**
Request body (all fields optional; omitted/`null` = leave unchanged):
```json
{
  "title": "Updated title",
  "description": "Updated",
  "contextType": "CREATIVE",
  "scheduledStart": "2026-05-30T15:00:00Z",
  "scheduledEnd":   "2026-05-30T17:00:00Z"
}
```
Response `200`: `TaskResponse`
Errors: `404`, `400` validation

#### `PATCH /api/tasks/{id}/complete`
Auth: **Bearer**
Sets `status = COMPLETED`. Request body is optional; any provided fields overwrite:
```json
{
  "actualStart":  "2026-05-30T14:05:00Z", // optional
  "actualEnd":    "2026-05-30T15:50:00Z", // optional
  "energyRating": 4                         // optional, 1..5
}
```
Response `200`: `TaskResponse`
Errors: `404`, `400` validation

#### `PATCH /api/tasks/{id}/abandon`
Auth: **Bearer**
Sets `status = ABANDONED`. No body required.
Response `200`: `TaskResponse`
Errors: `404`

#### `DELETE /api/tasks/{id}`
Auth: **Bearer**
Response `204`: empty
Errors: `404`

---

### Analytics

All analytics endpoints are user-scoped. Aggregations are done in PostgreSQL.

#### `GET /api/analytics/summary?from=YYYY-MM-DD&to=YYYY-MM-DD`
Auth: **Bearer**
Both `from` and `to` are **required** dates; `to` is inclusive.
Filter window: tasks whose `scheduledStart` falls in `[from 00:00 UTC, to+1 00:00 UTC)`.

Response `200`:
```json
{
  "from": "2026-05-24",
  "to":   "2026-05-30",
  "totalPlanned": 14,
  "totalCompleted": 10,
  "totalAbandoned": 2,
  "completionRate": 0.7142857,
  "averageEnergyRating": 3.6,          // null if no completed energy ratings
  "planVsRealityGapMinutes": 8.5       // null if no completed tasks with both scheduledStart and actualStart
}
```
Errors: `400` if `to < from`

#### `GET /api/analytics/by-context`
Auth: **Bearer**
Always returns all 5 context types, zero-filled when no data exists.

Response `200`:
```json
[
  {
    "contextType": "DEEP_FOCUS",
    "total": 12,
    "completed": 9,
    "completionRate": 0.75,
    "averageEnergyRating": 4.1   // null if no completed-with-rating
  },
  { "contextType": "ADMIN", "total": 0, "completed": 0, "completionRate": 0.0, "averageEnergyRating": null }
  // ... CREATIVE, MEETING, OTHER
]
```

#### `GET /api/analytics/streaks`
Auth: **Bearer**
A "streak day" = at least one COMPLETED task whose completion timestamp falls on that day (UTC). Computed from `tasks`, not the `streaks` table.

Response `200`:
```json
{
  "currentStreak": 5,
  "longestStreak": 12,
  "lastCompletedDate": "2026-05-30"   // null if no completed tasks ever
}
```
`currentStreak` includes today even if today is not yet completed — i.e., a streak survives as long as it touches today or yesterday.

#### `GET /api/analytics/weekly`
Auth: **Bearer**
Returns 8 entries: the current ISO week and the 7 preceding weeks. `weekStart` is the Monday of each week.

Response `200`:
```json
[
  {
    "weekStart": "2026-04-06",
    "plannedCount": 12,
    "completedCount": 9,
    "abandonedCount": 1,
    "completionRate": 0.75,
    "pulseScore": 78.5
  }
  // ... 7 more entries, oldest first
]
```
`pulseScore` per week uses the user's **current** streak as the streak component for all 8 weeks (the per-week completion and energy components do vary).

#### `GET /api/analytics/pulse-score/today`
Auth: **Bearer**
Response `200`:
```json
{
  "date": "2026-05-30",
  "pulseScore": 64.0,
  "completionRate": 0.5,
  "averageEnergyRating": 4.0,     // null if no completed tasks today
  "currentStreak": 5,
  "plannedCount": 4,
  "completedCount": 2
}
```

### Pulse score formula (0..100)
```
pulseScore = round1(
    completionRate * 50
  + (averageEnergyRating / 5) * 30      // missing rating → 0
  + min(currentStreak * 2, 20)
)
```

---

### Alerts

#### `GET /api/alerts`
Auth: **Bearer**
Computed on-demand. Returns 0..N alerts, in this order: `AT_RISK_TASK` (one per task), then `PATTERN_WARNING` (one per qualifying context), then `STREAK_AT_RISK` (zero or one).

Response `200`: `AlertResponse[]`

Detection rules:
- **AT_RISK_TASK** (severity `WARNING`, `relatedTaskId` set) — any task where `status = PLANNED` and `scheduledEnd ∈ [now, now + 3h]`. Ordered soonest first.
- **PATTERN_WARNING** (severity `INFO`, `relatedTaskId = null`) — any `ContextType` where the completion rate over tasks `scheduledStart` in the last 14 days is below 40%.
- **STREAK_AT_RISK** (severity `CRITICAL`, `relatedTaskId = null`) — `currentStreak >= 3`, current UTC hour `>= 18`, and no completed tasks today.

---

## Error responses

All non-2xx responses use `ErrorResponse`:

| Status | When |
| --- | --- |
| `400` | Bad request body, validation failure, malformed JSON, bad query param type |
| `401` | Missing / invalid / expired JWT, or login with bad credentials |
| `403` | Authenticated but not allowed (currently rare — no role model) |
| `404` | Task does not exist or is not owned by the current user |
| `409` | Email already registered on `POST /api/auth/register` |
| `500` | Unhandled server error |

Validation error message format: `Validation failed: <field> <constraint>; <field> <constraint>; ...`
