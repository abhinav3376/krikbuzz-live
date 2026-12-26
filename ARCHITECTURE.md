# Krikbuzz Live – System Architecture

## 1. Project Overview

Krikbuzz Live is a real-time cricket match centre designed to deliver live ball-by-ball updates, scoreboards, AI-powered commentary, over predictions, leaderboards, and fan interaction.

The platform aims to provide a synchronized live cricket experience to multiple users simultaneously.

## 2. Technology Stack

### Frontend
- React.js
- Vite
- JavaScript
- Tailwind CSS

### Backend
- Java 21
- Spring Boot
- Spring Security
- Spring Data JPA
- Spring WebSocket

### Database
- PostgreSQL

### Real-Time Communication
- WebSocket
- STOMP (where appropriate)

### AI Integration
- Spring AI
- OpenRouter-compatible LLM provider
- Structured match data as the source of AI context

### Build and Deployment
- Maven
- Git and GitHub
- Docker
- Frontend and backend deployment

## 3. High-Level Architecture

The application follows a client-server architecture.

1. React provides the user interface.
2. Spring Boot exposes REST APIs for authentication, matches, predictions, chat, and AI questions.
3. WebSocket distributes live ball events to connected clients.
4. PostgreSQL stores users, matches, ball events, predictions, and chat messages.
5. The AI service generates grounded commentary and answers questions using stored match information.

## 4. Core Modules

### Authentication and Authorization
- User registration and login.
- JWT-based authentication.
- FAN and ADMIN roles.
- Server-side role validation.
- Admin-only match simulation.

### Live Match Centre
- Live scoreboard.
- Ball-by-ball commentary.
- Runs, wickets, overs and run rate.
- Persisted and sequential ball events.
- Match replay and reconnection support.

### Real-Time Engine
- WebSocket connection for live match updates.
- Match-specific subscriptions.
- Increasing sequence numbers for ball events.
- Reconnection using the last received sequence number.
- Replay of missed events.

### AI Predictions
- Predict the next over's run bucket.
- One prediction per fan per over.
- Prediction locking when the over starts.
- Prediction scoring after the over finishes.
- Leaderboard based on prediction accuracy.

### AI Commentary and Ask the Match
- Generate commentary for every ball.
- Answer questions using stored match data.
- Avoid unsupported statistics and invented facts.
- AI processing must never block live score updates.

### Fan Chat
- Real-time match-specific messaging.
- Rate limiting.
- AI-assisted moderation.
- Rejection of abusive messages.

## 5. Proposed API Structure

| Method | Endpoint | Purpose |
|---|---|---|
| GET | /api/health | Health check |
| POST | /api/auth/signup | Register user |
| POST | /api/auth/login | Login |
| GET | /api/matches | List matches |
| GET | /api/matches/{id}/balls?since={seq} | Retrieve missed balls |
| POST | /api/matches/{id}/predictions | Submit prediction |
| GET | /api/matches/{id}/leaderboard | Get leaderboard |
| POST | /api/matches/{id}/chat | Send chat message |
| POST | /api/matches/{id}/ask | Ask AI about match |
| POST | /api/matches/{id}/simulate | Admin-only simulation |

## 6. WebSocket Communication

Endpoint:

`/ws?matchId={id}&since={seq}`

Every new ball event will be distributed to connected clients.

Example event:

```json
{
  "type": "ball",
  "seq": 1,
  "over": 0,
  "ball": 1,
  "runs": 4,
  "wicket": false
}
```

The sequence number helps clients identify missing events and recover after reconnecting.

## 7. Initial Database Design

Proposed entities:

- User
- Match
- BallEvent
- Prediction
- Leaderboard
- ChatMessage
- AICommentary

Every ball event will have a unique sequence number within its match.

## 8. Engineering Principles

- Keep live score updates independent of AI processing.
- Persist events before broadcasting them.
- Ensure ordered event delivery.
- Prevent duplicate predictions.
- Enforce authentication and authorization on the server.
- Keep secrets and API keys outside the repository.
- Write unit and integration tests.
- Maintain clear separation between frontend, backend, and AI services.

## 9. Development Roadmap

1. Initialize frontend and backend projects.
2. Implement authentication and user roles.
3. Design database entities and repositories.
4. Implement match management and ball simulation.
5. Implement WebSocket live updates and reconnection.
6. Build prediction and leaderboard modules.
7. Integrate AI commentary and Ask the Match.
8. Implement fan chat and moderation.
9. Deploy, test, and optimize the application.

---

**Project:** Krikbuzz Live  
**Architecture:** React + Spring Boot + PostgreSQL + WebSocket + AI  
**Status:** Initial architecture and development planning

## Background Wicket Notifications

Optional background alerts use Web Push, VAPID authentication and AES128GCM encryption.

### Delivery flow

Ball processing -> PostgreSQL commit -> BallCommittedEvent -> Async executor -> Wicket detection -> Subscription lookup -> Encrypted Web Push -> Service worker -> Native notification.

### Security and reliability

- Authenticated subscription and unsubscribe endpoints.
- Explicit browser notification permission.
- HTTPS enforcement and trusted provider allowlist.
- Restricted FCM endpoint transformation.
- Redirect protection.
- Private keys excluded from version control.
- Bounded asynchronous notification processing.
- Expired subscription removal.
- Manual unsubscribe and explicit logout cleanup.

### Verification

- Background Windows notifications verified.
- Notification click navigation verified.
- Manual unsubscribe verified.
- Logout final state contained zero subscriptions.
- All 12 endpoint transformation tests passed.
- Full backend regression: 551 tests passed.

### Limitations

- Production push delivery remains unverified.
- Browser compatibility varies.
- Automatic session expiry does not guarantee cleanup.
- Push delivery is best effort.
