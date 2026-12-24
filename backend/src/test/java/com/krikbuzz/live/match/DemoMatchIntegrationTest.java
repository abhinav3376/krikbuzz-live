package com.krikbuzz.live.match;

import com.krikbuzz.live.match.service.DemoMatchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("test")
class DemoMatchIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DemoMatchService demoMatchService;

    @Test
    void shouldConnectToTestDatabase() {
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class);

        assertThat(database).isEqualTo("krikbuzz_test");
    }

    @Test
    void shouldApplyFlywayMigrations() {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM flyway_schema_history
                WHERE success = true
                AND version IN ('1', '2', '3', '4')
                """, Long.class);

        assertThat(count).isEqualTo(4L);
    }

    @Test
    void shouldCreateAllCoreTables() {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.tables
                WHERE table_schema = 'public'
                AND table_name IN (
                    'matches', 'players', 'match_cycles',
                    'innings', 'overs', 'balls',
                    'users', 'predictions'
                )
                """, Long.class);

        assertThat(count).isEqualTo(8L);
    }

    @Test
    void shouldInitializeDemoMatch() {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM matches
                WHERE id = 'demo'
                AND team_a = 'India'
                AND team_b = 'Australia'
                AND status = 'LIVE'
                AND last_seq = 0
                """, Long.class);

        assertThat(count).isEqualTo(1L);
    }

    @Test
    void shouldInitializeBothTeams() {
        Long teamA = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM players
                WHERE match_id = 'demo' AND team_side = 'A'
                """, Long.class);

        Long teamB = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM players
                WHERE match_id = 'demo' AND team_side = 'B'
                """, Long.class);

        assertThat(teamA).isEqualTo(11L);
        assertThat(teamB).isEqualTo(11L);
    }

    @Test
    void shouldInitializeCorrectMatchState() {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM match_cycles c
                JOIN innings i ON i.cycle_id = c.id
                JOIN overs o ON o.innings_id = i.id
                WHERE c.match_id = 'demo'
                AND c.cycle_number = 1
                AND c.status = 'LIVE'
                AND i.innings_number = 1
                AND i.batting_side = 'A'
                AND i.status = 'LIVE'
                AND i.runs = 0
                AND i.wickets = 0
                AND i.legal_balls = 0
                AND o.over_number = 1
                AND o.status = 'OPEN'
                """, Long.class);

        assertThat(count).isEqualTo(1L);
    }

    @Test
    void shouldNotDuplicateDemoMatchOnReinitialization() {
        demoMatchService.initialize();
        demoMatchService.initialize();

        Long matches = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM matches WHERE id = 'demo'",
                Long.class);

        Long players = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM players WHERE match_id = 'demo'",
                Long.class);

        Long cycles = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM match_cycles WHERE match_id = 'demo'",
                Long.class);

        Long innings = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM innings i
                JOIN match_cycles c ON i.cycle_id = c.id
                WHERE c.match_id = 'demo'
                """, Long.class);

        Long overs = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM overs o
                JOIN innings i ON o.innings_id = i.id
                JOIN match_cycles c ON i.cycle_id = c.id
                WHERE c.match_id = 'demo'
                """, Long.class);

        assertThat(matches).isEqualTo(1L);
        assertThat(players).isEqualTo(22L);
        assertThat(cycles).isEqualTo(1L);
        assertThat(innings).isEqualTo(2L);
        assertThat(overs).isEqualTo(1L);
    }
}