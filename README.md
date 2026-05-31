# Pulseboard

Productivity tracker — Spring Boot backend + browser-rendered React frontend.

```
Pulseboard/
├── pom.xml                 # backend build
├── src/main/java/...       # Spring Boot app
├── src/main/resources/
│   └── application.properties
├── frontend/               # no-build React app (CDN React + Babel Standalone)
│   ├── index.html
│   ├── api.jsx             # translates between UI shapes and API_CONTRACT.md
│   └── *.jsx, data.js, styles.css
├── API_CONTRACT.md         # canonical endpoint reference
└── README.md
```

## Prerequisites

- Java 17+ (Java 25 works fine in practice)
- Maven 3.9+ (`brew install maven`)
- PostgreSQL 14+ (`brew install postgresql@14`)
- Python 3 (any recent version, used as the static file server for the UI)

## 1. Database

```bash
brew services start postgresql@14

# Create the database the app expects
createdb pulseboard
```

The defaults in `application.properties` are:

```
DB_URL=jdbc:postgresql://localhost:5432/pulseboard
DB_USERNAME=postgres
DB_PASSWORD=postgres
```

If your local Postgres uses a different user/password, override via env vars when starting the backend (see below). The Homebrew Postgres install typically uses your macOS username with no password; in that case run:

```bash
export DB_USERNAME=$USER
export DB_PASSWORD=
```

Hibernate is configured with `ddl-auto=create-drop` for dev — the schema is created on startup and dropped on shutdown. To persist data across restarts, set `JPA_DDL=update`.

## 2. Backend

```bash
cd /Users/rtorres/Documents/Pulseboard
mvn spring-boot:run
```

The app listens on `http://localhost:8080`. On first start the `DatabaseSeeder` creates a test user:

| field    | value                      |
|----------|----------------------------|
| email    | `test@pulseboard.dev`      |
| password | `password123`              |

You can override via env vars (`SEED_EMAIL`, `SEED_PASSWORD`, `SEED_NAME`) or disable seeding with `SEED_ENABLED=false`.

Health check: `curl http://localhost:8080/api/health` → `{"status":"ok"}`.

## 3. Frontend

The frontend is a no-build bundle (React/Babel from CDN). Any static file server works:

```bash
cd /Users/rtorres/Documents/Pulseboard/frontend
python3 -m http.server 5173
```

Then open <http://localhost:5173> in a browser. CORS is pre-configured for that origin.

The pre-filled login form uses `alex@pulseboard.app / demo1234` — change it to the seeded credentials above to sign in:

```
email:    test@pulseboard.dev
password: password123
```

Or click **Create account** and register a new user.

## How the two halves talk

`frontend/api.jsx` is the only file that calls the backend. It exposes `window.api.{auth,tasks,analytics,alerts}` to the rest of the UI. The backend's JSON shapes (documented in `API_CONTRACT.md`) don't exactly match what the UI expects — `api.jsx` does the translation:

| UI expectation               | Backend shape (per API_CONTRACT.md)            | Adapter does                                 |
|------------------------------|------------------------------------------------|----------------------------------------------|
| `auth.login() → user`        | `{token, userId, email, name, ...}`            | Stashes token, returns `{id, email, name}`   |
| `analytics.summary()`        | `pulse-score/today` + `summary` ×2 + `streaks` | Composes today's stats + yesterday delta     |
| `analytics.weekly()`         | `WeeklyEntry[]`                                | Reshapes into `{labels, completion, pulse}`  |
| `analytics.context()`        | `by-context` (rate 0..1)                       | Path remap + rate × 100                      |
| `alerts.list()`              | `{type, message, severity:CRITICAL, ...}`      | `CRITICAL→DANGER`, synthesizes `id`+`title`  |

If you change the backend contract, update `api.jsx` to match.

## Troubleshooting

**Backend won't start, `password authentication failed for user "postgres"`** — your local Postgres doesn't have that user. Run the backend with `DB_USERNAME=$USER DB_PASSWORD= mvn spring-boot:run`.

**Backend starts but UI says "Network error"** — backend isn't running, or it's on a different port. Confirm `curl http://localhost:8080/api/health` works.

**UI says "Session expired"** after any action** — your JWT is invalid (likely the backend restarted with `create-drop` and dropped your user). Sign out and back in, or set `JPA_DDL=update` to persist users.

**Analytics page is empty / "best context = DEEP_FOCUS at 0%"** — no completed tasks yet. Create a task, mark it complete, refresh.

**Want a clean slate?** Stop the backend, run `dropdb pulseboard && createdb pulseboard`, restart.
