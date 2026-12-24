
package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.chat.dto.ChatMessageResponse;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;

@Component
@Slf4j
public class ChatDeliveryDispatcher {

    private static final int MAX_PENDING_DELIVERIES = 2048;

    private final MatchSessionRegistry sessionRegistry;
    private final ObjectMapper objectMapper;
    private final ExecutorService deliveryExecutor;

    private final Semaphore deliveryPermits =
            new Semaphore(MAX_PENDING_DELIVERIES);

    public ChatDeliveryDispatcher(
            MatchSessionRegistry sessionRegistry,
            ObjectMapper objectMapper,

            @Qualifier("webSocketDeliveryExecutor")
            ExecutorService deliveryExecutor) {

        this.sessionRegistry = sessionRegistry;
        this.objectMapper = objectMapper;
        this.deliveryExecutor = deliveryExecutor;
    }

    public void broadcast(ChatMessageResponse message) {

        String json;

        try {
            json = objectMapper.writeValueAsString(message);

        } catch (Exception exception) {

            log.error(
                    "Unable to serialize chat message: id={}",
                    message.id(),
                    exception
            );

            return;
        }

        for (MatchClientSession client :
                sessionRegistry.getSessions(message.matchId())) {

            if (!client.isOpen()) {

                sessionRegistry.unregister(
                        client.getMatchId(),
                        client.getSessionId()
                );

                continue;
            }

            scheduleDelivery(client, json);
        }
    }

    private void scheduleDelivery(
            MatchClientSession client,
            String json) {

        if (!deliveryPermits.tryAcquire()) {

            log.debug(
                    "Chat delivery capacity reached: sessionId={}",
                    client.getSessionId()
            );

            return;
        }

        try {

            deliveryExecutor.execute(() -> {

                try {
                    deliver(client, json);

                } finally {
                    deliveryPermits.release();
                }
            });

        } catch (RuntimeException exception) {

            deliveryPermits.release();

            if (!deliveryExecutor.isShutdown()) {

                log.warn(
                        "Unable to schedule chat delivery: sessionId={}",
                        client.getSessionId(),
                        exception
                );
            }
        }
    }

    private void deliver(
            MatchClientSession client,
            String json) {

        try {

            if (!client.isOpen()) {
                return;
            }

            client.getSession().sendMessage(
                    new TextMessage(json)
            );

        } catch (Exception exception) {

            log.warn(
                    "Chat delivery failed: sessionId={}, matchId={}",
                    client.getSessionId(),
                    client.getMatchId(),
                    exception
            );

            disconnect(client);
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
                    "Unable to close chat client: sessionId={}",
                    client.getSessionId(),
                    exception
            );
        }
    }
}
