package com.krikbuzz.live.ask.service;

import com.krikbuzz.live.ask.dto.AskIntent;
import com.krikbuzz.live.ask.dto.ClassifiedQuestion;
import com.krikbuzz.live.ask.dto.MatchAggregateStats;
import com.krikbuzz.live.ask.dto.PlayerMatchStats;
import com.krikbuzz.live.ask.dto.OverMatchStats;

import com.krikbuzz.live.ask.repository.AskStatisticsRepository;
import com.krikbuzz.live.ask.repository.RecentDeliveryRepository;

import com.krikbuzz.live.match.dto.MatchResponse;
import com.krikbuzz.live.match.service.MatchQueryService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GroundedAnswerServiceTest {

    private MatchQueryService matchQueryService;

    private AskStatisticsRepository statisticsRepository;

    private RecentDeliveryRepository recentDeliveryRepository;

    private GroundedAnswerService service;

    private MatchResponse match;

    @BeforeEach
    void setUp() {

        matchQueryService =
                mock(MatchQueryService.class);

        statisticsRepository =
                mock(AskStatisticsRepository.class);

        recentDeliveryRepository =
                mock(RecentDeliveryRepository.class);

        service = new GroundedAnswerService(
                matchQueryService,
                statisticsRepository,
                recentDeliveryRepository
        );

        match = mock(MatchResponse.class);

        when(match.id()).thenReturn("demo");

        when(match.innings()).thenReturn(2);

        when(match.cycleNumber()).thenReturn(7);

        when(match.lastSeq()).thenReturn(1000L);

        when(match.battingTeam()).thenReturn("India");

        when(match.bowlingTeam()).thenReturn("Australia");

        when(match.runs()).thenReturn(120);

        when(match.wickets()).thenReturn(3);

        when(match.legalBalls()).thenReturn(90);

        when(match.overs()).thenReturn("15.0");

        when(match.runRate()).thenReturn(8.0);

        when(match.oversPerInnings()).thenReturn(20);

        when(match.target()).thenReturn(151);

        when(match.striker()).thenReturn("Virat Kohli");

        when(match.nonStriker()).thenReturn("Rohit Sharma");

        when(match.bowler()).thenReturn("Pat Cummins");

        when(matchQueryService.getMatches())
                .thenReturn(List.of(match));

        when(statisticsRepository.findActiveCycleId("demo"))
                .thenReturn(Optional.of(77L));
    }

    private String answer(AskIntent intent) {

        return service.answer(
                "demo",
                ClassifiedQuestion.of(intent)
        );
    }

    private PlayerMatchStats kohli() {

        return new PlayerMatchStats(
                "Virat Kohli",
                48,
                30,
                5,
                2,
                0,
                0,
                0,
                30,
                0
        );
    }

    private PlayerMatchStats cummins() {

        return new PlayerMatchStats(
                "Pat Cummins",
                0,
                0,
                0,
                0,
                3,
                18,
                24,
                0,
                19
        );
    }

    @Test
    void shouldReturnExactCurrentScore() {

        String result = answer(AskIntent.CURRENT_SCORE);

        assertTrue(result.contains("India is 120/3"));

        assertTrue(result.contains("15.0 overs"));
    }

    @Test
    void shouldIncludeSnapshotReference() {

        String result = answer(AskIntent.CURRENT_SCORE);

        assertTrue(result.contains("Match cycle 7"));

        assertTrue(
                result.contains("delivery sequence 1000")
        );
    }

    @Test
    void shouldReturnCurrentRunRate() {

        assertTrue(
                answer(AskIntent.CURRENT_RUN_RATE)
                        .contains("8.00 runs per over")
        );
    }

    @Test
    void shouldReturnCurrentWickets() {

        assertTrue(
                answer(AskIntent.CURRENT_WICKETS)
                        .contains("lost 3 wickets")
        );
    }

    @Test
    void shouldReturnCurrentOvers() {

        String result = answer(AskIntent.CURRENT_OVERS);

        assertTrue(result.contains("15.0 overs"));

        assertTrue(result.contains("90 legal deliveries"));
    }

    @Test
    void shouldReturnBattingTeam() {

        assertTrue(
                answer(AskIntent.BATTING_TEAM)
                        .contains("India is currently batting")
        );
    }

    @Test
    void shouldReturnBowlingTeam() {

        assertTrue(
                answer(AskIntent.BOWLING_TEAM)
                        .contains("Australia is currently bowling")
        );
    }

    @Test
    void shouldReturnCurrentBatters() {

        String result = answer(AskIntent.CURRENT_BATTERS);

        assertTrue(result.contains("Virat Kohli"));

        assertTrue(result.contains("Rohit Sharma"));
    }

    @Test
    void shouldReturnCurrentBowler() {

        assertTrue(
                answer(AskIntent.CURRENT_BOWLER)
                        .contains("Pat Cummins")
        );
    }

    @Test
    void shouldReturnTarget() {

        assertTrue(
                answer(AskIntent.TARGET)
                        .contains("151 runs to win")
        );
    }

    @Test
    void shouldCalculateRunsRequired() {

        String result = answer(AskIntent.RUNS_REQUIRED);

        assertTrue(result.contains("31 runs"));

        assertTrue(
                result.contains("30 remaining legal deliveries")
        );
    }

    @Test
    void shouldCalculateBallsRemaining() {

        assertTrue(
                answer(AskIntent.BALLS_REMAINING)
                        .contains("30 legal deliveries remaining")
        );
    }

    @Test
    void shouldCalculateRequiredRunRate() {

        assertTrue(
                answer(AskIntent.REQUIRED_RUN_RATE)
                        .contains("6.20 runs per over")
        );
    }

    @Test
    void shouldHandleUnavailableTarget() {

        when(match.target()).thenReturn(null);

        assertTrue(
                answer(AskIntent.TARGET)
                        .contains("not been established")
        );
    }

    @Test
    void shouldNotCalculateRequiredRateBeforeChase() {

        when(match.target()).thenReturn(null);

        assertTrue(
                answer(AskIntent.REQUIRED_RUN_RATE)
                        .contains("only available during the chase")
        );
    }

    @Test
    void shouldHandleZeroRemainingDeliveries() {

        when(match.legalBalls()).thenReturn(120);

        assertTrue(
                answer(AskIntent.REQUIRED_RUN_RATE)
                        .contains("No legal deliveries remain")
        );
    }

    @Test
    void shouldHandleReachedTarget() {

        when(match.runs()).thenReturn(151);

        assertTrue(
                answer(AskIntent.REQUIRED_RUN_RATE)
                        .contains("target has already been reached")
        );
    }

    @Test
    void shouldReturnTopBatter() {

        when(statisticsRepository.findPlayerStatistics(
                "demo",
                77L
        )).thenReturn(List.of(kohli(), cummins()));

        String result = answer(AskIntent.TOP_BATTER);

        assertTrue(result.contains("Virat Kohli"));

        assertTrue(result.contains("48 runs"));
    }

    @Test
    void shouldReturnTopBowler() {

        when(statisticsRepository.findPlayerStatistics(
                "demo",
                77L
        )).thenReturn(List.of(kohli(), cummins()));

        String result = answer(AskIntent.TOP_BOWLER);

        assertTrue(result.contains("Pat Cummins"));

        assertTrue(result.contains("3 wickets"));
    }

    @Test
    void shouldReturnPlayerBattingStatistics() {

        when(statisticsRepository.findPlayerStatistics(
                "demo",
                77L
        )).thenReturn(List.of(kohli()));

        String result = service.answer(
                "demo",
                ClassifiedQuestion.forPlayer(
                        AskIntent.PLAYER_BATTING_STATS,
                        "Virat Kohli"
                )
        );

        assertTrue(result.contains("48 runs"));

        assertTrue(result.contains("30 balls"));

        assertTrue(result.contains("5 fours"));

        assertTrue(result.contains("2 sixes"));

        assertTrue(result.contains("160.00"));
    }

    @Test
    void shouldReturnPlayerBowlingStatistics() {

        when(statisticsRepository.findPlayerStatistics(
                "demo",
                77L
        )).thenReturn(List.of(cummins()));

        String result = service.answer(
                "demo",
                ClassifiedQuestion.forPlayer(
                        AskIntent.PLAYER_BOWLING_STATS,
                        "Pat Cummins"
                )
        );

        assertTrue(result.contains("3 wickets"));

        assertTrue(result.contains("24 runs"));

        assertTrue(result.contains("3.0 overs"));

        assertTrue(result.contains("8.00"));
    }

    @Test
    void shouldRejectUnknownPlayer() {

        when(statisticsRepository.findPlayerStatistics(
                "demo",
                77L
        )).thenReturn(List.of(kohli()));

        String result = service.answer(
                "demo",
                ClassifiedQuestion.forPlayer(
                        AskIntent.PLAYER_RUNS,
                        "Unknown Player"
                )
        );

        assertTrue(
                result.contains("could not uniquely identify")
        );
    }

    @Test
    void shouldReturnMatchBoundaries() {

        when(statisticsRepository.findMatchStatistics(
                "demo",
                77L
        )).thenReturn(
                new MatchAggregateStats(
                        100,
                        90,
                        120,
                        3,
                        10,
                        4,
                        12,
                        5,
                        3,
                        2,
                        2
                )
        );

        String result = answer(AskIntent.MATCH_BOUNDARIES);

        assertTrue(result.contains("14 boundaries"));

        assertTrue(result.contains("10 fours"));

        assertTrue(result.contains("4 sixes"));
    }

    @Test
    void shouldReturnLastCompletedOver() {

        when(recentDeliveryRepository.findLastCompletedOver(
                "demo",
                77L
        )).thenReturn(
                Optional.of(
                        new OverMatchStats(
                                2,
                                15,
                                12,
                                1,
                                6,
                                "India"
                        )
                )
        );

        String result = answer(AskIntent.LAST_OVER);

        assertTrue(result.contains("12 runs"));

        assertTrue(result.contains("1 wickets"));

        assertTrue(result.contains("over 15"));

        assertTrue(result.contains("innings 2"));
    }

    @Test
    void shouldHandleMissingLatestDelivery() {

        when(recentDeliveryRepository.findLatestBallSequence(
                "demo",
                77L
        )).thenReturn(Optional.empty());

        assertTrue(
                answer(AskIntent.LAST_BALL)
                        .contains("No deliveries have been recorded")
        );
    }

    @Test
    void shouldRefuseUnsupportedQuestion() {

        String result = answer(AskIntent.UNSUPPORTED);

        assertTrue(
                result.contains("recorded data")
        );

        verifyNoInteractions(
                statisticsRepository,
                recentDeliveryRepository
        );
    }

    @Test
    void shouldHandleMissingActiveCycle() {

        when(statisticsRepository.findActiveCycleId("demo"))
                .thenReturn(Optional.empty());

        assertTrue(
                answer(AskIntent.CURRENT_SCORE)
                        .contains("no active innings")
        );
    }

    @Test
    void shouldRejectUnknownMatch() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,

                () -> service.answer(
                        "unknown-match",
                        ClassifiedQuestion.of(
                                AskIntent.CURRENT_SCORE
                        )
                )
        );

        assertEquals(
                404,
                exception.getStatusCode().value()
        );
    }

    @Test
    void shouldReturnGroundedInningsSummary() {

        String result = answer(AskIntent.INNINGS_SUMMARY);

        assertTrue(result.contains("120/3"));

        assertTrue(result.contains("8.00"));

        assertTrue(result.contains("Wickets remaining: 7"));

        assertTrue(
                result.contains("Legal deliveries remaining: 30")
        );

        assertTrue(result.contains("31 runs"));
    }

    @Test
    void shouldCalculatePlayerStrikeRateCorrectly() {

        assertEquals(
                160.0,
                kohli().strikeRate(),
                0.001
        );
    }

    @Test
    void shouldCalculateBowlerEconomyCorrectly() {

        assertEquals(
                8.0,
                cummins().economyRate(),
                0.001
        );
    }

    @Test
    void shouldHandleZeroDenominator() {

        PlayerMatchStats player = new PlayerMatchStats(
                "Test Player",
                0,
                0,
                0,
                0,
                0,
                0,
                0,
                0,
                0
        );

        assertEquals(0.0, player.strikeRate());

        assertEquals(0.0, player.economyRate());

        assertEquals("0.0", player.bowlingOvers());
    }
}