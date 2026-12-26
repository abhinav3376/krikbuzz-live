package com.krikbuzz.live.summary;

import com.krikbuzz.live.summary.dto.SummarySource;
import com.krikbuzz.live.summary.repository.InningsStatisticsRepository;
import com.krikbuzz.live.summary.repository.InningsSummaryRepository;
import com.krikbuzz.live.summary.service.InningsSummaryService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InningsSummaryIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private InningsStatisticsRepository statisticsRepository;

    @Autowired
    private InningsSummaryRepository summaryRepository;

    @Autowired
    private InningsSummaryService summaryService;

    @Autowired
    private MockMvc mockMvc;

    private String matchId;
    private Long cycleId;
    private Long inningsId;

    private final List<String> highlights = List.of(
            "India finished on 11/1.",
            "The innings included one four and one six.",
            "Australia took one wicket."
    );

    @BeforeEach
    void setUp() {
        matchId = "summary-" + UUID.randomUUID();

        jdbcTemplate.update("""
                INSERT INTO matches (
                    id, team_a, team_b, status,
                    overs_per_innings, last_seq
                )
                VALUES (?, 'India', 'Australia', 'LIVE', 20, 4)
                """, matchId);

        cycleId = jdbcTemplate.queryForObject("""
                INSERT INTO match_cycles (
                    match_id, cycle_number, status, started_at
                )
                VALUES (?, 1, 'LIVE', CURRENT_TIMESTAMP)
                RETURNING id
                """, Long.class, matchId);

        inningsId = jdbcTemplate.queryForObject("""
                INSERT INTO innings (
                    cycle_id, innings_number, batting_side,
                    runs, wickets, legal_balls, status,
                    started_at, completed_at
                )
                VALUES (
                    ?, 1, 'A', 11, 1, 3, 'COMPLETED',
                    CURRENT_TIMESTAMP - INTERVAL '10 minutes',
                    CURRENT_TIMESTAMP - INTERVAL '5 minutes'
                )
                RETURNING id
                """, Long.class, cycleId);

        Long batterId = jdbcTemplate.queryForObject("""
                INSERT INTO players (
                    match_id, name, team_side, player_role
                )
                VALUES (?, 'Virat Kohli', 'A', 'BATTER')
                RETURNING id
                """, Long.class, matchId);

        Long bowlerId = jdbcTemplate.queryForObject("""
                INSERT INTO players (
                    match_id, name, team_side, player_role
                )
                VALUES (?, 'Mitchell Starc', 'B', 'BOWLER')
                RETURNING id
                """, Long.class, matchId);

        Long overId = jdbcTemplate.queryForObject("""
                INSERT INTO overs (
                    innings_id, over_number, total_runs,
                    legal_balls, wickets, status,
                    started_at, completed_at
                )
                VALUES (
                    ?, 1, 11, 3, 1, 'SCORED',
                    CURRENT_TIMESTAMP - INTERVAL '10 minutes',
                    CURRENT_TIMESTAMP - INTERVAL '5 minutes'
                )
                RETURNING id
                """, Long.class, inningsId);

        insertBall(overId, batterId, bowlerId,
                1, 4, 0, "NONE", true, false, 4, 0, 1);

        insertBall(overId, batterId, bowlerId,
                2, 0, 1, "WIDE", false, false, 5, 0, 1);

        insertBall(overId, batterId, bowlerId,
                3, 6, 0, "NONE", true, false, 11, 0, 2);

        insertBall(overId, batterId, bowlerId,
                4, 0, 0, "NONE", true, true, 11, 1, 3);
    }

    private void insertBall(
            Long overId,
            Long batterId,
            Long bowlerId,
            int seq,
            int batterRuns,
            int extraRuns,
            String extraType,
            boolean legal,
            boolean wicket,
            int scoreAfter,
            int wicketsAfter,
            int legalBallsAfter
    ) {
        jdbcTemplate.update("""
                INSERT INTO balls (
                    match_id, cycle_id, over_id,
                    seq, delivery_number,
                    batter_id, bowler_id,
                    batter_runs, extra_runs, extra_type,
                    is_legal, is_wicket, dismissed_player_id,
                    score_after, wickets_after, legal_balls_after
                )
                VALUES (
                    ?, ?, ?, ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?, ?, ?
                )
                """,
                matchId, cycleId, overId,
                seq, seq,
                batterId, bowlerId,
                batterRuns, extraRuns, extraType,
                legal, wicket, wicket ? batterId : null,
                scoreAfter, wicketsAfter, legalBallsAfter
        );
    }

    @Test
    void shouldCalculateCompletedInningsStatistics() {
        var stats = statisticsRepository
                .findCompletedInnings(inningsId)
                .orElseThrow();

        assertEquals(matchId, stats.matchId());
        assertEquals("India", stats.battingTeam());
        assertEquals("Australia", stats.bowlingTeam());

        assertEquals(11, stats.runs());
        assertEquals(1, stats.wickets());
        assertEquals(3, stats.legalBalls());
        assertEquals(4, stats.totalDeliveries());

        assertEquals(1, stats.fours());
        assertEquals(1, stats.sixes());
        assertEquals(1, stats.extras());

        assertEquals("0.3", stats.overs());
        assertEquals(22.0, stats.runRate(), 0.0001);
        assertNull(stats.target());
    }

    @Test
    void shouldCalculateAccuratePlayerStatistics() {
        var stats = statisticsRepository
                .findCompletedInnings(inningsId)
                .orElseThrow();

        assertEquals("Virat Kohli", stats.topBatter());
        assertEquals(10, stats.topBatterRuns());
        assertEquals(3, stats.topBatterBalls());

        assertEquals("Mitchell Starc", stats.topBowler());
        assertEquals(1, stats.topBowlerWickets());
        assertEquals(11, stats.topBowlerRunsConceded());
        assertEquals(3, stats.topBowlerLegalBalls());
    }

    @Test
    void shouldReturnEmptyForUnknownInnings() {
        assertTrue(statisticsRepository
                .findCompletedInnings(-1L)
                .isEmpty());
    }

    @Test
    void shouldPersistFactualSummary() {
        var summary = summaryRepository
                .saveFallback(inningsId, highlights)
                .orElseThrow();

        assertEquals("innings_summary", summary.type());
        assertEquals(matchId, summary.matchId());
        assertEquals(inningsId, summary.inningsId());
        assertEquals(highlights, summary.highlights());
        assertEquals(SummarySource.FALLBACK, summary.source());
        assertNull(summary.model());
        assertNotNull(summary.createdAt());
        assertNotNull(summary.updatedAt());
    }

    @Test
    void shouldPreventDuplicateSummaries() {
        assertTrue(summaryRepository
                .saveFallback(inningsId, highlights)
                .isPresent());

        assertTrue(summaryRepository
                .saveFallback(inningsId, highlights)
                .isEmpty());

        assertEquals(1,
                summaryRepository.findRecent(matchId, 10).size());
    }

    @Test
    void shouldUpgradeFallbackToAiSummary() {
        summaryRepository.saveFallback(inningsId, highlights);

        List<String> enriched = List.of(
                "India scored 11 runs.",
                "Virat Kohli contributed 10 runs.",
                "Mitchell Starc took one wicket."
        );

        var summary = summaryRepository
                .saveAiSummary(inningsId, enriched, "test-model")
                .orElseThrow();

        assertEquals(SummarySource.AI, summary.source());
        assertEquals("test-model", summary.model());
        assertEquals(enriched, summary.highlights());
    }

    @Test
    void shouldPreventAiSummaryDowngrade() {
        summaryRepository.saveFallback(inningsId, highlights);

        summaryRepository.saveAiSummary(
                inningsId, highlights, "test-model"
        );

        assertTrue(summaryRepository
                .saveFallback(inningsId, highlights)
                .isEmpty());

        assertEquals(
                SummarySource.AI,
                summaryRepository.findByInningsId(inningsId)
                        .orElseThrow().source()
        );
    }

    @Test
    void shouldPreventRepeatedAiUpgrade() {
        summaryRepository.saveFallback(inningsId, highlights);

        assertTrue(summaryRepository
                .saveAiSummary(inningsId, highlights, "test-model")
                .isPresent());

        assertTrue(summaryRepository
                .saveAiSummary(inningsId, highlights, "another-model")
                .isEmpty());
    }

    @Test
    void shouldRejectInvalidHighlights() {
        var exception = assertThrows(
                org.springframework.dao.InvalidDataAccessApiUsageException.class,
                () -> summaryRepository.saveFallback(
                        inningsId, List.of("Only one highlight")
                )
        );

        assertInstanceOf(
                IllegalArgumentException.class,
                exception.getMostSpecificCause()
        );
    }

    @Test
    void shouldRecoverMissingCompletedInnings() {
        summaryService.recoverInnings(inningsId);

        var summary = summaryRepository
                .findByInningsId(inningsId)
                .orElseThrow();

        assertEquals(SummarySource.FALLBACK, summary.source());
        assertEquals(3, summary.highlights().size());
        assertTrue(summary.highlights().getFirst().contains("11/1"));
    }

    @Test
    void shouldProcessInningsWhenAiIsDisabled() {
        summaryService.processInnings(inningsId);

        var summary = summaryRepository
                .findByInningsId(inningsId)
                .orElseThrow();

        assertEquals(SummarySource.FALLBACK, summary.source());
        assertNull(summary.model());
    }

    @Test
    void shouldProcessInningsIdempotently() {
        summaryService.processInnings(inningsId);
        summaryService.processInnings(inningsId);
        summaryService.recoverInnings(inningsId);

        assertEquals(1,
                summaryRepository.findRecent(matchId, 10).size());
    }

    @Test
    void shouldExposePublicSummaryHistory() throws Exception {
        summaryRepository.saveFallback(inningsId, highlights);

        mockMvc.perform(
                get("/api/matches/{matchId}/innings-summaries",
                        matchId)
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchId").value(matchId))
                .andExpect(jsonPath("$.summaries.length()").value(1))
                .andExpect(jsonPath("$.summaries[0].type")
                        .value("innings_summary"))
                .andExpect(jsonPath("$.summaries[0].source")
                        .value("FALLBACK"))
                .andExpect(jsonPath("$.summaries[0].highlights.length()")
                        .value(3));
    }

    @Test
    void shouldReturnEmptyHistoryBeforeSummaryExists() throws Exception {
        mockMvc.perform(
                get("/api/matches/{matchId}/innings-summaries",
                        matchId)
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summaries.length()").value(0));
    }

    @Test
    void shouldRejectInvalidHistoryLimit() throws Exception {
        mockMvc.perform(
                get("/api/matches/{matchId}/innings-summaries",
                        matchId)
                        .param("limit", "0")
        ).andExpect(status().isBadRequest());

        mockMvc.perform(
                get("/api/matches/{matchId}/innings-summaries",
                        matchId)
                        .param("limit", "51")
        ).andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundForUnknownMatch() throws Exception {
        mockMvc.perform(
                get("/api/matches/{matchId}/innings-summaries",
                        "missing-" + UUID.randomUUID())
        ).andExpect(status().isNotFound());
    }
}

