package com.krikbuzz.live.websocket;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class MatchSessionRegistry {

    private final ConcurrentMap<
            String,
            ConcurrentMap<String, MatchClientSession>
            > sessionsByMatch = new ConcurrentHashMap<>();

    public MatchClientSession register(
            WebSocketSession session,
            String matchId,
            long since) {

        MatchClientSession client =
                new MatchClientSession(
                        session,
                        matchId,
                        since
                );

        sessionsByMatch.compute(
                matchId,
                (id, sessions) -> {

                    if (sessions == null) {
                        sessions = new ConcurrentHashMap<>();
                    }

                    sessions.put(
                            client.getSessionId(),
                            client
                    );

                    return sessions;
                }
        );

        return client;
    }

    public void unregister(
            String matchId,
            String sessionId) {

        sessionsByMatch.computeIfPresent(
                matchId,
                (id, sessions) -> {

                    sessions.remove(sessionId);

                    return sessions.isEmpty()
                            ? null
                            : sessions;
                }
        );
    }

    public List<MatchClientSession> getSessions(
            String matchId) {

        var sessions = sessionsByMatch.get(matchId);

        if (sessions == null) {
            return List.of();
        }

        return List.copyOf(sessions.values());
    }

    public Set<String> getActiveMatchIds() {
        return Set.copyOf(sessionsByMatch.keySet());
    }

    public int getSessionCount(String matchId) {

        var sessions = sessionsByMatch.get(matchId);

        return sessions == null
                ? 0
                : sessions.size();
    }

    public int getTotalSessionCount() {

        return sessionsByMatch.values()
                .stream()
                .mapToInt(sessions -> sessions.size())
                .sum();
    }
}