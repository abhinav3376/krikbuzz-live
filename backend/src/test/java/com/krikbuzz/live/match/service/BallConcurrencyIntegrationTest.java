package com.krikbuzz.live.match.service;

import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.repository.*;
import com.krikbuzz.live.match.scoring.DeliveryOutcome;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK
)
@ActiveProfiles("test")
class BallConcurrencyIntegrationTest {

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
    private BallRepository ballRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String matchId;

    @BeforeEach
    void setUp() {

        matchId = "concurrency-" + UUID.randomUUID();

        transactionTemplate.executeWithoutResult(status -> {

            Match match = new Match(
                    matchId, "India", "Australia", 20
            );

            match.start();
            matchRepository.saveAndFlush(match);

            List<Player> players = new ArrayList<>();

            for (char side : new char[]{'A', 'B'}) {

                for (int i = 0; i < 11; i++) {

                    PlayerRole role = i < 6
                            ? PlayerRole.BATTER
                            : PlayerRole.BOWLER;

                    players.add(new Player(
                            matchId,
                            "Player-" + side + "-" + i,
                            side,
                            role
                    ));
                }
            }

            playerRepository.saveAllAndFlush(players);

            MatchCycle cycle =
                    matchCycleRepository.saveAndFlush(
                            new MatchCycle(matchId, 1)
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
    }

    @AfterEach
    void cleanUp() {

        transactionTemplate.executeWithoutResult(status -> {

            jdbcTemplate.update("""
                    DELETE FROM balls
                    WHERE match_id = ?
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM overs
                    WHERE innings_id IN (
                        SELECT i.id
                        FROM innings i
                        JOIN match_cycles c
                        ON i.cycle_id = c.id
                        WHERE c.match_id = ?
                    )
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM innings
                    WHERE cycle_id IN (
                        SELECT id FROM match_cycles
                        WHERE match_id = ?
                    )
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM match_cycles
                    WHERE match_id = ?
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM players
                    WHERE match_id = ?
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM matches
                    WHERE id = ?
                    """, matchId);
        });
    }

    private Ball deliver() {

        return ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        1, 0, ExtraType.NONE, false)
        );
    }

    @Test
    void concurrentDeliveriesShouldHaveUniqueSequences()
            throws Exception {

        int totalDeliveries = 20;

        ExecutorService executor =
                Executors.newFixedThreadPool(4);

        CountDownLatch startSignal = new CountDownLatch(1);

        List<Future<Long>> futures = new ArrayList<>();

        try {

            for (int i = 0; i < totalDeliveries; i++) {

                futures.add(executor.submit(() -> {

                    startSignal.await();

                    return deliver().getSeq();
                }));
            }

            startSignal.countDown();

            List<Long> sequences = new ArrayList<>();

            for (Future<Long> future : futures) {

                sequences.add(
                        future.get(30, TimeUnit.SECONDS)
                );
            }

            sequences.sort(Long::compareTo);

            assertEquals(totalDeliveries, sequences.size());

            for (int i = 0; i < totalDeliveries; i++) {

                assertEquals(
                        (long) i + 1,
                        sequences.get(i)
                );
            }

            Match match = matchRepository
                    .findById(matchId)
                    .orElseThrow();

            assertEquals(
                    totalDeliveries,
                    match.getLastSeq()
            );

            MatchCycle cycle = matchCycleRepository
                    .findByMatchIdAndStatus(
                            matchId, CycleStatus.LIVE)
                    .orElseThrow();

            Innings innings = inningsRepository
                    .findByCycleIdAndStatus(
                            cycle.getId(),
                            InningsStatus.LIVE)
                    .orElseThrow();

            assertEquals(20, innings.getRuns());
            assertEquals(20, innings.getLegalBalls());
            assertEquals("3.2", innings.getOvers());

            Long storedBalls = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM balls
                    WHERE match_id = ?
                    """,
                    Long.class,
                    matchId
            );

            assertEquals(20L, storedBalls.longValue());

        } finally {

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(
                            30, TimeUnit.SECONDS)
            );
        }
    }

    @Test
    void failedTransactionShouldRollbackDelivery() {

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(
                        status -> {

                            deliver();

                            throw new IllegalStateException(
                                    "Intentional transaction failure"
                            );
                        }
                )
        );

        Match match = matchRepository
                .findById(matchId)
                .orElseThrow();

        assertEquals(0L, match.getLastSeq());

        assertTrue(
                ballRepository
                        .findFirstByMatchIdOrderBySeqDesc(matchId)
                        .isEmpty()
        );

        MatchCycle cycle = matchCycleRepository
                .findByMatchIdAndStatus(
                        matchId, CycleStatus.LIVE)
                .orElseThrow();

        Innings innings = inningsRepository
                .findByCycleIdAndStatus(
                        cycle.getId(),
                        InningsStatus.LIVE)
                .orElseThrow();

        assertEquals(0, innings.getRuns());
        assertEquals(0, innings.getLegalBalls());
        assertFalse(innings.isPlayingStateInitialized());

        Over over = overRepository
                .findByInningsIdAndOverNumber(
                        innings.getId(), 1)
                .orElseThrow();

        assertEquals(OverStatus.OPEN, over.getStatus());
        assertEquals(0, over.getTotalRuns());

        Ball nextBall = deliver();

        assertEquals(1L, nextBall.getSeq());
        assertEquals(1, nextBall.getScoreAfter());
    }
}