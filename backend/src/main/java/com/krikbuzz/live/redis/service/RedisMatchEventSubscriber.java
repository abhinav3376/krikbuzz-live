package com.krikbuzz.live.redis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.redis.dto.DistributedMatchEvent;
import com.krikbuzz.live.websocket.BallDeliveryDispatcher;
import com.krikbuzz.live.websocket.MatchEventDeliveryDispatcher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class RedisMatchEventSubscriber implements MessageListener {

    private static final int MAX_MESSAGE_BYTES = 65536;

    private static final Set<String> PAYLOAD_EVENTS = Set.of(
            "chat",
            "commentary",
            "innings_summary"
    );

    private final ObjectMapper objectMapper;
    private final RedisInstanceIdentity identity;
    private final BallDeliveryDispatcher ballDispatcher;
    private final MatchEventDeliveryDispatcher eventDispatcher;

    @Override
    public void onMessage(Message message, byte[] pattern) {

        try {

            byte[] body = message.getBody();

            if (body.length == 0
                    || body.length > MAX_MESSAGE_BYTES) {
                return;
            }

            DistributedMatchEvent event =
                    objectMapper.readValue(
                            body,
                            DistributedMatchEvent.class
                    );

            if (event == null
                    || event.version() != 1
                    || event.originInstanceId() == null
                    || event.originInstanceId().isBlank()
                    || identity.getInstanceId().equals(
                            event.originInstanceId())
                    || event.matchId() == null
                    || !event.matchId().matches(
                            "[A-Za-z0-9_-]{1,64}")
                    || event.eventType() == null) {

                return;
            }

            if ("ball".equals(event.eventType())) {

                if (event.sequence() != null
                        && event.sequence() > 0) {

                    ballDispatcher.requestDispatch();

                    log.debug(
                            "Remote ball signal received: matchId={}, seq={}",
                            event.matchId(),
                            event.sequence()
                    );
                }

                return;
            }

            if (!PAYLOAD_EVENTS.contains(event.eventType())) {
                return;
            }

            JsonNode payload = event.payload();

            if (payload == null
                    || !payload.isObject()
                    || !event.matchId().equals(
                            payload.path("matchId").asText())
                    || !event.eventType().equals(
                            payload.path("type").asText())) {

                return;
            }

            eventDispatcher.broadcastLocal(
                    event.matchId(),
                    event.eventType(),
                    objectMapper.writeValueAsString(payload)
            );

            log.debug(
                    "Remote match event received: matchId={}, type={}",
                    event.matchId(),
                    event.eventType()
            );

        } catch (Exception exception) {

            log.warn(
                    "Redis event rejected: reason={}",
                    exception.getClass().getSimpleName()
            );
        }
    }
}
