package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("test")
class WebSocketDeliveryIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private BallProcessingService ballProcessingService;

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
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchSessionRegistry sessionRegistry;

    private HttpClient httpClient;

    private String matchId;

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
    }

    private String createMatch() {

        String id = "ws-test-" + UUID.randomUUID();

        transactionTemplate.executeWithoutResult(status -> {

            Match match = new Match(
                    id, "India", "Australia", 20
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

            for (String id : createdMatches) {

                transactionTemplate.executeWithoutResult(
                        status -> {

                            jdbcTemplate.update("""
                                    DELETE FROM balls
                                    WHERE match_id = ?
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

                            jdbcTemplate.update("""
                                    DELETE FROM match_cycles
                                    WHERE match_id = ?
                                    """, id);

                            jdbcTemplate.update("""
                                    DELETE FROM players
                                    WHERE match_id = ?
                                    """, id);

                            jdbcTemplate.update("""
                                    DELETE FROM matches
                                    WHERE id = ?
                                    """, id);
                        }
                );
            }

        } finally {

            if (httpClient != null) {
                httpClient.shutdownNow();
            }
        }
    }

    private Ball deliver(String id) {

        return ballProcessingService.processDelivery(
                id,
                new DeliveryOutcome(
                        1,
                        0,
                        ExtraType.NONE,
                        false
                )
        );
    }

    private void generateBalls(String id, int count) {

        for (int i = 0; i < count; i++) {
            deliver(id);
        }
    }

    private TestClient connect(
            String id,
            long since) throws Exception {

        BallListener listener = new BallListener();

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

    private JsonNode receiveBall(TestClient client)
            throws Exception {

        String message = client.listener()
                .messages.poll(5, TimeUnit.SECONDS);

        assertNotNull(
                message,
                "Expected a WebSocket ball message"
        );

        JsonNode ball = objectMapper.readTree(message);

        assertEquals(
                "ball",
                ball.path("type").asText()
        );

        assertTrue(
                ball.path("seq").isIntegralNumber()
        );

        return ball;
    }

    private void assertSequences(
            TestClient client,
            String expectedMatchId,
            long first,
            long last) throws Exception {

        Set<Long> received = new HashSet<>();

        for (long expected = first;
             expected <= last;
             expected++) {

            JsonNode ball = receiveBall(client);

            long sequence = ball.path("seq").asLong();

            assertEquals(
                    expected,
                    sequence,
                    "Missing or out-of-order sequence"
            );

            assertEquals(
                    expectedMatchId,
                    ball.path("matchId").asText()
            );

            assertTrue(
                    received.add(sequence),
                    "Duplicate sequence: " + sequence
            );
        }

        assertEquals(
                last - first + 1,
                received.size()
        );
    }

    private void closeClient(TestClient client)
            throws Exception {

        client.socket()
                .sendClose(
                        WebSocket.NORMAL_CLOSURE,
                        "Test completed"
                )
                .get(5, TimeUnit.SECONDS);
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

    @Test
    void shouldReceiveNewlyCommittedBall()
            throws Exception {

        TestClient client = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        Ball storedBall = deliver(matchId);

        JsonNode receivedBall = receiveBall(client);

        assertEquals(
                storedBall.getSeq(),
                receivedBall.path("seq").asLong()
        );

        assertEquals(
                matchId,
                receivedBall.path("matchId").asText()
        );

        assertEquals(
                storedBall.getScoreAfter(),
                receivedBall.path("scoreAfter").asInt()
        );

        assertEquals(
                storedBall.getWicketsAfter(),
                receivedBall.path("wicketsAfter").asInt()
        );

        assertEquals(
                storedBall.getLegalBallsAfter(),
                receivedBall.path("legalBallsAfter").asInt()
        );
    }

    @Test
    void shouldReplayHistoricalBalls()
            throws Exception {

        generateBalls(matchId, 10);

        TestClient client = connect(matchId, 3);

        assertSequences(client, matchId, 4, 10);
    }

    @Test
    void shouldRecoverMissedBallsAfterReconnect()
            throws Exception {

        TestClient firstClient = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        generateBalls(matchId, 5);

        assertSequences(firstClient, matchId, 1, 5);

        closeClient(firstClient);

        awaitSessionCount(matchId, 0);

        generateBalls(matchId, 10);

        TestClient reconnectedClient =
                connect(matchId, 5);

        assertSequences(
                reconnectedClient,
                matchId,
                6,
                15
        );

        deliver(matchId);

        assertSequences(
                reconnectedClient,
                matchId,
                16,
                16
        );
    }

    @Test
    void shouldReplayAcrossMultipleBatches()
            throws Exception {

        generateBalls(matchId, 150);

        TestClient client = connect(matchId, 0);

        assertSequences(client, matchId, 1, 150);

        deliver(matchId);

        assertSequences(client, matchId, 151, 151);
    }

    @Test
    void shouldPreserveOrderDuringReplayAndLiveDelivery()
            throws Exception {

        generateBalls(matchId, 140);

        TestClient client = connect(matchId, 0);

        ExecutorService producer =
                Executors.newSingleThreadExecutor();

        try {

            Future<?> future = producer.submit(
                    () -> generateBalls(matchId, 20)
            );

            assertSequences(
                    client,
                    matchId,
                    1,
                    160
            );

            future.get(30, TimeUnit.SECONDS);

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
    void shouldNotSendDuplicateBalls()
            throws Exception {

        TestClient client = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        generateBalls(matchId, 20);

        assertSequences(client, matchId, 1, 20);

        assertNull(
                client.listener().messages.poll(
                        1,
                        TimeUnit.SECONDS
                ),
                "Unexpected duplicate ball"
        );

        deliver(matchId);

        assertSequences(client, matchId, 21, 21);
    }

    @Test
    void shouldIsolateDifferentMatches()
            throws Exception {

        String secondMatchId = createMatch();

        TestClient firstClient = connect(matchId, 0);

        TestClient secondClient =
                connect(secondMatchId, 0);

        awaitSessionCount(matchId, 1);
        awaitSessionCount(secondMatchId, 1);

        generateBalls(matchId, 5);

        assertSequences(
                firstClient,
                matchId,
                1,
                5
        );

        assertNull(
                secondClient.listener().messages.poll(
                        1,
                        TimeUnit.SECONDS
                ),
                "Received ball from another match"
        );

        generateBalls(secondMatchId, 3);

        assertSequences(
                secondClient,
                secondMatchId,
                1,
                3
        );

        assertNull(
                firstClient.listener().messages.poll(
                        1,
                        TimeUnit.SECONDS
                ),
                "Received ball from another match"
        );
    }

    @Test
    void shouldRemoveDisconnectedSession()
            throws Exception {

        TestClient client = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        closeClient(client);

        awaitSessionCount(matchId, 0);

        assertTrue(
                sessionRegistry.getSessions(matchId)
                        .isEmpty()
        );
    }

    private static final class BallListener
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
            BallListener listener) {
    }
    @Test
    void shouldNotBroadcastUncommittedBall()
            throws Exception {

        TestClient client = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        transactionTemplate.executeWithoutResult(status -> {

            Ball ball = deliver(matchId);

            assertEquals(1L, ball.getSeq());

            try {

                assertNull(
                        client.listener().messages.poll(
                                1,
                                TimeUnit.SECONDS
                        ),
                        "Uncommitted ball was broadcast"
                );

            } catch (InterruptedException exception) {

                Thread.currentThread().interrupt();

                throw new IllegalStateException(exception);
            }
        });

        JsonNode received = receiveBall(client);

        assertEquals(
                1L,
                received.path("seq").asLong()
        );

        assertEquals(
                1,
                received.path("scoreAfter").asInt()
        );

        assertEquals(
                matchId,
                received.path("matchId").asText()
        );

        assertNull(
                client.listener().messages.poll(
                        500,
                        TimeUnit.MILLISECONDS
                ),
                "Unexpected duplicate broadcast"
        );
    }
    @Test
    void shouldNeverBroadcastRolledBackBall()
            throws Exception {

        TestClient client = connect(matchId, 0);

        awaitSessionCount(matchId, 1);

        transactionTemplate.executeWithoutResult(status -> {

            Ball ball = ballProcessingService.processDelivery(
                    matchId,
                    new DeliveryOutcome(
                            4,
                            0,
                            ExtraType.NONE,
                            false
                    )
            );

            assertEquals(1L, ball.getSeq());

            assertEquals(4, ball.getScoreAfter());

            status.setRollbackOnly();
        });

        assertNull(
                client.listener().messages.poll(
                        1,
                        TimeUnit.SECONDS
                ),
                "Rolled-back ball was broadcast"
        );

        Match match = matchRepository
                .findById(matchId)
                .orElseThrow();

        assertEquals(0L, match.getLastSeq());

        Long storedBalls = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM balls
                WHERE match_id = ?
                """,
                Long.class,
                matchId
        );

        assertNotNull(storedBalls);

        assertEquals(0L, storedBalls.longValue());

        Ball committedBall = deliver(matchId);

        assertEquals(1L, committedBall.getSeq());

        JsonNode received = receiveBall(client);

        assertEquals(
                1L,
                received.path("seq").asLong()
        );

        assertEquals(
                1,
                received.path("scoreAfter").asInt()
        );

        assertEquals(
                1,
                received.path("batterRuns").asInt()
        );

        assertEquals(
                matchId,
                received.path("matchId").asText()
        );

        assertNull(
                client.listener().messages.poll(
                        500,
                        TimeUnit.MILLISECONDS
                ),
                "Unexpected additional broadcast"
        );
    }
    @Test
    void shouldDeliverEveryBallTo50ClientsWithinOneSecond()
            throws Exception {

        int clientCount = 50;
        int deliveryCount = 20;

        java.util.List<TestClient> clients =
                new java.util.ArrayList<>();

        java.util.List<Double> latencies =
                new java.util.ArrayList<>();

        for (int i = 0; i < clientCount; i++) {
            clients.add(connect(matchId, 0));
        }

        awaitSessionCount(matchId, clientCount);

        System.out.println(
                "\n========== WEBSOCKET LOAD TEST =========="
        );

        System.out.println(
                "Connected clients: " + clientCount
        );

        for (int delivery = 1;
             delivery <= deliveryCount;
             delivery++) {

            long startedAt = System.nanoTime();

            Ball committedBall = deliver(matchId);

            assertEquals(
                    (long) delivery,
                    committedBall.getSeq()
            );

            double maximumBallLatency = 0;

            for (TestClient client : clients) {

                JsonNode received = receiveBall(client);

                double latency =
                        (System.nanoTime() - startedAt)
                                / 1_000_000.0;

                assertEquals(
                        "ball",
                        received.path("type").asText()
                );

                assertEquals(
                        matchId,
                        received.path("matchId").asText()
                );

                assertEquals(
                        (long) delivery,
                        received.path("seq").asLong()
                );

                assertEquals(
                        delivery,
                        received.path("scoreAfter").asInt()
                );

                latencies.add(latency);

                maximumBallLatency = Math.max(
                        maximumBallLatency,
                        latency
                );
            }

            System.out.printf(
                    "Ball %02d | Clients: %d | Max: %.2f ms%n",
                    delivery,
                    clientCount,
                    maximumBallLatency
            );
        }

        for (TestClient client : clients) {

            assertNull(
                    client.listener().messages.poll(
                            20,
                            TimeUnit.MILLISECONDS
                    ),
                    "Unexpected duplicate message"
            );
        }

        latencies.sort(Double::compareTo);

        int totalMessages = latencies.size();

        double minimum = latencies.getFirst();

        double maximum = latencies.getLast();

        double average = latencies.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElseThrow();

        double median = totalMessages % 2 == 0
                ? (latencies.get(totalMessages / 2 - 1)
                   + latencies.get(totalMessages / 2)) / 2.0
                : latencies.get(totalMessages / 2);

        double p95 = latencies.get(
                (int) Math.ceil(totalMessages * 0.95) - 1
        );

        double p99 = latencies.get(
                (int) Math.ceil(totalMessages * 0.99) - 1
        );

        System.out.println(
                "\n========== LOAD TEST RESULTS =========="
        );

        System.out.println("Clients: " + clientCount);
        System.out.println("Deliveries: " + deliveryCount);
        System.out.println("Messages received: " + totalMessages);

        System.out.printf("Minimum: %.2f ms%n", minimum);
        System.out.printf("Average: %.2f ms%n", average);
        System.out.printf("Median: %.2f ms%n", median);
        System.out.printf("P95: %.2f ms%n", p95);
        System.out.printf("P99: %.2f ms%n", p99);
        System.out.printf("Maximum: %.2f ms%n", maximum);

        System.out.println(
                "=======================================\n"
        );

        assertEquals(
                clientCount * deliveryCount,
                totalMessages
        );

        assertTrue(
                maximum < 1000.0,
                "Maximum latency exceeded 1 second: "
                        + maximum + " ms"
        );
    }
}