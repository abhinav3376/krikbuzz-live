# Krikbuzz Live

**A real-time cricket match centre with reliable live scoring, interactive fan predictions and grounded AI insights.**

[Live demo](https://krikbuzz-live-abhinav.indiasouthcentral.cloudapp.azure.com) · [System architecture](ARCHITECTURE.md) · [Performance report](docs/PERFORMANCE.md) · [Benchmark instructions](tests/performance/README.md)

Krikbuzz Live combines a persistent cricket simulation with a responsive fan experience. Follow every delivery, predict the next over, compete on the leaderboard, chat with other fans and ask questions about the current match. Live scoring is independent of external AI availability.

The application is deployed on Microsoft Azure using Docker, Caddy, two Spring Boot replicas, shared PostgreSQL and Redis Pub/Sub. The public demo uses a continuously simulated India versus Australia T20 match (`demo`), not a licensed or external live cricket feed.

## Project highlights

| | Verified result |
|---|---:|
| Automated backend tests (latest available reports, 26 Dec 2026) | **559 passed** across 38 suites |
| Concurrent WebSocket clients per production test | **50** |
| Deliveries per production test | **1,000 / 1,000** |
| Azure-local maximum measured delivery latency | **42 ms** |
| External Windows maximum measured delivery latency, latest run | **821 ms** |
| Missing, duplicate or out-of-order deliveries in both latest runs | **0 observed** |

Both latest production runs satisfied the original benchmark's strict sub-second criterion. The Windows measurement uses separate client and server clocks, and is not a calibrated one-way network latency measurement. See the [complete performance report](docs/PERFORMANCE.md), including the earlier unsuccessful run and clock uncertainty.

## Try the demo

1. Open the [live application](https://krikbuzz-live-abhinav.indiasouthcentral.cloudapp.azure.com).
2. Watch the live scoreboard, ball history and commentary without signing in.
3. Create a fan account to submit over predictions, view personal prediction history, send moderated chat messages or use Ask the Match.
4. Ask a supported question such as “What is the current score?”, “Who is the top batter?” or “What is the required run rate?”
5. On a supported browser, try voice input, install the PWA or enable background wicket alerts after granting notification permission.

## Features and hackathon requirement coverage

| Requirement | Implemented capability |
|---|---|
| M1 — Auth and roles | Signup, login, JWT authentication, FAN/ADMIN authorization and protected admin simulation |
| M2 — Live feed | Persistent scoring engine; runs, wickets, extras, strike rotation, overs, innings transitions and match-cycle simulation |
| M3 — Realtime | Native WebSocket fan-out, ordered ball sequences, replay after reconnect, automatic gap recovery and low-latency delivery |
| M4 — Predictions | One prediction per fan per over, server-side locking, automatic settlement, leaderboard and personal history |
| M5 — Fan chat | Match-specific realtime messages, database-backed history, rate limiting and Gemini-assisted moderation |
| M6 — AI features | Quota-aware commentary, deterministic grounded match answers, supported player and match statistics |
| M7 — Engineering | Responsive typed frontend, automated tests, migrations, containerized deployment, documentation and reproducible benchmarks |
| G1 — Distributed delivery | Two Spring Boot instances with Redis Pub/Sub and database-backed ball recovery |
| G2 — AI innings summaries | Recorded innings statistics, selected highlights, asynchronous generation and fallback summaries |
| Bonus — Push notifications | Encrypted Web Push with VAPID and a service worker for wickets |
| Bonus — Offline PWA | Cached scorecard, offline state, installable application shell and automatic recovery when connectivity returns |
| Bonus — Voice assistant | Browser speech-recognition input integrated with grounded Ask the Match |

These are implemented capabilities, not a claim of awarded evaluator points or exhaustive production verification of every scenario.

### Prediction scoring

| Outcome | Points |
|---|---:|
| Exact run bucket | 10 |
| Adjacent run bucket | 3 |
| Other bucket | 0 |

Predictions are validated and settled on the server. The leaderboard is derived from recorded prediction outcomes, not AI-generated scores.

### Grounded AI

- Gemini assists with question classification, commentary, moderation and innings-summary enrichment.
- The backend calculates live cricket statistics from PostgreSQL. Ask the Match builds its supported answers deterministically using recorded data and a consistent read snapshot.
- Unsupported questions receive a restricted-scope response instead of an invented statistic.
- Commentary and summaries provide deterministic fallback content while AI work runs separately; AI usage is bounded using request, token, concurrency and task budgets.
- Voice input uses the same grounded question-answer path and depends on browser support.

## Technology stack

| Layer | Implementation |
|---|---|
| Web frontend | React 19, TypeScript 6, Vite 8, CSS, Lucide React |
| Backend | Java 21, Spring Boot 3.5.16, Spring MVC, Spring Data JPA |
| Security | Spring Security, JWT (JJWT 0.12.6), server-enforced authorization |
| Realtime | Native WebSocket, Java virtual threads, per-session delivery coordination |
| Database | PostgreSQL 18, Flyway 11.20.0 |
| Distributed signals | Redis 7.4 Pub/Sub |
| AI | Dedicated Google Gemini client and database-backed quota accounting |
| PWA and notifications | Service worker, cached scorecard, Web Push, VAPID and Bouncy Castle |
| Build and deployment | Maven, npm, multi-stage Docker image, Caddy, Azure VM |
| Tests | JUnit, Spring Boot Test, Spring Security Test, Node.js 24 benchmarks |

## Production architecture

```mermaid
flowchart LR
    F["Browser / PWA"] -->|"HTTPS, WSS"| C["Caddy: TLS and reverse proxy"]
    subgraph VM["Azure VM"]
      C --> A["Spring Boot A"]
      C --> B["Spring Boot B"]
      A <--> R[("Redis Pub/Sub")]
      B <--> R
      A <--> P[("PostgreSQL")]
      B <--> P
    end
    A -. "AI-assisted work" .-> G["Google Gemini"]
    B -. "AI-assisted work" .-> G
    A -. "Wicket alerts" .-> W["Web Push provider"]
    W -.-> F
```

The diagram represents logical paths, not a guarantee that each worker is enabled on both replicas. One simulator is enabled in the tested distributed design. PostgreSQL is the authoritative store; Redis accelerates notification of new events rather than replacing persistent replay.

For the complete delivery, security, AI, database and scaling design, see [ARCHITECTURE.md](ARCHITECTURE.md).

## Getting started locally

### Prerequisites

- JDK 21 and Maven 3.9 or a compatible Maven installation
- Node.js 24 and npm
- PostgreSQL (the deployed environment uses PostgreSQL 18)
- Git
- Redis only when testing distributed delivery; Gemini and VAPID credentials only for their respective optional integrations

Clone the repository and use the branch containing the completed implementation:

```sh
git clone https://github.com/abhinav3376/krikbuzz-live.git
cd krikbuzz-live
```

If the completed feature branch has not yet been integrated into the default branch, check out `feature/advanced-features`.

### 1. Create databases

Using PostgreSQL with an appropriately privileged account:

```sql
CREATE DATABASE krikbuzz;
CREATE DATABASE krikbuzz_test;
```

Use separate application and test databases. Do not run destructive test operations against production data.

### 2. Start the backend

Set environment variables in the shell that launches Maven or in the IDE run configuration. For Windows PowerShell, from the repository root:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/krikbuzz"
$env:DB_USERNAME = "your_local_database_user"
$env:DB_PASSWORD = "your_local_database_password"
$env:JWT_SECRET = "replace_with_a_strong_private_jwt_secret"
$env:SIMULATOR_ENABLED = "true"
$env:AI_ENABLED = "false"
$env:REDIS_ENABLED = "false"
$env:PUSH_ENABLED = "false"
cd backend
mvn spring-boot:run
```

Replace placeholders with local values, including a strong JWT secret appropriate for the configured signing algorithm. Do not commit credentials. `backend/.env.example` is a reference template; populate actual environment variables or use your IDE's environment configuration, rather than assuming Spring automatically loads a dotenv file.

Flyway applies the schema migrations. The backend listens on port 8080. AI and push functionality can be enabled with the corresponding configuration below.

### 3. Start the frontend

In a second terminal at the repository root:

```sh
cd frontend
npm ci
npm run dev
```

Open http://localhost:5173. Vite proxies `/api` and `/ws` to the backend on port 8080. To test installation or offline service-worker behavior, use a built application in an appropriate secure context, not just the Vite development server.

### 4. Check the application

- http://localhost:8080/api/health
- http://localhost:8080/actuator/health
- http://localhost:8080/api/matches
- http://localhost:8080/api/matches/demo/balls?since=0
- `ws://localhost:8080/ws?matchId=demo&since=0`

### Configuration reference

See `backend/src/main/resources/application.properties` and `application-prod.properties` for the complete configuration and defaults.

| Environment variables | Purpose |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `DB_POOL_MAX_SIZE`, `DB_POOL_MIN_IDLE` | Production database pool sizing |
| `JWT_SECRET` | Shared JWT signing secret (private) |
| `SIMULATOR_ENABLED`, `SIMULATOR_INTERVAL_MS` | Match simulation; enable one simulator in a multi-instance deployment |
| `CORS_ALLOWED_ORIGINS`, `WS_ALLOWED_ORIGINS` | Allowed HTTP and WebSocket origins |
| `AI_ENABLED`, `GEMINI_API_KEY`, `AI_MODEL`, `AI_BACKGROUND_MODEL` | Gemini integration |
| `AI_INTERACTIVE_RPM`, `AI_BACKGROUND_RPM`, `AI_INTERACTIVE_RPD`, `AI_BACKGROUND_RPD`, `AI_INTERACTIVE_TPM`, `AI_BACKGROUND_TPM` | AI usage limits |
| `AI_MODERATION_BUDGET`, `AI_ASK_BUDGET`, `AI_COMMENTARY_BUDGET`, `AI_SUMMARY_BUDGET` | Per-task AI budgets |
| `AI_COMMENTARY_BATCH_ENABLED`, `SUMMARY_PROCESSING_ENABLED`, `SUMMARY_RECOVERY_ENABLED`, `SUMMARY_BROADCAST_ENABLED` | Asynchronous AI feature switches |
| `REDIS_ENABLED`, `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`, `REDIS_CHANNEL`, `REDIS_HEALTH_ENABLED` | Optional distributed delivery |
| `PUSH_ENABLED`, `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` | Optional Web Push |
| `SPRING_PROFILES_ACTIVE`, `PORT` | Runtime profile and production HTTP port |

## API overview

Public endpoints support the live spectator experience. Authenticated requests use a Bearer JWT; protected write access is enforced by Spring Security.

| Method | Endpoint | Access / purpose |
|---|---|---|
| GET | `/api/health`, `/actuator/health` | Public health endpoints |
| POST | `/api/auth/signup`, `/api/auth/login` | Account registration and login |
| GET | `/api/matches` | Public live match snapshot |
| GET | `/api/matches/{id}/balls?since={seq}` | Public ball history / catch-up |
| WS | `/ws?matchId={id}&since={seq}` | Public match stream and replay |
| GET | `/api/matches/{id}/prediction-window` | Public current prediction window |
| POST | `/api/matches/{id}/predictions` | FAN / ADMIN prediction |
| GET | `/api/matches/{id}/predictions/me` | FAN / ADMIN personal history |
| GET | `/api/matches/{id}/leaderboard` | Public leaderboard |
| GET | `/api/matches/{id}/chat` | Public chat history |
| POST | `/api/matches/{id}/chat` | FAN / ADMIN moderated message |
| GET | `/api/matches/{id}/commentary` | Public saved commentary |
| POST | `/api/matches/{id}/ask` | FAN / ADMIN grounded Q&A |
| GET | `/api/matches/{id}/innings-summaries` | Public innings summary history |
| GET | `/api/push/config` | Public push configuration |
| POST | `/api/matches/{id}/push/subscribe`, `/api/matches/{id}/push/unsubscribe` | FAN / ADMIN subscription management |
| POST | `/api/matches/{id}/simulate` | ADMIN-only simulation |

## Testing and validation

Run the backend test suite against the separate test database as configured in `backend/src/test/resources/application-test.properties`:

```powershell
cd backend
$env:TEST_DB_USERNAME = "your_test_database_user"
$env:TEST_DB_PASSWORD = "your_test_database_password"
mvn clean test
```

Frontend build and lint checks (from `frontend/`):

```sh
npm ci
npm run build
npm run lint
```

The latest available backend Surefire reports from 26 Dec 2026 contained 38 suites, 559 tests, 0 failures, 0 errors and 0 skipped. Coverage includes authentication and authorization, scoring and transaction concurrency, predictions, chat moderation, AI quotas and grounding, summaries, push delivery, Redis event handling and WebSocket delivery/replay. This is a recorded result, not a new execution.

Production benchmark:

```sh
node tests/performance/production-load-test.mjs
```

The preserved script targets the project's public HTTPS deployment. It opens 50 connections and observes 20 future ball deliveries per connection; a running simulator is required. Only run a load test on a deployment you control or have permission to test. See [benchmark instructions](tests/performance/README.md) for the exact workload and Redis test, and [results and caveats](docs/PERFORMANCE.md) for the recorded runs.

## Deployment

The root Dockerfile builds the Vite frontend, packages its static files into the Spring Boot application and runs a non-root Java 21 runtime container. This allows frontend, API and native WebSocket to share a single HTTPS origin.

```sh
docker build -t krikbuzz-live:production .
```

The image requires environment configuration and reachable PostgreSQL at runtime; Redis, Gemini and push services are optional according to the chosen profile. The deployed Azure topology has two application replicas behind Caddy, PostgreSQL, Redis and a single active simulator design. Configure persistent volumes, internal service networking, shared credentials, appropriate worker switches and TLS before running a production-style deployment. Deployment-specific configuration and secrets are kept outside this repository; the Dockerfile alone does not provision the full Azure stack.

## Repository layout

```text
krikbuzz-live/
|-- backend/
|   |-- src/main/java/com/krikbuzz/live/
|   |   |-- auth/          match/         websocket/
|   |   |-- prediction/    chat/          ai/
|   |   |-- ask/           commentary/    summary/
|   |   |-- notification/  redis/         config/
|   |   `-- common/
|   |-- src/main/resources/db/migration/
|   |-- src/test/
|   `-- pom.xml
|-- frontend/
|   |-- src/api/           src/features/
|   |-- src/hooks/         src/storage/
|   |-- public/            vite.config.ts
|   `-- package.json
|-- tests/performance/
|-- docs/PERFORMANCE.md
|-- Dockerfile
|-- ARCHITECTURE.md
`-- README.md
```

## Known trade-offs

- The match is a simulated T20 experience with simplified cricket rules, not an official live data feed.
- Redis Pub/Sub is non-durable. Ball replay relies on PostgreSQL; transient chat, commentary and summary notifications use persisted history for recovery.
- The two replicas share one VM and database. This is not a multi-zone high-availability deployment or proof of 100,000-client capacity.
- AI output availability is constrained by provider quota; deterministic fallbacks and supported answer paths preserve core scoring.
- Web Push and voice input depend on browser support and permission; push is best-effort.
- External latency runs can be affected by clock skew and network variability. The 50-client benchmark is not a long-running capacity or stress certification.

Built to demonstrate database-first consistency, reliable realtime recovery, grounded AI and practical deployment on a limited infrastructure budget.
