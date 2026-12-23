package com.krikbuzz.live.match.service;

import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.repository.*;
import com.krikbuzz.live.match.scoring.DeliveryOutcome;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK
)
@ActiveProfiles("test")
@Transactional
class BallProcessingIntegrationTest {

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
    private BallRepository ballRepository;

    @Autowired
    private PlayerRepository playerRepository;

    private String matchId;

    @BeforeEach
    void setUp() {

        matchId = "test-" + UUID.randomUUID();

        Match match = new Match(
                matchId, "India", "Australia", 2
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

        MatchCycle cycle = matchCycleRepository.saveAndFlush(
                new MatchCycle(matchId, 1)
        );

        Innings first = new Innings(cycle.getId(), 1, 'A');
        first.start();

        inningsRepository.saveAndFlush(first);

        inningsRepository.saveAndFlush(
                new Innings(cycle.getId(), 2, 'B')
        );

        overRepository.saveAndFlush(
                new Over(first.getId(), 1)
        );
    }

    private Ball deliver(int runs) {
        return ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        runs, 0, ExtraType.NONE, false)
        );
    }

    private Ball wicket() {
        return ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        0, 0, ExtraType.NONE, true)
        );
    }

    private MatchCycle activeCycle() {
        return matchCycleRepository
                .findByMatchIdAndStatus(
                        matchId, CycleStatus.LIVE)
                .orElseThrow();
    }

    private Innings activeInnings() {
        return inningsRepository
                .findByCycleIdAndStatus(
                        activeCycle().getId(),
                        InningsStatus.LIVE)
                .orElseThrow();
    }

    private Over activeOver() {
        return overRepository
                .findFirstByInningsIdOrderByOverNumberDesc(
                        activeInnings().getId())
                .orElseThrow();
    }

    @Test
    void shouldPersistFirstDelivery() {

        Ball ball = deliver(4);

        ballRepository.flush();

        Ball stored = ballRepository
                .findById(ball.getId())
                .orElseThrow();

        assertEquals(1L, stored.getSeq());
        assertEquals(4, stored.getScoreAfter());
        assertEquals(1, stored.getLegalBallsAfter());

        assertEquals(4, activeInnings().getRuns());
        assertEquals(1, activeInnings().getLegalBalls());

        assertEquals(
                1L,
                matchRepository.findById(matchId)
                        .orElseThrow().getLastSeq()
        );
    }

    @Test
    void shouldGenerateIncreasingSequenceNumbers() {

        for (int i = 1; i <= 5; i++) {
            Ball ball = deliver(1);
            assertEquals((long) i, ball.getSeq());
        }

        assertEquals(5, activeInnings().getRuns());
        assertEquals(5, activeInnings().getLegalBalls());
    }

    @Test
    void wideShouldNotConsumeLegalDelivery() {

        Ball ball = ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        0, 1, ExtraType.WIDE, false)
        );

        assertFalse(ball.isLegal());
        assertEquals(1, activeInnings().getRuns());
        assertEquals(0, activeInnings().getLegalBalls());
        assertEquals(0, activeOver().getLegalBalls());
        assertEquals(OverStatus.LOCKED, activeOver().getStatus());
    }

    @Test
    void shouldRotateStrikeAfterSingle() {

        deliver(0);

        Long striker = activeInnings().getStrikerId();
        Long nonStriker = activeInnings().getNonStrikerId();

        deliver(1);

        assertEquals(
                nonStriker,
                activeInnings().getStrikerId()
        );

        assertEquals(
                striker,
                activeInnings().getNonStrikerId()
        );
    }

    @Test
    void shouldReplaceDismissedBatter() {

        deliver(0);

        Long oldStriker = activeInnings().getStrikerId();

        Ball ball = wicket();

        assertTrue(ball.isWicket());
        assertEquals(oldStriker, ball.getDismissedPlayerId());

        assertEquals(1, activeInnings().getWickets());

        assertNotEquals(
                oldStriker,
                activeInnings().getStrikerId()
        );

        assertEquals(
                3,
                activeInnings().getNextBatterIndex()
        );
    }

    @Test
    void shouldCreateNextOverAfterSixLegalBalls() {

        deliver(0);

        Long firstOverId = activeOver().getId();

        for (int i = 0; i < 5; i++) {
            deliver(0);
        }

        Over firstOver = overRepository
                .findById(firstOverId)
                .orElseThrow();

        assertEquals(6, firstOver.getLegalBalls());
        assertEquals(OverStatus.SCORED, firstOver.getStatus());

        assertEquals(2, activeOver().getOverNumber());
        assertEquals(OverStatus.OPEN, activeOver().getStatus());
        assertEquals(0, activeOver().getLegalBalls());
    }

    @Test
    void shouldChangeBowlerAfterOver() {

        deliver(0);

        Long firstBowler = activeInnings().getCurrentBowlerId();

        for (int i = 0; i < 5; i++) {
            deliver(0);
        }

        assertNotEquals(
                firstBowler,
                activeInnings().getCurrentBowlerId()
        );
    }

    @Test
    void shouldStartSecondInningsAfterBallLimit() {

        for (int i = 0; i < 12; i++) {
            deliver(1);
        }

        Innings first = inningsRepository
                .findByCycleIdAndInningsNumber(
                        activeCycle().getId(), 1)
                .orElseThrow();

        assertEquals(InningsStatus.COMPLETED, first.getStatus());
        assertEquals(12, first.getRuns());
        assertEquals(12, first.getLegalBalls());

        assertEquals(2, activeInnings().getInningsNumber());
        assertEquals('B', activeInnings().getBattingSide());
        assertEquals(0, activeInnings().getRuns());
        assertEquals(1, activeOver().getOverNumber());
    }

    @Test
    void shouldEndInningsAfterTenWickets() {

        for (int i = 0; i < 10; i++) {
            wicket();
        }

        Innings first = inningsRepository
                .findByCycleIdAndInningsNumber(
                        activeCycle().getId(), 1)
                .orElseThrow();

        assertEquals(10, first.getWickets());
        assertEquals(InningsStatus.COMPLETED, first.getStatus());
        assertEquals(2, activeInnings().getInningsNumber());
    }

    @Test
    void shouldStartNewCycleWithoutResettingSequence() {

        Long firstCycleId = activeCycle().getId();

        for (int i = 0; i < 12; i++) {
            deliver(0);
        }

        Ball winningBall = deliver(1);

        assertEquals(13L, winningBall.getSeq());

        MatchCycle completedCycle = matchCycleRepository
                .findById(firstCycleId)
                .orElseThrow();

        assertEquals(
                CycleStatus.COMPLETED,
                completedCycle.getStatus()
        );

        assertEquals(2, activeCycle().getCycleNumber());
        assertEquals(1, activeInnings().getInningsNumber());

        Ball nextBall = deliver(4);

        assertEquals(14L, nextBall.getSeq());
        assertEquals(4, nextBall.getScoreAfter());
    }
}