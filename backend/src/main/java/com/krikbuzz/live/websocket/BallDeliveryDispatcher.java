package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.match.dto.BallResponse;
import com.krikbuzz.live.match.service.MatchQueryService;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@Slf4j
public class BallDeliveryDispatcher {

    private static final int BATCH_SIZE = 128;
    private static final long POLL_INTERVAL_MS = 100;

    private final MatchSessionRegistry sessionRegistry;
    private final MatchQueryService matchQueryService;
    private final ObjectMapper objectMapper;

    private final ExecutorService deliveryExecutor;
    private final ScheduledExecutorService dispatcherExecutor;

    private final AtomicBoolean dispatchRequested =
            new AtomicBoolean(false);

    private ScheduledFuture<?> pollingTask;

    public BallDeliveryDispatcher(
            MatchSessionRegistry sessionRegistry,
            MatchQueryService matchQueryService,
            ObjectMapper objectMapper,

            @Qualifier("webSocketDeliveryExecutor")
            ExecutorService deliveryExecutor,

            @Qualifier("webSocketDispatcherExecutor")
            ScheduledExecutorService dispatcherExecutor) {

        this.sessionRegistry = sessionRegistry;
        this.matchQueryService = matchQueryService;
        this.objectMapper = objectMapper;
        this.deliveryExecutor = deliveryExecutor;
        this.dispatcherExecutor = dispatcherExecutor;
    }

    @PostConstruct
    public void start() {

        pollingTask = dispatcherExecutor.scheduleWithFixedDelay(
                this::dispatchSafely,
                0,
                POLL_INTERVAL_MS,
                TimeUnit.MILLISECONDS
        );

        log.info("WebSocket ball delivery dispatcher started");
    }

    @PreDestroy
    public void stop() {

        if (pollingTask != null) {
            pollingTask.cancel(true);
        }

        log.info("WebSocket ball delivery dispatcher stopped");
    }

    public void requestDispatch() {

        if (!dispatchRequested.compareAndSet(false, true)) {
            return;
        }

        try {

            dispatcherExecutor.execute(() -> {

                dispatchRequested.set(false);
                dispatchSafely();
            });

        } catch (RuntimeException exception) {

            dispatchRequested.set(false);

            if (!dispatcherExecutor.isShutdown()) {
                log.warn("Unable to schedule ball dispatch",
                        exception);
            }
        }
    }

    private void dispatchSafely() {

        try {

            for (String matchId :
                    sessionRegistry.getActiveMatchIds()) {

                try {
                    dispatchMatch(matchId);
                } catch (Exception exception) {

                    log.error(
                            "Ball dispatch failed: matchId={}",
                            matchId,
                            exception
                    );
                }
            }

        } catch (Exception exception) {

            log.error("WebSocket dispatch cycle failed",
                    exception);
        }
    }

    private void dispatchMatch(String matchId) {

        Map<Long, List<MatchClientSession>> groups =
                new TreeMap<>(
                        java.util.Comparator.reverseOrder()
                );

        for (MatchClientSession client :
                sessionRegistry.getSessions(matchId)) {

            if (!client.isOpen()) {

                sessionRegistry.unregister(
                        matchId,
                        client.getSessionId()
                );

                continue;
            }

            if (client.isDeliveryInProgress()) {
                continue;
            }

            groups.computeIfAbsent(
                    client.getLastSentSequence(),
                    sequence -> new ArrayList<>()
            ).add(client);
        }

        for (Map.Entry<Long, List<MatchClientSession>> entry :
                groups.entrySet()) {

            long since = entry.getKey();

            List<BallResponse> balls =
                    matchQueryService.getBallBatch(
                            matchId,
                            since,
                            BATCH_SIZE
                    );

            if (balls.isEmpty()) {
                continue;
            }

            List<OutboundBall> messages =
                    serializeBalls(balls);

            for (MatchClientSession client : entry.getValue()) {

                scheduleDelivery(client, since, messages);
            }
        }
    }

    private List<OutboundBall> serializeBalls(
            List<BallResponse> balls) {

        List<OutboundBall> messages =
                new ArrayList<>(balls.size());

        for (BallResponse ball : balls) {

            try {

                messages.add(
                        new OutboundBall(
                                ball.seq(),
                                objectMapper.writeValueAsString(ball)
                        )
                );

            } catch (Exception exception) {

                throw new IllegalStateException(
                        "Unable to serialize ball: " + ball.seq(),
                        exception
                );
            }
        }

        return List.copyOf(messages);
    }

    private void scheduleDelivery(
            MatchClientSession client,
            long expectedSequence,
            List<OutboundBall> messages) {

        if (!client.tryStartDelivery()) {
            return;
        }

        if (client.getLastSentSequence() != expectedSequence
                || !client.isOpen()) {

            client.finishDelivery();
            return;
        }

        try {

            deliveryExecutor.execute(
                    () -> deliver(client, messages)
            );

        } catch (RuntimeException exception) {

            client.finishDelivery();

            if (!deliveryExecutor.isShutdown()) {
                log.warn(
                        "Unable to schedule client delivery: {}",
                        client.getSessionId(),
                        exception
                );
            }
        }
    }

    private void deliver(
            MatchClientSession client,
            List<OutboundBall> messages) {

        try {

            for (OutboundBall message : messages) {

                if (!client.isOpen()) {
                    return;
                }

                long expected =
                        client.getLastSentSequence() + 1;

                if (message.sequence() != expected) {

                    throw new IllegalStateException(
                            "Sequence gap: expected " + expected
                                    + ", received "
                                    + message.sequence()
                    );
                }

                client.getSession().sendMessage(
                        new TextMessage(message.json())
                );

                client.advanceSequence(message.sequence());
            }

        } catch (Exception exception) {

            log.warn(
                    "Client delivery failed: sessionId={}, matchId={}",
                    client.getSessionId(),
                    client.getMatchId(),
                    exception
            );

            disconnect(client);

        } finally {

            client.finishDelivery();
        }
    }

    private void disconnect(MatchClientSession client) {

        sessionRegistry.unregister(
                client.getMatchId(),
                client.getSessionId()
        );

        try {

            if (client.isOpen()) {

                client.getSession().close(
                        CloseStatus.SERVER_ERROR
                );
            }

        } catch (Exception exception) {

            log.debug(
                    "Unable to close session: {}",
                    client.getSessionId(),
                    exception
            );
        }
    }

    private record OutboundBall(
            long sequence,
            String json) {
    }
}