# Krikbuzz Live — System Architecture

[Project overview](README.md) · [Performance evidence](docs/PERFORMANCE.md)

## 1. Design goals

Krikbuzz Live is a modular, event-driven cricket match application built with Java 21, Spring Boot 3.5.16, React, TypeScript, PostgreSQL and native WebSocket. The design prioritizes:

1. Correct, persistent scoring before realtime publication.
2. Reliable ordered ball delivery and reconnection, including when Redis is unavailable.
3. Low-latency fan-out without making cricket scoring dependent on AI or slow clients.
4. Secure fan interactions and deterministic predictions.
5. Grounded AI features within a constrained provider budget.
6. A practical multi-instance deployment on one Azure VM.

## 2. Production topology

```mermaid
flowchart TB
    Browser["Fan browser / installable PWA"]
    Browser <-->|"HTTPS REST + WSS"| Caddy

    subgraph Azure["Azure VM: South Central India"]
      Caddy["Caddy 2<br/>TLS and reverse proxy"]
      A["App A<br/>Spring Boot + static frontend"]
      B["App B<br/>Spring Boot + static frontend"]
      PG[("PostgreSQL 18<br/>Authoritative persistent data")]
      Redis[("Redis 7.4<br/>Pub/Sub signals")]
      Caddy <--> A
      Caddy <--> B
      A <-->|"SQL transactions and queries"| PG
      B <-->|"SQL transactions and queries"| PG
      A <-->|"Publish / subscribe"| Redis
      B <-->|"Publish / subscribe"| Redis
    end

    A -.-> Gemini["Google Gemini API"]
    B -.-> Gemini
    A -.-> Push["Web Push providers"]
    Push -.-> Browser
```

The observed production environment has two identical application-image containers, Caddy, PostgreSQL and Redis. The app ports are bound to host loopback (8081 and 8082, forwarded to container port 8080). Public HTTPS terminates at Caddy. The tested distributed design uses a single active simulator; worker activation is controlled by configuration.

| Component | Responsibility |
|---|---|
| React/PWA | Rendering, client session state, WebSocket lifecycle, scorecard cache and fan interactions |
| Caddy | Public HTTPS and WebSocket reverse proxy |
| Spring Boot replicas | REST, business rules, security, local session registries and event delivery |
| PostgreSQL | Authoritative users, scores, deliveries, predictions, chat, AI artifacts, usage and subscriptions |
| Redis | Fast transient cross-instance event signaling |
| Gemini | AI-assisted classification, moderation and text enrichment |
| Web Push | Best-effort browser notification delivery |

The architecture supports multiple application replicas but the active deployment is not infrastructure-level high availability: the VM, shared PostgreSQL and Redis are common dependencies. The deployed compose/proxy configuration is managed separately from the tracked root Dockerfile.

## 3. Backend module boundaries

| Package | Main responsibilities |
|---|---|
| `match` | Demo initialization, delivery generation, scoring, cycle/innings/over persistence, REST queries and admin simulation |
| `websocket` | Handshake validation, match-specific sessions, ordered replay, concurrency guards and dispatch |
| `redis` | Instance identity, distributed event publisher/subscriber and optional Pub/Sub configuration |
| `auth`, `config` | Registration, login, JWT, password configuration, authorization, CORS, scheduling and executors |
| `prediction` | Prediction windows, validation, settlement, history and leaderboard |
| `chat` | Moderation, rate limiting, message persistence, history and committed-event notifications |
| `ai` | Gemini client, model configuration, quotas, token estimates and provider cooldown |
| `ask` | Question classification, statistics queries and deterministic grounded answers |
| `commentary` | Fallback commentary, asynchronous/batch AI enrichment, recovery and broadcasting |
| `summary` | Innings statistics, highlight candidates, summary generation, recovery and broadcasting |
| `notification` | Subscription validation and persistence, wicket detection, VAPID and encrypted push delivery |
| `common` | Health and exception handling |

The system is a modular monolith replicated for delivery and serving capacity, not a collection of separately deployed microservices. Domain consistency remains in database transactions.

## 4. Scoring and reliable delivery

### 4.1 Transaction and event pipeline

```mermaid
sequenceDiagram
    participant S as Single active simulator
    participant B as BallProcessingService
    participant D as PostgreSQL
    participant E as After-commit event
    participant R as Redis Pub/Sub
    participant A as Dispatcher A
    participant C as Dispatcher B
    participant F as Fans on each replica

    S->>B: Generate delivery
    B->>B: Apply cricket scoring rules
    B->>D: Persist ball, sequence and match state
    D-->>B: Commit
    B->>E: BallCommittedEvent after successful transaction
    E->>A: Request local dispatch
    E-->>R: Publish distributed signal asynchronously
    R-->>C: Notify remote replica
    A->>D: Read ordered committed ball batch
    C->>D: Read ordered committed ball batch
    A-->>F: Send ordered ball events
    C-->>F: Send ordered ball events
```

This is the logical event flow. A failed or rolled-back transaction must not become a live ball event. A committed ball has a monotonically increasing sequence within its match, continuing across the demo's innings and match cycles. The scoring path is independent of external model calls.

### 4.2 Dispatcher mechanics

`BallDeliveryDispatcher` uses the following concrete mechanisms:

- **100 ms fixed-delay fallback polling** in addition to event-triggered `requestDispatch()`. This is a recovery path when a notification is missed, not a guaranteed end-to-end latency bound.
- **128-event database batches**, grouping active clients by last-sent sequence and fetching once per group.
- **Shared serialization** of each group of events before scheduling individual deliveries.
- **Single-threaded scheduled dispatcher** to coordinate discovery; a separate executor creates a Java virtual thread per delivery task.
- A per-session delivery-in-progress guard and expected-sequence check prevent overlapping deliveries from advancing the same session independently.
- Each client receives only the next expected sequence. The server advances the session sequence after sending the message. Broken sessions are unregistered and closed.

Virtual threads make concurrent I/O easier to manage, but do not remove socket buffers, memory limits, transport backpressure, CPU work or database capacity constraints.

### 4.3 Reconnection and catch-up

**Walkthrough question: How does a reconnecting fan receive missed balls?**

```mermaid
sequenceDiagram
    participant F as Frontend
    participant API as REST snapshot
    participant WS as WebSocket replica
    participant DB as PostgreSQL
    Note over F: Last applied sequence = 100
    F->>API: GET /api/matches
    API-->>F: Current sequence = 105
    F->>WS: Connect with matchId=demo and since=100
    WS->>DB: Read committed events with seq > 100
    DB-->>WS: Ordered events 101, 102, 103, 104, 105
    loop Each event
        WS-->>F: Ball with next sequence
        F->>F: Validate, apply and advance lastSeq
    end
    Note over F: Caught up to snapshot target
    WS-->>F: Live events 106 onward
```

On initialization the client loads a match snapshot and recent history. It validates that history is contiguous before opening the WebSocket. On reconnect, it uses its last applied sequence rather than relying on a Redis message or the previous server's memory.

The browser's `useLiveMatch` logic:

1. Fetches a fresh snapshot to establish a replay target.
2. Opens a match-specific WebSocket with `since=lastSeq`.
3. Discards already applied sequences (duplicates).
4. Detects a gap, closes the affected connection and schedules recovery.
5. Applies only the next contiguous ball and advances its local sequence.
6. Shows catch-up/reconnection state; retries with exponential backoff.
7. Refreshes saved chat, commentary and summary histories periodically and after reconnect.

The regular UI retains a bounded recent history rather than all historical events in memory. Persistent ball replay is independent of the Redis notification stream. This is sequence-based recovery and deduplication, not a claim of transport-level exactly-once delivery or unlimited retention.

### 4.4 Redis distribution and failure recovery

Redis distributes ball signals, chat, commentary and summary events across replicas. Each publisher has an instance identifier to ignore self-echo. Publication follows committed domain changes. The publishing queue is bounded and asynchronous; Redis subscription recovery does not require a backend restart in the verified local outage test.

When Redis is unavailable:

- Ball delivery continues using periodic queries of committed PostgreSQL events.
- Redis Pub/Sub notifications for remote chat, commentary and summaries may be missed.
- Persisted histories remain available from REST. The frontend refreshes these histories.
- Redis is optional and can be disabled for single-instance development.

Redis is not a durable event log; the application does not promise exactly-once distribution of non-ball notifications. See [performance evidence](docs/PERFORMANCE.md) for the normal/outage/recovery test and its limits.

## 5. Data model

Flyway migrations V1 through V9 manage schema evolution. The following is a logical ER view, showing the principal relationships rather than an exhaustive physical column/index schema.

```mermaid
erDiagram
    MATCHES ||--o{ MATCH_CYCLES : contains
    MATCH_CYCLES ||--o{ INNINGS : contains
    INNINGS ||--o{ OVERS : contains
    OVERS ||--o{ BALLS : records
    MATCHES ||--o{ PLAYERS : includes
    USERS ||--o{ PREDICTIONS : submits
    OVERS ||--o{ PREDICTIONS : predicts
    MATCHES ||--o{ CHAT_MESSAGES : contains
    USERS ||--o{ CHAT_MESSAGES : authors
    BALLS ||--o| BALL_COMMENTARY : describes
    INNINGS ||--o| INNINGS_SUMMARIES : summarizes
    USERS ||--o{ PUSH_SUBSCRIPTIONS : owns
    MATCHES ||--o{ PUSH_SUBSCRIPTIONS : watches
```

| Persistent data | Purpose |
|---|---|
| Users | Account credentials and roles |
| Matches and match cycles | Demo match metadata, cycle state and cumulative sequencing |
| Players, innings, overs and balls | Current and historical scoring state |
| Predictions | Unique fan/over predictions, lifecycle and awarded points |
| Chat messages | Persisted moderated conversation history |
| AI request usage | Request/token reservation and quota accounting |
| Ball commentary | Fallback and enriched commentary associated with deliveries |
| Innings summaries | Stored summary and highlight artifacts |
| Push subscriptions | Match-specific user subscriptions for background alerts |

Primary/foreign keys, uniqueness, constraints and transactions protect the database model. For exact SQL definitions consult `backend/src/main/resources/db/migration/`; the diagram intentionally omits implementation fields and individual foreign-key names.

## 6. Predictions and leaderboard

```mermaid
flowchart LR
    W["Prediction window"] --> V["Validate user, over and bucket"]
    V --> P["Persist prediction"]
    P --> L["Lock when over begins"]
    L --> O["Record completed over"]
    O --> S["Settle from actual runs"]
    S --> H["History / leaderboard"]
```

Prediction validation and settlement are server-side and transaction-aware. There is one prediction per fan per over. Once the relevant over begins, the window is locked; actual runs determine the eventual score. Prediction state also models cancellation for lifecycle cases. The scoring engine awards 10 points for an exact bucket, 3 for an adjacent bucket, and 0 otherwise. Leaderboards and personal prediction history use persisted results.

## 7. Grounded AI and provider resilience

**Walkthrough question: How do you prevent AI from inventing statistics?**

```mermaid
flowchart TD
    Q["Authenticated fan question"] --> RL["Ask rate limit"]
    RL --> CL["Rule-based / player-aware / AI-assisted classification"]
    CL --> I{"Supported intent?"}
    I -- No --> NO["Restricted-scope response"]
    I -- Yes --> G["GroundedAnswerService<br/>Repeatable-read snapshot"]
    G --> DB[("Recorded match and player statistics")]
    DB --> T["Deterministic calculation / answer template"]
    T --> A["Answer with match cycle and delivery sequence"]
    CL -. "Optional model use" .-> QU["Quota manager"]
    QU -.-> GEM["Gemini"]
```

The LLM is not the authority for numerical cricket facts. The application classifies input into supported intents, fetches the relevant active-cycle data from PostgreSQL, calculates or reads recorded statistics and constructs the response in backend code. The grounded answer operation is read-only with repeatable-read isolation. Supported responses include provenance in the form of match cycle and delivery sequence; unsupported intents explicitly refuse out-of-scope statistics.

### Other AI paths

| Feature | Grounding and failure handling |
|---|---|
| Ball commentary | Recorded delivery context; deterministic fallback; asynchronous batch enrichment; recovery scheduler |
| Innings summary | Persisted innings statistics and selected highlight candidates; asynchronous generation and fallback summary |
| Chat moderation | Rate-limited submission; Gemini-assisted moderation before accepting/persisting messages |
| Voice input | Browser speech recognition produces question text for the same grounded answer service |

Generative commentary and summaries should still be treated as AI-produced language, not a mathematical proof of factual correctness; authoritative scores and the deterministic statistic answers remain database-backed.

### Quotas and concurrency

The dedicated `AiQuotaManager` accounts for requests in persistent storage. Configured safeguards include separate interactive/background requests per minute/day and token budgets, per-task allocation (ask, moderation, commentary, summary), concurrency bounds and a provider cooldown. Commentary/summary recovery and background scheduling avoid coupling model availability to live ball processing. Shared database state coordinates quota accounting; instance-local controls are not a substitute for a fully distributed rate limiter.

## 8. Frontend, offline and fan experience

The React/TypeScript frontend separates typed API clients, feature panels and reusable hooks. `useLiveMatch` manages WebSocket lifecycle and sequence recovery; other hooks manage authentication, prediction updates, leaderboard, speech, notifications and network state.

The PWA build uses a custom Vite plugin to generate a content-derived build version and inject a precache asset manifest into the service worker. It precaches the application shell and generated static assets. The offline scorecard hook persists the last known match and a bounded ball history and exposes the timestamp of the cached snapshot. Ordered asynchronous writes prevent competing state updates from corrupting that cache. Cached scores are last-known data, not live results while disconnected. Once online, the live hook obtains fresh data and reconnects to the realtime stream.

Voice input and installation depend on browser support. Network-dependent features such as predictions, moderated chat and AI questions require connectivity.

## 9. Security and background notifications

- Spring Security is stateless; JWT authentication is enforced by a filter.
- Public GET endpoints and auth entrypoints are explicitly allowed. Fan/admin write endpoints require the appropriate role; match simulation requires ADMIN. Unmatched requests are denied by default.
- The frontend UI is not an authorization boundary. Business validation and access checks are on the server.
- HTTP CORS and WebSocket origins are configured separately. Production traffic uses HTTPS/WSS via Caddy.
- Database credentials, JWT secret, Gemini API key, Redis password where applicable and VAPID private key must remain out of source control.
- Rate limiting bounds chat and Ask requests. Current instance-local limits need distributed enforcement before larger-scale deployment.

### Wicket notification path

```mermaid
sequenceDiagram
    participant DB as PostgreSQL commit
    participant L as Wicket listener
    participant E as Async notification worker
    participant P as Web Push provider
    participant SW as Browser service worker

    DB-->>L: Committed ball event
    L->>E: Queue wicket notification work
    E->>E: Detect wicket and load subscriptions
    E->>P: Encrypted push (VAPID)
    P-->>SW: Best-effort delivery
    SW->>SW: Display native notification
```

The implementation uses authenticated subscription/unsubscription, browser permission, HTTPS endpoint validation, trusted provider allowlisting, redirect protection, restricted provider endpoint transformation, bounded async delivery, expired-subscription removal and explicit logout/unsubscribe cleanup. Background Windows notification display and click navigation were verified in earlier local testing; production VAPID push acceptance was reported, but acceptance by a provider is not proof every device displayed a notification. Browser behavior and session-expiry cleanup have limitations.

## 10. Build and deployment

The Dockerfile has three stages:

1. Node.js 24 + npm builds the TypeScript/Vite frontend.
2. Maven + JDK 21 builds the backend and embeds the frontend output under Spring's static-resource directory.
3. A Java 21 JRE image runs the packaged JAR as a non-root user, with the production profile and container-aware heap percentage.

Both app instances use a shared PostgreSQL store and Redis channel. Supply consistent JWT configuration, private environment variables, persistent database volumes, trusted origins and appropriate simulator/worker flags. Enable only one simulator for the tested architecture. Do not assume turning on the same background job in every replica is safe; production-scale worker election and responsibility allocation need explicit design.

Production uses Docker networking and the Caddy entry point on port 443. Direct database and Redis exposure to the public internet is unnecessary. SSH administration is separate from application access.

## 11. Verification and performance evidence

As of 27 Dec 2026:

- Latest available backend test reports: **559 passed**, 38 suites, no failures/errors/skips (26 Dec).
- Azure-local production-path benchmark: 50 WebSocket clients × 20 balls = 1,000/1,000 deliveries, 25.5 ms mean, 36 ms P95, 42 ms maximum.
- Latest external Windows run: 1,000/1,000 deliveries, 769.93 ms mean, 805 ms P95, 821 ms maximum measured latency.
- Both latest runs observed zero missing/duplicate/out-of-order deliveries, unexpected disconnects, WebSocket errors or invalid latencies.
- The earlier external run failed the strict latency criterion; independent clock calibration was not established.

See [PERFORMANCE.md](docs/PERFORMANCE.md) for benchmark methodology, comparison, uncertainty, local Redis resilience and reproduction.

## 12. Scaling: what breaks first at 100,000 fans?

**Walkthrough question: What must change to support 100,000 fans?**

100,000 fans is an analytical design scenario, not a tested capacity. One ball can require 100,000 socket sends. At the current fan-out model, likely first constraints include connection capacity (file descriptors, TLS and socket buffers), CPU/network volume for sends, dispatch/backpressure, and database load from multiple session sequence groups and catch-up requests. Which fails first requires measurement.

| Area | Present design | Next step beyond demonstrated scale |
|---|---|---|
| Connection fan-out | Two application replicas on one VM | Distribute connection gateways across hosts/zones and load-test connection and egress capacity |
| Ball retrieval | Grouped, batched database queries + polling | Use a durable ordered log or coordinated hot-event cache while retaining committed replay |
| Delivery isolation | Virtual threads, session guards, slow-client limits | Bound per-connection queues, detect lag and disconnect/replay with controlled backpressure |
| Reconnect storm | Exponential backoff and database replay | Introduce jitter, rate limits, paginated recovery and cache frequently requested ranges |
| Simulator and workers | One active simulator by configuration | Add explicit distributed lease/election, idempotent jobs and failover |
| Shared storage | PostgreSQL and Redis on one VM | Add database capacity, replication/backup planning and separately secured resilient messaging |
| Fan actions | Some rate controls are instance-local | Distributed rate limiting, workload isolation and capacity planning |
| AI | Quota-aware shared usage and fallbacks | Keep AI off the realtime critical path, cache reusable work and size budgets independently |

For a ball event of size B bytes and N connected fans, the raw outgoing payload is approximately N × B bytes, excluding TLS/WebSocket overhead. At N = 100,000, each additional event or commentary message compounds egress. Increasing virtual-thread counts alone does not resolve that constraint.

Scale incrementally, instrument queue depths, database queries, message age, CPU, memory, open connections, egress and error rates, then run long-duration/reconnect/failure workloads. Verify consistency and measured latency at each step before promising a larger service-level objective.

## 13. Principal trade-offs

- Durable database recovery is more reliable than transient signals but introduces polling/query load.
- Redis accelerates multi-instance fan-out but is not an authoritative replay store.
- AI fallbacks keep the application usable, at the cost of lower text variety during quota exhaustion.
- Single-host multi-replica testing demonstrates application-level distribution, not zone redundancy.
- Browser-dependent bonus features are best-effort. The simulator simplifies professional cricket rules.
- Exact calibrated internet-facing one-way latency and very large client capacity remain unverified.
