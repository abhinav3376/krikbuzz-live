
package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.krikbuzz.live.auth.entity.User;
import com.krikbuzz.live.auth.repository.UserRepository;
import com.krikbuzz.live.auth.service.JwtService;

import com.krikbuzz.live.chat.dto.ChatMessageResponse;
import com.krikbuzz.live.chat.moderation.ModerationDecision;
import com.krikbuzz.live.chat.moderation.ModerationService;
import com.krikbuzz.live.chat.service.ChatPersistenceService;

import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.repository.*;
import com.krikbuzz.live.match.scoring.DeliveryOutcome;
import com.krikbuzz.live.match.service.BallProcessingService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("test")
class ChatWebSocketIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchCycleRepository matchCycleRepository;

    @Autowired
    private InningsRepository inningsRepository;

    @Autowired
    private OverRepository overRepository;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ChatPersistenceService chatPersistenceService;

    @Autowired
    private BallProcessingService ballProcessingService;

    @Autowired
    private MatchSessionRegistry sessionRegistry;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ModerationService moderationService;

    private HttpClient httpClient;

    private String matchId;

    private User user;

    private String token;

    private final List<String> createdMatches =
            new ArrayList<>();

    private final List<WebSocket> sockets =
            new ArrayList<>();

    @BeforeEach
    void setUp() {

        httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        matchId = createMatch();

        user = userRepository.saveAndFlush(
                new User(
                        "WebSocket Chat Fan",
                        "ws-chat-" + UUID.randomUUID()
                                + "@example.com",
                        passwordEncoder.encode(
                                "TestPassword@123"
                        )
                )
        );

        token = jwtService.generateToken(user);

        when(moderationService.moderate(anyString()))
                .thenReturn(ModerationDecision.allow());
    }

    private String createMatch() {

        String id = "ws-chat-" + UUID.randomUUID();

        transactionTemplate.executeWithoutResult(status -> {

            Match match = new Match(
                    id,
                    "India",
                    "Australia",
                    20
            );

            match.start();

            matchRepository.saveAndFlush(match);

            List<Player> players = new ArrayList<>();

            for (char side : new char[]{'A', 'B'}) {

                for (int i = 0; i < 11; i++) {

                    PlayerRole role = i < 6
                            ? PlayerRole.BATTER
                            : PlayerRole.BOWLER;

                    players.add(
                            new Player(
                                    id,
                                    "Player-" + side + "-" + i,
                                    side,
                                    role
                            )
                    );
                }
            }

            playerRepository.saveAllAndFlush(players);

            MatchCycle cycle =
                    matchCycleRepository.saveAndFlush(
                            new MatchCycle(id, 1)
                    );

            Innings first =
                    new Innings(cycle.getId(), 1, 'A');

            first.start();

            inningsRepository.saveAndFlush(first);

            inningsRepository.saveAndFlush(
                    new Innings(cycle.getId(), 2, 'B')
            );

            overRepository.saveAndFlush(
                    new Over(first.getId(), 1)
            );
        });

        createdMatches.add(id);

        return id;
    }

    @AfterEach
    void cleanUp() {

        for (WebSocket socket : sockets) {
            socket.abort();
        }

        try {

            transactionTemplate.executeWithoutResult(status -> {

                for (String id : createdMatches) {

                    jdbcTemplate.update(
                            "DELETE FROM chat_messages WHERE match_id = ?",
                            id
                    );

                    jdbcTemplate.update(
                            "DELETE FROM balls WHERE match_id = ?",
                            id
                    );

                    jdbcTemplate.update("""
                            DELETE FROM predictions
                            WHERE over_id IN (
                                SELECT o.id
                                FROM overs o
                                JOIN innings i
                                    ON o.innings_id = i.id
                                JOIN match_cycles c
                                    ON i.cycle_id = c.id
                                WHERE c.match_id = ?
                            )
                            """, id);

                    jdbcTemplate.update("""
                            DELETE FROM overs
                            WHERE innings_id IN (
                                SELECT i.id
                                FROM innings i
                                JOIN match_cycles c
                                    ON i.cycle_id = c.id
                                WHERE c.match_id = ?
                            )
                            """, id);

                    jdbcTemplate.update("""
                            DELETE FROM innings
                            WHERE cycle_id IN (
                                SELECT id
                                FROM match_cycles
                                WHERE match_id = ?
                            )
                            """, id);

                    jdbcTemplate.update(
                            "DELETE FROM match_cycles WHERE match_id = ?",
                            id
                    );

                    jdbcTemplate.update(
                            "DELETE FROM players WHERE match_id = ?",
                            id
                    );

                    jdbcTemplate.update(
                            "DELETE FROM matches WHERE id = ?",
                            id
                    );
                }

                if (user != null) {

                    jdbcTemplate.update(
                            "DELETE FROM users WHERE id = ?",
                            user.getId()
                    );
                }
            });

        } finally {

            if (httpClient != null) {
                httpClient.shutdownNow();
            }
        }
    }

    private TestClient connect(
            String id,
            long since) throws Exception {

        MessageListener listener = new MessageListener();

        WebSocket socket = httpClient
                .newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .buildAsync(
                        URI.create(
                                "ws://localhost:" + port
                                        + "/ws?matchId=" + id
                                        + "&since=" + since
                        ),
                        listener
                )
                .get(10, TimeUnit.SECONDS);

        sockets.add(socket);

        return new TestClient(socket, listener);
    }

    private void awaitSessionCount(
            String id,
            int expected) throws Exception {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(5);

        while (System.nanoTime() < deadline) {

            if (sessionRegistry.getSessionCount(id)
                    == expected) {
                return;
            }

            Thread.sleep(20);
        }

        assertEquals(
                expected,
                sessionRegistry.getSessionCount(id)
        );
    }

    private HttpResponse<String> sendChat(
            String id,
            String text) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(
                        URI.create(
                                "http://localhost:" + port
                                        + "/api/matches/"
                                        + id
                                        + "/chat"
                        )
                )
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(
                        HttpRequest.BodyPublishers.ofString(
                                objectMapper.writeValueAsString(
                                        Map.of("text", text)
                                )
                        )
                )
                .build();

        return httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private JsonNode receive(TestClient client)
            throws Exception {

        String message = client.listener()
                .messages.poll(5, TimeUnit.SECONDS);

        assertNotNull(
                message,
                "Expected a WebSocket message"
        );

        return objectMapper.readTree(message);
    }

    private void assertNoMessage(TestClient client)
            throws Exception {

        assertNull(
                client.listener().messages.poll(
                        1,
                        TimeUnit.SECONDS
                ),
                "Unexpected WebSocket message"
        );
    }

    private void assertChat(
            JsonNode message,
            String expectedMatchId,
            String expectedText) {

        assertEquals(
                "chat",
                message.path("type").asText()
        );

        assertEquals(
                expectedMatchId,
                message.path("matchId").asText()
        );

        assertEquals(
                expectedText,
                message.path("text").asText()
        );

        assertEquals(
                user.getId().longValue(),
                message.path("userId").asLong()
        );

        assertEquals(
                user.getName(),
                message.path("name").asText()
        );

        assertTrue(
                message.path("id").asLong() > 0
        );

        assertFalse(
                message.path("createdAt").asText().isBlank()
        );

        assertFalse(message.has("seq"));
    }

    private Ball deliverBall() {

        return ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        1,
                        0,
                        ExtraType.NONE,
                        false
                )
        );
    }

    private long countMessages() {

        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM chat_messages
                WHERE match_id = ?
                """,
                Long.class,
                matchId
        );

        return count == null ? 0 : count;
    }

    @Test
    void shouldBroadcastChatToMultipleFans()
            throws Exception {

        TestClient first = connect(matchId, 0);
        TestClient second = connect(matchId, 0);
        TestClient third = connect(matchId, 0);

        awaitSessionCount(matchId, 3);

        HttpResponse<String> response =
                sendChat(matchId, "Fantastic batting!");

        assertEquals(201, response.statusCode());

        JsonNode stored =
                objectMapper.readTree(response.body());

        for (TestClient client :
                List.of(first, second, third)) {

            JsonNode received = receive(client);

            assertChat(
                    received,
                    matchId,
                    "Fantastic batting!"
            );

            assertEquals(
                    stored.path("id").asLong(),
                    received.path("id").asLong()
            );
        }

        assertEquals(1L, countMessages());
    }

    @Test
    void shouldIsolateChatBetweenMatches()
            throws Exception {

        String secondMatchId = createMatch();

        TestClient first = connect(matchId, 0);

        TestClient second =
                connect(secondMatchId, 0);

        awaitSessionCount(matchId, 1);
        awaitSessionCount(secondMatchId, 1);

        assertEquals(
                201,
                sendChat(
                        matchId,
                        "India match chat"
                ).statusCode()
        );

        assertChat(
                receive(first),
                matchId,
                "India match chat"
        );

        assertNoMessage(second);

        assertEquals(
                201,
                sendChat(
                        secondMatchId,
                        "Second match chat"
                ).statusCode()
        );

        assertChat(
                receive(second),
                secondMatchId,
                "Second match chat"
        );

        assertNoMessage(first);
    }

    @Test
    void shouldNotBroadcastRejectedMessage()
            throws Exception {

        TestClient client = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        when(moderationService.moderate("Abusive message"))
                .thenReturn(
                        ModerationDecision.reject(
                                "Message violates our community guidelines"
                        )
                );

        HttpResponse<String> response =
                sendChat(matchId, "Abusive message");

        assertEquals(422, response.statusCode());

        assertEquals(0L, countMessages());

        assertNoMessage(client);
    }

    @Test
    void shouldNotBroadcastUncommittedMessage()
            throws Exception {

        TestClient client = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        transactionTemplate.executeWithoutResult(status -> {

            chatPersistenceService.saveMessage(
                    matchId,
                    user.getId(),
                    user.getName(),
                    "Waiting for commit"
            );

            try {

                assertNoMessage(client);

            } catch (Exception exception) {

                throw new IllegalStateException(exception);
            }
        });

        assertChat(
                receive(client),
                matchId,
                "Waiting for commit"
        );

        assertEquals(1L, countMessages());
    }

    @Test
    void shouldNeverBroadcastRolledBackMessage()
            throws Exception {

        TestClient client = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        transactionTemplate.executeWithoutResult(status -> {

            chatPersistenceService.saveMessage(
                    matchId,
                    user.getId(),
                    user.getName(),
                    "Rolled back message"
            );

            status.setRollbackOnly();
        });

        assertEquals(0L, countMessages());

        assertNoMessage(client);

        assertEquals(
                201,
                sendChat(
                        matchId,
                        "Committed message"
                ).statusCode()
        );

        assertChat(
                receive(client),
                matchId,
                "Committed message"
        );

        assertEquals(1L, countMessages());
    }

    @Test
    void shouldKeepBallSequenceIndependentOfChat()
            throws Exception {

        TestClient client = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        deliverBall();

        JsonNode firstBall = receive(client);

        assertEquals(
                "ball",
                firstBall.path("type").asText()
        );

        assertEquals(
                1L,
                firstBall.path("seq").asLong()
        );

        assertEquals(
                201,
                sendChat(
                        matchId,
                        "Great delivery!"
                ).statusCode()
        );

        assertChat(
                receive(client),
                matchId,
                "Great delivery!"
        );

        deliverBall();

        JsonNode secondBall = receive(client);

        assertEquals(
                "ball",
                secondBall.path("type").asText()
        );

        assertEquals(
                2L,
                secondBall.path("seq").asLong()
        );

        assertEquals(
                2L,
                matchRepository.findById(matchId)
                        .orElseThrow()
                        .getLastSeq()
        );
    }

    @Test
    void shouldDeliverInterleavedChatAndBallEvents()
            throws Exception {

        TestClient client = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        ExecutorService producer =
                Executors.newSingleThreadExecutor();

        try {

            Future<?> ballProducer = producer.submit(() -> {

                for (int i = 0; i < 10; i++) {
                    deliverBall();
                }
            });

            for (int i = 1; i <= 3; i++) {

                assertEquals(
                        201,
                        sendChat(
                                matchId,
                                "Live chat " + i
                        ).statusCode()
                );
            }

            long expectedSequence = 1;

            List<String> receivedChats =
                    new ArrayList<>();

            for (int i = 0; i < 13; i++) {

                JsonNode event = receive(client);

                assertEquals(
                        matchId,
                        event.path("matchId").asText()
                );

                switch (event.path("type").asText()) {

                    case "ball" -> {

                        assertEquals(
                                expectedSequence,
                                event.path("seq").asLong()
                        );

                        expectedSequence++;
                    }

                    case "chat" -> {

                        receivedChats.add(
                                event.path("text").asText()
                        );

                        assertFalse(event.has("seq"));
                    }

                    default -> fail(
                            "Unexpected event type"
                    );
                }
            }

            ballProducer.get(30, TimeUnit.SECONDS);

            assertEquals(11L, expectedSequence);

            assertEquals(3, receivedChats.size());

            assertTrue(
                    receivedChats.containsAll(
                            List.of(
                                    "Live chat 1",
                                    "Live chat 2",
                                    "Live chat 3"
                            )
                    )
            );

            assertNoMessage(client);

        } finally {

            producer.shutdownNow();

            assertTrue(
                    producer.awaitTermination(
                            30,
                            TimeUnit.SECONDS
                    )
            );
        }
    }

    @Test
    void shouldRecoverBallsAfterChatAndReconnect()
            throws Exception {

        TestClient first = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        deliverBall();

        assertEquals(
                1L,
                receive(first).path("seq").asLong()
        );

        assertEquals(
                201,
                sendChat(
                        matchId,
                        "Before reconnect"
                ).statusCode()
        );

        assertChat(
                receive(first),
                matchId,
                "Before reconnect"
        );

        first.socket()
                .sendClose(
                        WebSocket.NORMAL_CLOSURE,
                        "Reconnect test"
                )
                .get(5, TimeUnit.SECONDS);

        awaitSessionCount(matchId, 0);

        deliverBall();
        deliverBall();
        deliverBall();

        assertEquals(
                201,
                sendChat(
                        matchId,
                        "While disconnected"
                ).statusCode()
        );

        TestClient reconnected =
                connect(matchId, 1);

        awaitSessionCount(matchId, 1);

        for (long expected = 2;
             expected <= 4;
             expected++) {

            JsonNode ball = receive(reconnected);

            assertEquals(
                    "ball",
                    ball.path("type").asText()
            );

            assertEquals(
                    expected,
                    ball.path("seq").asLong()
            );
        }

        assertEquals(
                201,
                sendChat(
                        matchId,
                        "After reconnect"
                ).statusCode()
        );

        assertChat(
                receive(reconnected),
                matchId,
                "After reconnect"
        );

        deliverBall();

        JsonNode liveBall = receive(reconnected);

        assertEquals(
                "ball",
                liveBall.path("type").asText()
        );

        assertEquals(
                5L,
                liveBall.path("seq").asLong()
        );

        assertEquals(3L, countMessages());
    }

    private static final class MessageListener
            implements WebSocket.Listener {

        private final BlockingQueue<String> messages =
                new LinkedBlockingQueue<>();

        private final StringBuilder partialMessage =
                new StringBuilder();

        @Override
        public void onOpen(WebSocket webSocket) {

            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(
                WebSocket webSocket,
                CharSequence data,
                boolean last) {

            partialMessage.append(data);

            if (last) {

                messages.add(
                        partialMessage.toString()
                );

                partialMessage.setLength(0);
            }

            webSocket.request(1);

            return CompletableFuture.completedFuture(null);
        }
    }

    private record TestClient(
            WebSocket socket,
            MessageListener listener) {
    }
}
