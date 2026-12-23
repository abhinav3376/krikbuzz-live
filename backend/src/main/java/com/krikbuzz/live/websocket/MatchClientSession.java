package com.krikbuzz.live.websocket;

import jakarta.websocket.Session;

import lombok.Getter;

import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.adapter.standard.StandardWebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Getter
public final class MatchClientSession {

    private static final int SEND_TIME_LIMIT_MS = 5000;

    private static final int BUFFER_SIZE_LIMIT =
            256 * 1024;

    private static final String BLOCKING_SEND_TIMEOUT =
            "org.apache.tomcat.websocket.BLOCKING_SEND_TIMEOUT";

    private final String sessionId;
    private final String matchId;
    private final WebSocketSession session;
    private final AtomicLong lastSentSequence;

    private final AtomicBoolean deliveryInProgress =
            new AtomicBoolean(false);

    public MatchClientSession(
            WebSocketSession session,
            String matchId,
            long since) {

        this.sessionId = session.getId();
        this.matchId = matchId;

        configureSendTimeout(session);

        this.session = new ConcurrentWebSocketSessionDecorator(
                session,
                SEND_TIME_LIMIT_MS,
                BUFFER_SIZE_LIMIT
        );

        this.lastSentSequence = new AtomicLong(since);
    }

    private void configureSendTimeout(
            WebSocketSession session) {

        if (session instanceof StandardWebSocketSession standardSession) {

            Session nativeSession =
                    standardSession.getNativeSession();

            nativeSession.getUserProperties().put(
                    BLOCKING_SEND_TIMEOUT,
                    (long) SEND_TIME_LIMIT_MS
            );
        }
    }

    public long getLastSentSequence() {

        return lastSentSequence.get();
    }

    public boolean tryStartDelivery() {

        return deliveryInProgress.compareAndSet(
                false,
                true
        );
    }

    public void finishDelivery() {

        deliveryInProgress.set(false);
    }

    public boolean isDeliveryInProgress() {

        return deliveryInProgress.get();
    }

    public void advanceSequence(long sequence) {

        long previous = lastSentSequence.get();

        if (sequence != previous + 1) {

            throw new IllegalStateException(
                    "Unexpected sequence: " + sequence
                            + ", expected: " + (previous + 1)
            );
        }

        if (!lastSentSequence.compareAndSet(
                previous,
                sequence)) {

            throw new IllegalStateException(
                    "Concurrent sequence modification"
            );
        }
    }

    public boolean isOpen() {

        return session.isOpen();
    }
}