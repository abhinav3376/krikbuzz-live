package com.krikbuzz.live.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
@Slf4j
@RequiredArgsConstructor
public class MatchWebSocketHandler
        extends TextWebSocketHandler {

    private final MatchSessionRegistry sessionRegistry;

    @Override
    public void afterConnectionEstablished(
            WebSocketSession session) {

        String matchId = (String) session.getAttributes()
                .get(MatchHandshakeInterceptor.MATCH_ID);

        long since = (Long) session.getAttributes()
                .get(MatchHandshakeInterceptor.SINCE);

        sessionRegistry.register(
                session,
                matchId,
                since
        );

        log.debug(
                "WebSocket connected: sessionId={}, matchId={}, since={}, matchClients={}, totalClients={}",
                session.getId(),
                matchId,
                since,
                sessionRegistry.getSessionCount(matchId),
                sessionRegistry.getTotalSessionCount()
        );
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        String matchId = removeSession(session);

        log.debug(
                "WebSocket disconnected: sessionId={}, matchId={}, status={}, totalClients={}",
                session.getId(),
                matchId,
                status,
                sessionRegistry.getTotalSessionCount()
        );
    }

    @Override
    public void handleTransportError(
            WebSocketSession session,
            Throwable exception) throws Exception {

        removeSession(session);

        log.warn(
                "WebSocket transport error: sessionId={}",
                session.getId(),
                exception
        );

        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    private String removeSession(
            WebSocketSession session) {

        String matchId = (String) session.getAttributes()
                .get(MatchHandshakeInterceptor.MATCH_ID);

        if (matchId != null) {
            sessionRegistry.unregister(
                    matchId,
                    session.getId()
            );
        }

        return matchId;
    }
}