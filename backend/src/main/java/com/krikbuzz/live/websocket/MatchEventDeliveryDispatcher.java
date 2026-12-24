
package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;

@Component
@Slf4j
public class MatchEventDeliveryDispatcher {

    private static final int MAX_PENDING_DELIVERIES = 2048;

    private final MatchSessionRegistry sessionRegistry;

    private final ObjectMapper objectMapper;

    private final ExecutorService deliveryExecutor;

    private final Semaphore deliveryPermits =
            new Semaphore(MAX_PENDING_DELIVERIES);

    public MatchEventDeliveryDispatcher(
            MatchSessionRegistry sessionRegistry,
            ObjectMapper objectMapper,
            @Qualifier("webSocketDeliveryExecutor")
            ExecutorService deliveryExecutor
    ) {

        this.sessionRegistry = sessionRegistry;
        this.objectMapper = objectMapper;
        this.deliveryExecutor = deliveryExecutor;
    }

    public void broadcast(
            String matchId,
            String eventType,
            Object payload
    ) {

        String json;

        try {

            json = objectMapper.writeValueAsString(payload);

        } catch (Exception exception) {

            log.error(
                    "Unable to serialize match event: matchId={}, type={}",
                    matchId,
                    eventType,
                    exception
            );

            return;
        }

        for (MatchClientSession client :
                sessionRegistry.getSessions(matchId)) {

            if (!client.isOpen()) {

                sessionRegistry.unregister(
                        client.getMatchId(),
                        client.getSessionId()
                );

                continue;
            }

            scheduleDelivery(
                    client,
                    eventType,
                    json
            );
        }
    }

    private void scheduleDelivery(
            MatchClientSession client,
            String eventType,
            String json
    ) {

        if (!deliveryPermits.tryAcquire()) {

            log.debug(
                    "Match event delivery capacity reached: sessionId={}, type={}",
                    client.getSessionId(),
                    eventType
            );

            return;
        }

        try {

            deliveryExecutor.execute(() -> {

                try {

                    deliver(
                            client,
                            eventType,
                            json
                    );

                } finally {

                    deliveryPermits.release();
                }
            });

        } catch (RuntimeException exception) {

            deliveryPermits.release();

            if (!deliveryExecutor.isShutdown()) {

                log.warn(
                        "Unable to schedule match event: sessionId={}, type={}",
                        client.getSessionId(),
                        eventType,
                        exception
                );
            }
        }
    }

    private void deliver(
            MatchClientSession client,
            String eventType,
            String json
    ) {

        try {

            if (!client.isOpen()) {

                return;
            }

            client.getSession().sendMessage(
                    new TextMessage(json)
            );

        } catch (Exception exception) {

            log.warn(
                    "Match event delivery failed: sessionId={}, matchId={}, type={}",
                    client.getSessionId(),
                    client.getMatchId(),
                    eventType,
                    exception
            );

            disconnect(client);
        }
    }

    private void disconnect(
            MatchClientSession client
    ) {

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
                    "Unable to close match client: sessionId={}",
                    client.getSessionId(),
                    exception
            );
        }
    }
}
