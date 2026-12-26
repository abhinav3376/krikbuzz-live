package com.krikbuzz.live.redis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.redis.dto.DistributedMatchEvent;
import com.krikbuzz.live.websocket.BallDeliveryDispatcher;
import com.krikbuzz.live.websocket.MatchEventDeliveryDispatcher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.Message;

import static org.mockito.Mockito.*;

class RedisMatchEventSubscriberTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private RedisInstanceIdentity identity;
    private BallDeliveryDispatcher ballDispatcher;
    private MatchEventDeliveryDispatcher eventDispatcher;
    private RedisMatchEventSubscriber subscriber;

    @BeforeEach
    void setUp() {

        identity = new RedisInstanceIdentity();

        ballDispatcher = mock(BallDeliveryDispatcher.class);

        eventDispatcher = mock(MatchEventDeliveryDispatcher.class);

        subscriber = new RedisMatchEventSubscriber(
                mapper,
                identity,
                ballDispatcher,
                eventDispatcher
        );
    }

    private void receive(DistributedMatchEvent event)
            throws Exception {

        Message message = mock(Message.class);

        when(message.getBody()).thenReturn(
                mapper.writeValueAsBytes(event)
        );

        subscriber.onMessage(message, null);
    }

    private JsonNode payload(String type, String matchId) {

        return mapper.createObjectNode()
                .put("type", type)
                .put("matchId", matchId);
    }

    @Test
    void remoteBallRequestsDatabaseDispatch() throws Exception {

        receive(new DistributedMatchEvent(
                1, "remote", "demo", "ball", 42L, null
        ));

        verify(ballDispatcher).requestDispatch();

        verifyNoInteractions(eventDispatcher);
    }

    @Test
    void ownBallEventIsIgnored() throws Exception {

        receive(new DistributedMatchEvent(
                1, identity.getInstanceId(),
                "demo", "ball", 42L, null
        ));

        verifyNoInteractions(ballDispatcher, eventDispatcher);
    }

    @Test
    void remoteChatUsesLocalBroadcastOnly() throws Exception {

        JsonNode data = payload("chat", "demo");

        receive(new DistributedMatchEvent(
                1, "remote", "demo", "chat", null, data
        ));

        verify(eventDispatcher).broadcastLocal(
                "demo", "chat", mapper.writeValueAsString(data)
        );

        verifyNoMoreInteractions(eventDispatcher);
        verifyNoInteractions(ballDispatcher);
    }

    @Test
    void ownChatEventIsIgnored() throws Exception {

        receive(new DistributedMatchEvent(
                1, identity.getInstanceId(),
                "demo", "chat", null, payload("chat", "demo")
        ));

        verifyNoInteractions(ballDispatcher, eventDispatcher);
    }

    @Test
    void unsupportedVersionIsIgnored() throws Exception {

        receive(new DistributedMatchEvent(
                2, "remote", "demo", "ball", 42L, null
        ));

        verifyNoInteractions(ballDispatcher, eventDispatcher);
    }

    @Test
    void invalidSequenceIsIgnored() throws Exception {

        receive(new DistributedMatchEvent(
                1, "remote", "demo", "ball", -1L, null
        ));

        verifyNoInteractions(ballDispatcher, eventDispatcher);
    }

    @Test
    void mismatchedPayloadMatchIsIgnored() throws Exception {

        receive(new DistributedMatchEvent(
                1, "remote", "demo", "chat", null,
                payload("chat", "another-match")
        ));

        verifyNoInteractions(ballDispatcher, eventDispatcher);
    }

    @Test
    void unsupportedEventTypeIsIgnored() throws Exception {

        receive(new DistributedMatchEvent(
                1, "remote", "demo", "unknown", null,
                payload("unknown", "demo")
        ));

        verifyNoInteractions(ballDispatcher, eventDispatcher);
    }
}
