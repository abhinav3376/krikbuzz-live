
package com.krikbuzz.live.prediction.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.auth.entity.User;
import com.krikbuzz.live.auth.repository.UserRepository;
import com.krikbuzz.live.auth.service.JwtService;
import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.repository.*;
import com.krikbuzz.live.match.scoring.DeliveryOutcome;
import com.krikbuzz.live.match.service.BallProcessingService;
import com.krikbuzz.live.prediction.dto.PredictionRequest;
import com.krikbuzz.live.prediction.dto.PredictionResponse;
import com.krikbuzz.live.prediction.entity.Prediction;
import com.krikbuzz.live.prediction.entity.PredictionStatus;
import com.krikbuzz.live.prediction.repository.PredictionRepository;
import com.krikbuzz.live.prediction.service.PredictionService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PredictionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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
    private UserRepository userRepository;

    @Autowired
    private PredictionRepository predictionRepository;

    @Autowired
    private PredictionService predictionService;

    @Autowired
    private BallProcessingService ballProcessingService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String matchId;
    private Long firstInningsId;
    private User fan;
    private String token;

    private final List<Long> userIds = new ArrayList<>();
    private final List<String> matchIds = new ArrayList<>();

    @BeforeEach
    void setUp() {

        matchId = createMatch();

        MatchCycle cycle = matchCycleRepository
                .findByMatchIdAndStatus(matchId, CycleStatus.LIVE)
                .orElseThrow();

        firstInningsId = inningsRepository
                .findByCycleIdAndInningsNumber(cycle.getId(), 1)
                .orElseThrow()
                .getId();

        fan = createFan("Test Fan");
        token = jwtService.generateToken(fan);
    }

    private String createMatch() {

        String id = "prediction-" + UUID.randomUUID();

        matchIds.add(id);

        Match match = new Match(
                id,
                "India",
                "Australia",
                20
        );

        match.start();

        matchRepository.saveAndFlush(match);

        for (char side : new char[]{'A', 'B'}) {

            for (int i = 0; i < 11; i++) {

                PlayerRole role = i < 6
                        ? PlayerRole.BATTER
                        : PlayerRole.BOWLER;

                playerRepository.save(
                        new Player(
                                id,
                                side + "-Player-" + i,
                                side,
                                role
                        )
                );
            }
        }

        playerRepository.flush();

        MatchCycle cycle = matchCycleRepository.saveAndFlush(
                new MatchCycle(id, 1)
        );

        Innings first = new Innings(
                cycle.getId(),
                1,
                'A'
        );

        first.start();

        inningsRepository.saveAndFlush(first);

        inningsRepository.saveAndFlush(
                new Innings(cycle.getId(), 2, 'B')
        );

        overRepository.saveAndFlush(
                new Over(first.getId(), 1)
        );

        return id;
    }

    private User createFan(String name) {

        User user = userRepository.saveAndFlush(
                new User(
                        name,
                        UUID.randomUUID() + "@example.com",
                        passwordEncoder.encode("TestPassword123")
                )
        );

        userIds.add(user.getId());

        return user;
    }

    private ResultActions submit(
            String jwt,
            PredictionRequest request
    ) throws Exception {

        return mockMvc.perform(
                post("/api/matches/{matchId}/predictions", matchId)
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
        );
    }

    private PredictionResponse predict(
            User user,
            int over,
            String bucket
    ) {

        return predictionService.submitPrediction(
                matchId,
                user.getId(),
                new PredictionRequest(1, over, bucket, 1)
        );
    }

    private void bowl(int runs) {

        ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        runs,
                        0,
                        ExtraType.NONE,
                        false
                )
        );
    }

    private void bowlWicket() {

        ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        0,
                        0,
                        ExtraType.NONE,
                        true
                )
        );
    }

    private Prediction findPrediction(Long id) {

        return predictionRepository
                .findById(id)
                .orElseThrow();
    }

    private ResultActions getPredictionWindow() throws Exception {

        return mockMvc.perform(
                get("/api/matches/{matchId}/prediction-window", matchId)
        );
    }

    private ResultActions getPredictionHistory(
            String jwt
    ) throws Exception {

        return mockMvc.perform(
                get("/api/matches/{matchId}/predictions/me", matchId)
                        .header("Authorization", "Bearer " + jwt)
        );
    }

    @AfterEach
    void cleanUp() {

        for (String id : matchIds) {

            jdbcTemplate.update("""
                    DELETE FROM predictions
                    WHERE over_id IN (
                        SELECT o.id
                        FROM overs o
                        JOIN innings i ON i.id = o.innings_id
                        JOIN match_cycles c ON c.id = i.cycle_id
                        WHERE c.match_id = ?
                    )
                    """, id);

            jdbcTemplate.update(
                    "DELETE FROM balls WHERE match_id = ?",
                    id
            );

            jdbcTemplate.update("""
                    DELETE FROM overs
                    WHERE innings_id IN (
                        SELECT i.id
                        FROM innings i
                        JOIN match_cycles c ON c.id = i.cycle_id
                        WHERE c.match_id = ?
                    )
                    """, id);

            jdbcTemplate.update("""
                    DELETE FROM innings
                    WHERE cycle_id IN (
                        SELECT id FROM match_cycles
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

        for (Long userId : userIds) {

            jdbcTemplate.update(
                    "DELETE FROM users WHERE id = ?",
                    userId
            );
        }

        matchIds.clear();
        userIds.clear();
    }

    @Test
    void shouldAcceptPredictionBeforeOverStarts() throws Exception {

        submit(
                token,
                new PredictionRequest(1, 1, "6-10", 1)
        )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.matchId").value(matchId))
                .andExpect(jsonPath("$.innings").value(1))
                .andExpect(jsonPath("$.over").value(1))
                .andExpect(jsonPath("$.bucket").value("6-10"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.points").value(0));
    }

    @Test
    void shouldSupportRequestWithoutCycleNumber() throws Exception {

        submit(
                token,
                new PredictionRequest(1, 1, "0-5", null)
        )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cycleNumber").value(1));
    }

    @Test
    void shouldRejectAnonymousPrediction() throws Exception {

        mockMvc.perform(
                post("/api/matches/{matchId}/predictions", matchId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "innings": 1,
                                    "over": 1,
                                    "bucket": "0-5"
                                }
                                """)
        ).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectDuplicatePrediction() throws Exception {

        PredictionRequest request =
                new PredictionRequest(1, 1, "0-5", 1);

        submit(token, request)
                .andExpect(status().isCreated());

        submit(token, request)
                .andExpect(status().isConflict());

        Over over = overRepository
                .findByInningsIdAndOverNumber(firstInningsId, 1)
                .orElseThrow();

        assertEquals(
                1,
                predictionRepository.findByOverIdAndStatus(
                        over.getId(),
                        PredictionStatus.PENDING
                ).size()
        );
    }

    @Test
    void shouldRejectInvalidBucket() throws Exception {

        submit(
                token,
                new PredictionRequest(1, 1, "invalid", 1)
        ).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidOverNumber() throws Exception {

        submit(
                token,
                new PredictionRequest(1, 0, "0-5", 1)
        ).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectOverBeyondInningsLimit() throws Exception {

        submit(
                token,
                new PredictionRequest(1, 21, "0-5", 1)
        ).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectWrongInnings() throws Exception {

        submit(
                token,
                new PredictionRequest(2, 1, "0-5", 1)
        ).andExpect(status().isConflict());
    }

    @Test
    void shouldRejectStaleCycle() throws Exception {

        submit(
                token,
                new PredictionRequest(1, 1, "0-5", 2)
        ).andExpect(status().isConflict());
    }

    @Test
    void shouldRejectDistantFutureOver() throws Exception {

        submit(
                token,
                new PredictionRequest(1, 5, "0-5", 1)
        ).andExpect(status().isConflict());
    }

    @Test
    void shouldRejectPredictionAfterFirstBall() throws Exception {

        bowl(1);

        submit(
                token,
                new PredictionRequest(1, 1, "0-5", 1)
        ).andExpect(status().isConflict());
    }

    @Test
    void shouldLockOverEvenWhenFirstDeliveryIsWide() throws Exception {

        ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        0,
                        1,
                        ExtraType.WIDE,
                        false
                )
        );

        Over over = overRepository
                .findByInningsIdAndOverNumber(firstInningsId, 1)
                .orElseThrow();

        assertEquals(0, over.getLegalBalls());
        assertEquals(OverStatus.LOCKED, over.getStatus());

        submit(
                token,
                new PredictionRequest(1, 1, "0-5", 1)
        ).andExpect(status().isConflict());
    }

    @Test
    void shouldAcceptNextOverWhileCurrentOverIsLocked() throws Exception {

        bowl(1);

        submit(
                token,
                new PredictionRequest(1, 2, "6-10", 1)
        )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.over").value(2));
    }

    @Test
    void shouldAwardTenPointsForCorrectPrediction() {

        PredictionResponse response = predict(fan, 1, "6-10");

        for (int i = 0; i < 6; i++) {
            bowl(1);
        }

        Prediction prediction = findPrediction(response.id());

        assertEquals(PredictionStatus.SCORED, prediction.getStatus());
        assertEquals(10, prediction.getPoints());
        assertNotNull(prediction.getScoredAt());
    }

    @Test
    void shouldAwardThreePointsForAdjacentBucket() {

        PredictionResponse response = predict(fan, 1, "0-5");

        for (int i = 0; i < 6; i++) {
            bowl(1);
        }

        Prediction prediction = findPrediction(response.id());

        assertEquals(PredictionStatus.SCORED, prediction.getStatus());
        assertEquals(3, prediction.getPoints());
    }

    @Test
    void shouldAwardZeroPointsForNonAdjacentBucket() {

        PredictionResponse response = predict(fan, 1, "0-5");

        for (int i = 0; i < 6; i++) {
            bowl(2);
        }

        Prediction prediction = findPrediction(response.id());

        assertEquals(PredictionStatus.SCORED, prediction.getStatus());
        assertEquals(0, prediction.getPoints());
    }

    @Test
    void shouldKeepPredictionPendingUntilOverCompletes() {

        PredictionResponse response = predict(fan, 1, "0-5");

        for (int i = 0; i < 5; i++) {
            bowl(0);
        }

        Prediction prediction = findPrediction(response.id());

        assertEquals(PredictionStatus.PENDING, prediction.getStatus());
        assertEquals(0, prediction.getPoints());
        assertNull(prediction.getScoredAt());
    }

    @Test
    void shouldReusePreviouslyCreatedUpcomingOver() {

        bowl(1);

        PredictionResponse response = predict(fan, 2, "0-5");

        Long originalOverId = findPrediction(response.id()).getOverId();

        for (int i = 0; i < 5; i++) {
            bowl(0);
        }

        Over nextOver = overRepository
                .findByInningsIdAndOverNumber(firstInningsId, 2)
                .orElseThrow();

        assertEquals(originalOverId, nextOver.getId());
        assertEquals(OverStatus.OPEN, nextOver.getStatus());

        bowl(0);

        assertEquals(
                OverStatus.LOCKED,
                overRepository.findById(originalOverId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldCancelUnplayedOverWhenInningsEnds() {

        for (int i = 0; i < 6; i++) {
            bowlWicket();
        }

        bowlWicket();

        PredictionResponse played = predict(fan, 3, "0-5");

        for (int i = 0; i < 3; i++) {
            bowlWicket();
        }

        Prediction prediction = findPrediction(played.id());

        assertEquals(
                PredictionStatus.CANCELLED,
                prediction.getStatus()
        );

        assertEquals(0, prediction.getPoints());
        assertNotNull(prediction.getCancelledAt());
        assertNull(prediction.getScoredAt());

        Over cancelledOver = overRepository
                .findById(prediction.getOverId())
                .orElseThrow();

        assertEquals(
                OverStatus.CANCELLED,
                cancelledOver.getStatus()
        );
    }

    @Test
    void shouldSettlePartiallyPlayedFinalOver() {

        for (int i = 0; i < 6; i++) {
            bowlWicket();
        }

        PredictionResponse response = predict(fan, 2, "0-5");

        for (int i = 0; i < 4; i++) {
            bowlWicket();
        }

        Prediction prediction = findPrediction(response.id());

        assertEquals(PredictionStatus.SCORED, prediction.getStatus());
        assertEquals(10, prediction.getPoints());
    }

    @Test
    void shouldReturnEmptyLeaderboardInitially() throws Exception {

        mockMvc.perform(
                        get("/api/matches/{matchId}/leaderboard", matchId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchId").value(matchId))
                .andExpect(jsonPath("$.leaderboard").isEmpty());
    }

    @Test
    void shouldExcludePendingPredictionsFromLeaderboard() throws Exception {

        predict(fan, 1, "0-5");

        mockMvc.perform(
                        get("/api/matches/{matchId}/leaderboard", matchId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard").isEmpty());
    }

    @Test
    void shouldRankFansByAwardedPoints() throws Exception {

        User secondFan = createFan("Second Fan");
        User thirdFan = createFan("Third Fan");

        predict(fan, 1, "0-5");
        predict(secondFan, 1, "6-10");
        predict(thirdFan, 1, "11+");

        for (int i = 0; i < 6; i++) {
            bowl(0);
        }

        mockMvc.perform(
                        get("/api/matches/{matchId}/leaderboard", matchId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard.length()").value(3))
                .andExpect(jsonPath("$.leaderboard[0].rank").value(1))
                .andExpect(jsonPath("$.leaderboard[0].name").value("Test Fan"))
                .andExpect(jsonPath("$.leaderboard[0].totalPoints").value(10))
                .andExpect(jsonPath("$.leaderboard[1].totalPoints").value(3))
                .andExpect(jsonPath("$.leaderboard[2].totalPoints").value(0));
    }

    @Test
    void shouldGiveEqualRankToFansWithEqualPoints() throws Exception {

        User secondFan = createFan("Second Fan");

        predict(fan, 1, "0-5");
        predict(secondFan, 1, "0-5");

        for (int i = 0; i < 6; i++) {
            bowl(0);
        }

        mockMvc.perform(
                        get("/api/matches/{matchId}/leaderboard", matchId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard.length()").value(2))
                .andExpect(jsonPath("$.leaderboard[0].rank").value(1))
                .andExpect(jsonPath("$.leaderboard[1].rank").value(1));
    }

    @Test
    void shouldIsolateLeaderboardByMatch() throws Exception {

        predict(fan, 1, "0-5");

        for (int i = 0; i < 6; i++) {
            bowl(0);
        }

        String otherMatchId = createMatch();

        mockMvc.perform(
                        get("/api/matches/{matchId}/leaderboard", otherMatchId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard").isEmpty());
    }

    @Test
    void shouldReturnNotFoundForUnknownLeaderboard() throws Exception {

        mockMvc.perform(
                get("/api/matches/{matchId}/leaderboard", "unknown-match")
        ).andExpect(status().isNotFound());
    }

    @Test
    void shouldPreventConcurrentDuplicatePredictions() throws Exception {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Integer> task = () -> {

            ready.countDown();

            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Start timeout");
            }

            try {

                predict(fan, 1, "0-5");

                return 201;

            } catch (ResponseStatusException exception) {

                return exception.getStatusCode().value();
            }
        };

        try {

            Future<Integer> first = executor.submit(task);
            Future<Integer> second = executor.submit(task);

            assertTrue(ready.await(5, TimeUnit.SECONDS));

            start.countDown();

            List<Integer> results = new ArrayList<>(
                    List.of(
                            first.get(10, TimeUnit.SECONDS),
                            second.get(10, TimeUnit.SECONDS)
                    )
            );

            results.sort(Integer::compareTo);

            assertEquals(List.of(201, 409), results);

            Over over = overRepository
                    .findByInningsIdAndOverNumber(firstInningsId, 1)
                    .orElseThrow();

            assertEquals(
                    1,
                    predictionRepository.findByOverIdAndStatus(
                            over.getId(),
                            PredictionStatus.PENDING
                    ).size()
            );

        } finally {

            start.countDown();
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(10, TimeUnit.SECONDS)
            );
        }
    }

    @Test
    void shouldHandlePredictionRacingWithFirstDelivery() throws Exception {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {

            Future<Integer> predictionFuture = executor.submit(() -> {

                ready.countDown();

                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Start timeout");
                }

                try {

                    predict(fan, 1, "0-5");

                    return 201;

                } catch (ResponseStatusException exception) {

                    return exception.getStatusCode().value();
                }
            });

            Future<?> deliveryFuture = executor.submit(() -> {

                ready.countDown();

                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Start timeout");
                }

                bowl(1);

                return null;
            });

            assertTrue(ready.await(5, TimeUnit.SECONDS));

            start.countDown();

            int predictionStatus =
                    predictionFuture.get(10, TimeUnit.SECONDS);

            deliveryFuture.get(10, TimeUnit.SECONDS);

            assertTrue(
                    predictionStatus == 201 || predictionStatus == 409
            );

            Over over = overRepository
                    .findByInningsIdAndOverNumber(firstInningsId, 1)
                    .orElseThrow();

            assertEquals(OverStatus.LOCKED, over.getStatus());
            assertEquals(1, over.getLegalBalls());

            assertEquals(
                    predictionStatus == 201,
                    predictionRepository.existsByUserIdAndOverId(
                            fan.getId(),
                            over.getId()
                    )
            );

            for (int i = 0; i < 5; i++) {
                bowl(0);
            }

            if (predictionStatus == 201) {

                Prediction prediction = predictionRepository
                        .findByUserIdAndOverId(
                                fan.getId(),
                                over.getId()
                        )
                        .orElseThrow();

                assertEquals(
                        PredictionStatus.SCORED,
                        prediction.getStatus()
                );

                assertEquals(10, prediction.getPoints());
            }

            ResponseStatusException exception = assertThrows(
                    ResponseStatusException.class,
                    () -> predict(fan, 1, "0-5")
            );

            assertEquals(409, exception.getStatusCode().value());

        } finally {

            start.countDown();
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(10, TimeUnit.SECONDS)
            );
        }
    }

    @Test
    void shouldReturnPublicPredictionWindow() throws Exception {

        getPredictionWindow()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchId").value(matchId))
                .andExpect(jsonPath("$.lastSeq").value(0))
                .andExpect(jsonPath("$.cycleNumber").value(1))
                .andExpect(jsonPath("$.innings").value(1))
                .andExpect(jsonPath("$.over").value(1))
                .andExpect(jsonPath("$.open").value(true));
    }

    @Test
    void shouldAdvancePredictionWindowAfterFirstDelivery()
            throws Exception {

        bowl(1);

        getPredictionWindow()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSeq").value(1))
                .andExpect(jsonPath("$.over").value(2))
                .andExpect(jsonPath("$.open").value(true));

        for (int i = 0; i < 5; i++) {
            bowl(0);
        }

        getPredictionWindow()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSeq").value(6))
                .andExpect(jsonPath("$.over").value(2))
                .andExpect(jsonPath("$.open").value(true));

        bowl(0);

        getPredictionWindow()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSeq").value(7))
                .andExpect(jsonPath("$.over").value(3))
                .andExpect(jsonPath("$.open").value(true));
    }

    @Test
    void shouldAdvancePredictionWindowAfterWide()
            throws Exception {

        ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        0,
                        1,
                        ExtraType.WIDE,
                        false
                )
        );

        Innings innings = inningsRepository
                .findById(firstInningsId)
                .orElseThrow();

        assertEquals(0, innings.getLegalBalls());

        getPredictionWindow()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSeq").value(1))
                .andExpect(jsonPath("$.over").value(2))
                .andExpect(jsonPath("$.open").value(true));
    }

    @Test
    void shouldClosePredictionWindowDuringFinalOver()
            throws Exception {

        for (int i = 0; i < 114; i++) {
            bowl(0);
        }

        getPredictionWindow()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.over").value(20))
                .andExpect(jsonPath("$.open").value(true));

        bowl(0);

        getPredictionWindow()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSeq").value(115))
                .andExpect(jsonPath("$.over").isEmpty())
                .andExpect(jsonPath("$.open").value(false));

        for (int i = 0; i < 5; i++) {
            bowl(0);
        }

        getPredictionWindow()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSeq").value(120))
                .andExpect(jsonPath("$.innings").value(2))
                .andExpect(jsonPath("$.over").value(1))
                .andExpect(jsonPath("$.open").value(true));
    }

    @Test
    void shouldReturnPersonalPendingPrediction()
            throws Exception {

        PredictionResponse response =
                predict(fan, 1, "6-10");

        getPredictionHistory(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchId").value(matchId))
                .andExpect(jsonPath("$.predictions.length()").value(1))
                .andExpect(jsonPath("$.predictions[0].id")
                        .value(response.id()))
                .andExpect(jsonPath("$.predictions[0].cycleNumber")
                        .value(1))
                .andExpect(jsonPath("$.predictions[0].innings")
                        .value(1))
                .andExpect(jsonPath("$.predictions[0].over")
                        .value(1))
                .andExpect(jsonPath("$.predictions[0].bucket")
                        .value("6-10"))
                .andExpect(jsonPath("$.predictions[0].status")
                        .value("PENDING"))
                .andExpect(jsonPath("$.predictions[0].points")
                        .value(0))
                .andExpect(jsonPath("$.predictions[0].scoredAt")
                        .isEmpty());
    }

    @Test
    void shouldReturnSettledPredictionWithPoints()
            throws Exception {

        predict(fan, 1, "6-10");

        for (int i = 0; i < 6; i++) {
            bowl(1);
        }

        getPredictionHistory(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions.length()")
                        .value(1))
                .andExpect(jsonPath("$.predictions[0].status")
                        .value("SCORED"))
                .andExpect(jsonPath("$.predictions[0].points")
                        .value(10))
                .andExpect(jsonPath("$.predictions[0].scoredAt")
                        .isNotEmpty());

        predict(fan, 2, "0-5");

        getPredictionHistory(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions.length()")
                        .value(2))
                .andExpect(jsonPath("$.predictions[0].over")
                        .value(2))
                .andExpect(jsonPath("$.predictions[0].status")
                        .value("PENDING"))
                .andExpect(jsonPath("$.predictions[1].over")
                        .value(1))
                .andExpect(jsonPath("$.predictions[1].points")
                        .value(10));
    }

    @Test
    void shouldReturnCancelledPredictionInHistory()
            throws Exception {

        for (int i = 0; i < 7; i++) {
            bowlWicket();
        }

        predict(fan, 3, "0-5");

        for (int i = 0; i < 3; i++) {
            bowlWicket();
        }

        getPredictionHistory(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions.length()")
                        .value(1))
                .andExpect(jsonPath("$.predictions[0].over")
                        .value(3))
                .andExpect(jsonPath("$.predictions[0].status")
                        .value("CANCELLED"))
                .andExpect(jsonPath("$.predictions[0].points")
                        .value(0))
                .andExpect(jsonPath("$.predictions[0].scoredAt")
                        .isEmpty());
    }

    @Test
    void shouldIsolatePredictionHistoryByUserAndMatch()
            throws Exception {

        User secondFan = createFan("Second Fan");

        String secondToken =
                jwtService.generateToken(secondFan);

        PredictionResponse firstPrediction =
                predict(fan, 1, "0-5");

        getPredictionHistory(secondToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions").isEmpty());

        PredictionResponse secondPrediction =
                predict(secondFan, 1, "11+");

        getPredictionHistory(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions.length()")
                        .value(1))
                .andExpect(jsonPath("$.predictions[0].id")
                        .value(firstPrediction.id()))
                .andExpect(jsonPath("$.predictions[0].bucket")
                        .value("0-5"));

        getPredictionHistory(secondToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions.length()")
                        .value(1))
                .andExpect(jsonPath("$.predictions[0].id")
                        .value(secondPrediction.id()))
                .andExpect(jsonPath("$.predictions[0].bucket")
                        .value("11+"));

        String otherMatchId = createMatch();

        mockMvc.perform(
                        get(
                                "/api/matches/{matchId}/predictions/me",
                                otherMatchId
                        ).header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions").isEmpty());
    }

    @Test
    void shouldRejectUnauthenticatedPredictionHistory()
            throws Exception {

        mockMvc.perform(
                get("/api/matches/{matchId}/predictions/me", matchId)
        ).andExpect(status().isUnauthorized());

        getPredictionHistory("invalid-token")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturnNotFoundForUnknownPredictionMatch()
            throws Exception {

        mockMvc.perform(
                get(
                        "/api/matches/{matchId}/prediction-window",
                        "unknown-match"
                )
        ).andExpect(status().isNotFound());

        mockMvc.perform(
                get(
                        "/api/matches/{matchId}/predictions/me",
                        "unknown-match"
                ).header("Authorization", "Bearer " + token)
        ).andExpect(status().isNotFound());
    }
}
