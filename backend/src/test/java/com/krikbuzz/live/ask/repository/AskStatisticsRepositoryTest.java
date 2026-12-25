package com.krikbuzz.live.ask.repository;

import com.krikbuzz.live.ask.dto.MatchAggregateStats;
import com.krikbuzz.live.ask.dto.PlayerMatchStats;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AskStatisticsRepositoryTest {

    @Autowired
    private AskStatisticsRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldReturnDemoMatchRoster() {

        List<String> players =
                repository.findPlayerNames("demo");

        assertEquals(22, players.size());

        assertTrue(players.contains("Virat Kohli"));

        assertTrue(players.contains("Jasprit Bumrah"));

        assertTrue(players.contains("Pat Cummins"));
    }

    @Test
    void shouldReturnEmptyRosterForUnknownMatch() {

        assertTrue(
                repository.findPlayerNames(
                        "non-existent-ask-match"
                ).isEmpty()
        );
    }

    @Test
    void shouldFindActiveDemoCycle() {

        assertTrue(
                repository.findActiveCycleId("demo")
                        .isPresent()
        );
    }

    @Test
    void shouldNotFindCycleForUnknownMatch() {

        assertTrue(
                repository.findActiveCycleId(
                        "non-existent-ask-match"
                ).isEmpty()
        );
    }

    @Test
    void shouldReturnStatisticsForEveryPlayer() {

        long cycleId = repository
                .findActiveCycleId("demo")
                .orElseThrow();

        List<PlayerMatchStats> players =
                repository.findPlayerStatistics(
                        "demo",
                        cycleId
                );

        assertEquals(22, players.size());

        assertTrue(
                players.stream().allMatch(
                        player -> player.runs() >= 0
                                && player.wickets() >= 0
                                && player.ballsFaced() >= 0
                                && player.runsConceded() >= 0
                )
        );
    }

    @Test
    void shouldReturnZeroStatisticsForNonExistentCycle() {

        List<PlayerMatchStats> players =
                repository.findPlayerStatistics(
                        "demo",
                        -1L
                );

        assertEquals(22, players.size());

        for (PlayerMatchStats player : players) {

            assertEquals(0, player.runs());

            assertEquals(0, player.wickets());

            assertEquals(0, player.ballsFaced());

            assertEquals(0, player.legalBallsBowled());

            assertEquals(0, player.runsConceded());

            assertEquals(0, player.deliveriesFaced());

            assertEquals(0, player.deliveriesBowled());
        }
    }

    @Test
    void shouldReturnZeroMatchAggregatesForEmptyCycle() {

        MatchAggregateStats stats =
                repository.findMatchStatistics(
                        "demo",
                        -1L
                );

        assertEquals(0, stats.totalDeliveries());

        assertEquals(0, stats.legalDeliveries());

        assertEquals(0, stats.totalRuns());

        assertEquals(0, stats.totalWickets());

        assertEquals(0, stats.totalBoundaries());

        assertEquals(0, stats.totalExtras());
    }

    @Test
    void shouldMatchPersistedInningsRuns() {

        long cycleId = repository
                .findActiveCycleId("demo")
                .orElseThrow();

        Long expectedRuns = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(runs), 0)
                FROM innings
                WHERE cycle_id = ?
                """,
                Long.class,
                cycleId
        );

        MatchAggregateStats stats =
                repository.findMatchStatistics(
                        "demo",
                        cycleId
                );

        assertNotNull(expectedRuns);

        assertEquals(
                expectedRuns.longValue(),
                stats.totalRuns()
        );
    }

    @Test
    void shouldMatchPersistedInningsWickets() {

        long cycleId = repository
                .findActiveCycleId("demo")
                .orElseThrow();

        Long expectedWickets = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(wickets), 0)
                FROM innings
                WHERE cycle_id = ?
                """,
                Long.class,
                cycleId
        );

        MatchAggregateStats stats =
                repository.findMatchStatistics(
                        "demo",
                        cycleId
                );

        assertNotNull(expectedWickets);

        assertEquals(
                expectedWickets.longValue(),
                stats.totalWickets()
        );
    }

    @Test
    void shouldMatchPersistedLegalDeliveries() {

        long cycleId = repository
                .findActiveCycleId("demo")
                .orElseThrow();

        Long expectedLegalBalls = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(legal_balls), 0)
                FROM innings
                WHERE cycle_id = ?
                """,
                Long.class,
                cycleId
        );

        MatchAggregateStats stats =
                repository.findMatchStatistics(
                        "demo",
                        cycleId
                );

        assertNotNull(expectedLegalBalls);

        assertEquals(
                expectedLegalBalls.longValue(),
                stats.legalDeliveries()
        );
    }

    @Test
    void shouldReconcilePlayerRunsAndMatchExtras() {

        long cycleId = repository
                .findActiveCycleId("demo")
                .orElseThrow();

        long batterRuns = repository
                .findPlayerStatistics("demo", cycleId)
                .stream()
                .mapToLong(PlayerMatchStats::runs)
                .sum();

        MatchAggregateStats stats =
                repository.findMatchStatistics(
                        "demo",
                        cycleId
                );

        assertEquals(
                stats.totalRuns(),
                batterRuns + stats.totalExtras()
        );
    }

    @Test
    void shouldReconcileExtraCategories() {

        long cycleId = repository
                .findActiveCycleId("demo")
                .orElseThrow();

        MatchAggregateStats stats =
                repository.findMatchStatistics(
                        "demo",
                        cycleId
                );

        assertEquals(
                stats.totalExtras(),

                stats.wides()
                        + stats.noBalls()
                        + stats.byes()
                        + stats.legByes()
        );
    }

    @Test
    void shouldReconcilePlayerBoundaries() {

        long cycleId = repository
                .findActiveCycleId("demo")
                .orElseThrow();

        List<PlayerMatchStats> players =
                repository.findPlayerStatistics(
                        "demo",
                        cycleId
                );

        MatchAggregateStats stats =
                repository.findMatchStatistics(
                        "demo",
                        cycleId
                );

        assertEquals(
                stats.fours(),
                players.stream()
                        .mapToLong(PlayerMatchStats::fours)
                        .sum()
        );

        assertEquals(
                stats.sixes(),
                players.stream()
                        .mapToLong(PlayerMatchStats::sixes)
                        .sum()
        );
    }

    @Test
    void shouldReconcileBowlerLegalDeliveries() {

        long cycleId = repository
                .findActiveCycleId("demo")
                .orElseThrow();

        long bowlerDeliveries = repository
                .findPlayerStatistics("demo", cycleId)
                .stream()
                .mapToLong(PlayerMatchStats::legalBallsBowled)
                .sum();

        MatchAggregateStats stats =
                repository.findMatchStatistics(
                        "demo",
                        cycleId
                );

        assertEquals(
                stats.legalDeliveries(),
                bowlerDeliveries
        );
    }

    @Test
    void shouldReconcileBowlerRunsConceded() {

        long cycleId = repository
                .findActiveCycleId("demo")
                .orElseThrow();

        long concededRuns = repository
                .findPlayerStatistics("demo", cycleId)
                .stream()
                .mapToLong(PlayerMatchStats::runsConceded)
                .sum();

        MatchAggregateStats stats =
                repository.findMatchStatistics(
                        "demo",
                        cycleId
                );

        assertEquals(
                stats.totalRuns()
                        - stats.byes()
                        - stats.legByes(),

                concededRuns
        );
    }
}