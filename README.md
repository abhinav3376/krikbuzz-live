
# Krikbuzz Live

A real-time cricket match centre with AI-powered insights, live ball-by-ball updates, predictions, leaderboards and fan interaction.

## Project Overview

Krikbuzz Live is a full-stack cricket platform designed to deliver a synchronized and interactive match experience. Fans can follow live scores, receive instant ball-by-ball updates, predict upcoming overs and interact with other fans.

The platform focuses on low-latency communication, reliable data persistence, seamless reconnection and grounded AI-powered insights.

## Features

### Implemented

- Persistent cricket scoring engine
- Automated, continuously running demo match simulator
- Live score and ball-by-ball REST APIs
- Real-time WebSocket streaming
- Automatic innings and match cycle transitions
- Cricket scoring with wickets, extras, strike rotation and run rate calculation
- Persistent and monotonically increasing ball sequence numbers
- Ordered historical replay after reconnection
- Transaction-aware WebSocket broadcasting
- Match-specific WebSocket session management
- Virtual-thread-based concurrent message delivery
- Slow-client send timeout configuration
- PostgreSQL database persistence
- Flyway database migrations
- Automated unit and integration testing

### Upcoming

- JWT authentication and role-based authorization
- Over prediction system
- Real-time prediction leaderboard
- Real-time fan chat
- AI-powered chat moderation
- AI-generated ball commentary
- Grounded AI-powered Ask the Match
- AI-generated innings summaries
- Responsive React frontend
- Cloud deployment
- Redis-based distributed WebSocket scaling

## Technology Stack

| Component | Technology | Status |
|---|---|---|
| Frontend | React.js, Vite | Planned |
| Backend | Java 21, Spring Boot 3.5.16 | Implemented |
| Database | PostgreSQL 18.4 | Implemented |
| ORM | Spring Data JPA, Hibernate | Implemented |
| Database Migration | Flyway 11.20.0 | Implemented |
| Security | Spring Security, JWT | In progress |
| Real-time Communication | Native WebSocket | Implemented |
| Concurrency | Java Virtual Threads | Implemented |
| AI Integration | Spring AI, OpenRouter | Planned |
| Distributed Messaging | Redis Pub/Sub | Planned |
| Testing | JUnit 5, Spring Boot Test, Mockito | Implemented |
| Build Tool | Maven | Implemented |
| Version Control | Git, GitHub | Implemented |

## System Architecture

The backend follows a modular monolithic architecture with transaction-aware, event-driven WebSocket communication.

```text
                  React Frontend (Planned)
                            |
                    REST / WebSocket
                            |
                  Spring Boot Backend
                            |
        +-------------------+-------------------+
        |                   |                   |
    REST APIs         WebSocket Hub       Match Simulator
        |                   |                   |
        |            Delivery Dispatcher        |
        |                   |                   |
        +----------- Match Services ------------+
                            |
                    Cricket Scoring Engine
                            |
                    Spring Data JPA
                            |
                       PostgreSQL
```

PostgreSQL acts as the authoritative source of match data. Ball events are made available to WebSocket clients only after successful database transactions.

## Real-Time Delivery Architecture

```text
Match Simulator
       |
Ball Processing Service
       |
Cricket Scoring Engine
       |
PostgreSQL Transaction
       |
Successful Commit
       |
After-Commit Event
       |
WebSocket Delivery Dispatcher
       |
Concurrent Client Delivery
       |
Connected Fans
```

### Reliability Mechanisms

- Database-level concurrency control
- Transaction rollback isolation
- Persistent ball sequence numbers
- Ordered historical replay
- Duplicate and sequence-gap prevention within a connection
- Bounded database retrieval batches
- Independent simulator and WebSocket executors
- Per-client delivery coordination
- Virtual-thread-based concurrent delivery
- Configured slow-client send timeout
- Periodic database polling as a recovery mechanism

## WebSocket Performance Benchmark

The real-time delivery system has been validated using automated Spring Boot integration tests with actual WebSocket connections and PostgreSQL persistence.

### Benchmark Results

| Metric | Result |
|---|---:|
| Concurrent WebSocket clients | 50 |
| Ball deliveries | 20 |
| Expected messages | 1,000 |
| Successfully delivered messages | 1,000 |
| Delivery success rate | 100% |
| Minimum latency | 20.72 ms |
| Average latency | 30.76 ms |
| Median latency | 28.35 ms |
| P95 latency | 35.66 ms |
| P99 latency | 95.97 ms |
| Maximum latency | 96.71 ms |
| Missing messages | 0 |
| Duplicate messages observed | 0 |
| Out-of-order messages | 0 |

**Performance target:** Deliver live ball updates to 50 concurrent clients within 1,000 milliseconds.

**Benchmark result:** Passed, with a maximum measured latency of 96.71 milliseconds.

### Benchmark Environment

- Java 21
- Spring Boot 3.5.16
- PostgreSQL 18.4
- Single backend instance
- Local WebSocket connections
- Automated integration testing

The measured latency includes ball processing, database transaction commit, event notification, WebSocket transmission and client-side message retrieval.

These results represent local integration testing and do not establish production network latency or distributed scalability.

## API Endpoints

### Implemented Endpoints

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/health` | Application health check |
| GET | `/actuator/health` | Application and infrastructure health |
| GET | `/api/matches` | Retrieve available matches and live scores |
| GET | `/api/matches/{id}/balls?since={seq}` | Retrieve missed ball events |
| WebSocket | `/ws?matchId={id}&since={seq}` | Live ball streaming and historical replay |

### Planned Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/signup` | Register a fan account |
| POST | `/api/auth/login` | Authenticate and issue JWT |
| POST | `/api/matches/{id}/predictions` | Submit an over prediction |
| GET | `/api/matches/{id}/leaderboard` | Retrieve prediction leaderboard |
| POST | `/api/matches/{id}/chat` | Submit a moderated chat message |
| POST | `/api/matches/{id}/ask` | Ask match-related questions |
| POST | `/api/matches/{id}/simulate` | Admin-controlled match simulation |

## Database Design

The current database schema includes eight core application tables.

| Table | Purpose |
|---|---|
| `users` | User accounts and roles |
| `matches` | Match metadata and sequence tracking |
| `match_cycles` | Individual match simulation cycles |
| `players` | Team and player information |
| `innings` | Innings scores and playing state |
| `overs` | Over-level scoring and prediction lifecycle |
| `balls` | Persistent ball-by-ball delivery history |
| `predictions` | User predictions and awarded points |

Database schema changes are managed through version-controlled Flyway migrations.

The database uses primary keys, foreign keys, unique constraints, check constraints and indexes to maintain data integrity.

## Demo Match

The application automatically initializes a persistent demonstration match.

| Property | Value |
|---|---|
| Match ID | `demo` |
| Team A | India |
| Team B | Australia |
| Format | T20 |
| Players | 22 |
| Overs per innings | 20 |
| Configured simulation interval | 2 seconds |
| Simulation mode | Continuous |

The simulator automatically progresses through overs, innings and match cycles while preserving historical ball data and sequence continuity across application restarts.

## Project Structure

```text
krikbuzz-live/
├── backend/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/krikbuzz/live/
│   │   │   │   ├── common/
│   │   │   │   ├── config/
│   │   │   │   ├── match/
│   │   │   │   │   ├── controller/
│   │   │   │   │   ├── dto/
│   │   │   │   │   ├── entity/
│   │   │   │   │   ├── event/
│   │   │   │   │   ├── repository/
│   │   │   │   │   ├── scoring/
│   │   │   │   │   ├── service/
│   │   │   │   │   └── simulator/
│   │   │   │   ├── websocket/
│   │   │   │   └── KrikbuzzLiveApplication.java
│   │   │   └── resources/
│   │   │       ├── db/migration/
│   │   │       └── application.properties
│   │   └── test/
│   │       ├── java/
│   │       └── resources/
│   ├── pom.xml
│   └── .gitignore
├── README.md
├── ARCHITECTURE.md
└── .gitignore
```

The frontend module will be introduced during frontend development.

## Getting Started

### Prerequisites

- Java Development Kit 21
- Apache Maven
- PostgreSQL
- Git
- IntelliJ IDEA or another Java-compatible IDE

### 1. Clone the Repository

```bash
git clone https://github.com/abhinav3376/krikbuzz-live.git
cd krikbuzz-live/backend
```

### 2. Create the Databases

Execute the following commands in PostgreSQL:

```sql
CREATE DATABASE "Krikbuzz";
CREATE DATABASE krikbuzz_test;
```

The application and integration tests use separate databases.

### 3. Configure Environment Variables

| Variable | Description |
|---|---|
| `DB_URL` | Main PostgreSQL JDBC connection URL |
| `DB_USERNAME` | Main database username |
| `DB_PASSWORD` | Main database password |
| `TEST_DB_USERNAME` | Test database username |
| `TEST_DB_PASSWORD` | Test database password |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile |

Example configuration using Windows PowerShell:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/Krikbuzz"
$env:DB_USERNAME="postgres"
$env:DB_PASSWORD="your_database_password"
$env:TEST_DB_USERNAME="postgres"
$env:TEST_DB_PASSWORD="your_test_database_password"
```

Database credentials and private configuration files must not be committed to GitHub.

### 4. Start the Backend

```bash
mvn spring-boot:run
```

The backend runs at:

```text
http://localhost:8080
```

Flyway automatically applies the required database migrations.

### 5. Verify the Application

Application health:

```text
http://localhost:8080/api/health
```

Expected response:

```json
{
  "status": "ok"
}
```

Retrieve live matches:

```text
http://localhost:8080/api/matches
```

Retrieve ball history:

```text
http://localhost:8080/api/matches/demo/balls?since=0
```

Connect to the WebSocket stream:

```text
ws://localhost:8080/ws?matchId=demo&since=0
```

## Testing

The project includes automated unit, integration, concurrency, transaction rollback and WebSocket performance tests.

Run the complete test suite:

```bash
mvn clean test
```

### Current Test Results

| Test Category | Tests Passed |
|---|---:|
| Health Controller | 2 |
| HTTP Security | 6 |
| Match REST APIs | 11 |
| Database Initialization | 7 |
| Cricket Scoring Engine | 20 |
| Ball Processing | 10 |
| Concurrent Ball Processing | 2 |
| WebSocket Handshake | 13 |
| WebSocket Delivery and Performance | 11 |
| **Total** | **82** |

```text
Tests run: 82
Failures: 0
Errors: 0
Skipped: 0

BUILD SUCCESS
```

### Verified Scenarios

- Cricket scoring and extras calculation
- Innings and over transitions
- Database initialization and persistence
- Concurrent ball processing
- Transaction rollback
- WebSocket handshake validation
- Live ball delivery
- Historical replay
- Reconnection and catch-up
- Multi-batch replay
- Concurrent replay and live delivery
- Duplicate prevention
- Match isolation
- Disconnected session cleanup
- Uncommitted and rolled-back ball isolation
- 50-client sub-second message delivery

## Development Roadmap

| Phase | Module | Status |
|---|---|---|
| 1 | Project Setup and GitHub Integration | Completed |
| 2 | Database Foundation | Completed |
| 3 | Cricket Scoring Engine and Simulator | Completed |
| 4 | Real-Time WebSocket Streaming and Replay | Completed |
| 5 | JWT Authentication and Authorization | Next |
| 6 | Predictions and Leaderboard | Planned |
| 7 | Real-Time Chat and Moderation | Planned |
| 8 | AI Commentary and Grounded Q&A | Planned |
| 9 | Frontend Development and Integration | Planned |
| 10 | Final Testing and Cloud Deployment | Planned |
| 11 | Redis-Based Distributed Scaling | Planned |

## Engineering Principles

- Database-first consistency
- Transaction-safe event broadcasting
- Separation of concerns
- Modular backend architecture
- Server-side validation and authorization
- Reliable reconnection and recovery
- Low-latency communication
- Automated regression testing
- Secure configuration management
- Grounded AI responses based on stored match data

## Current Limitations

- The current backend runs as a single instance.
- Distributed WebSocket scaling is not yet implemented.
- Production network performance has not yet been benchmarked.
- Slow-client timeout behaviour requires dedicated load testing.
- Authentication, predictions, chat, AI features and frontend integration remain under development.
- The scoring simulator uses simplified cricket rules and does not yet cover every professional cricket scenario.

## Project Goal

Build a reliable, responsive and scalable real-time cricket platform that combines live match experiences, interactive fan engagement and trustworthy AI-powered insights.

---

**Current Development Status:** Phase 4 implementation completed — Real-Time WebSocket Streaming and Replay.

**Next Milestone:** Phase 5 — JWT Authentication and Authorization.
