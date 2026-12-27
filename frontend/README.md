# Krikbuzz Live frontend

The React 19 / TypeScript / Vite application is the user-facing match centre for Krikbuzz Live.

[Project README](../README.md) · [Architecture](../ARCHITECTURE.md)

## Development

Use Node.js 24 and npm. Start the Spring Boot backend on port 8080 first.

```sh
npm ci
npm run dev
```

The development server listens on port 5173 with strict port selection. Vite proxies REST requests under `/api` and native WebSocket connections under `/ws` to the local backend.

```sh
npm run lint
npm run build
npm run preview
```

The production Docker build embeds the generated `dist/` assets in the Spring Boot JAR. Use the deployed application or serve the built frontend in an appropriate secure context to validate PWA, offline and push behavior. The Vite preview command is useful for examining a frontend build; use the integrated application for end-to-end API and WebSocket tests.

## Structure

| Directory | Purpose |
|---|---|
| `src/api/` | Typed REST interfaces for the backend |
| `src/features/` | Scoreboard, authentication, predictions, leaderboard, chat, Ask, summaries, offline and notification UI |
| `src/hooks/` | Live connection and recovery, prediction and leaderboard state, speech recognition, offline caching |
| `src/context/` | Authentication context and provider |
| `src/storage/` | Offline scorecard persistence |
| `src/utils/` | Message validation, merge logic, session and notification helpers |
| `public/` | Web manifest, service worker and application icons |

The live match hook tracks last applied ball sequence, handles reconnect/replay and detects sequence gaps. Persisted scorecards are displayed as last-known data when offline. The build generates a versioned service worker precache manifest; Web Push and speech recognition depend on browser support and user permissions.

Do not store database credentials, JWT signing secrets, Gemini keys or VAPID private keys in frontend configuration. Those belong on the backend.
