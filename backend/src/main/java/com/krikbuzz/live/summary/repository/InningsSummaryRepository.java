package com.krikbuzz.live.summary.repository;

import com.krikbuzz.live.summary.dto.InningsSummaryResponse;
import com.krikbuzz.live.summary.dto.SummarySource;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class InningsSummaryRepository {

    private final JdbcTemplate jdbcTemplate;

    private static final String SELECT_SUMMARY = """
            SELECT
                s.innings_id,
                c.match_id,
                c.cycle_number,
                i.innings_number,

                CASE
                    WHEN i.batting_side = 'A'
                    THEN m.team_a
                    ELSE m.team_b
                END AS batting_team,

                CASE
                    WHEN i.batting_side = 'A'
                    THEN m.team_b
                    ELSE m.team_a
                END AS bowling_team,

                s.highlight_one,
                s.highlight_two,
                s.highlight_three,
                s.source,
                s.model,
                s.created_at,
                s.updated_at

            FROM innings_summaries s

            JOIN innings i
                ON i.id = s.innings_id

            JOIN match_cycles c
                ON c.id = i.cycle_id

            JOIN matches m
                ON m.id = c.match_id
            """;

    private static final RowMapper<InningsSummaryResponse>
            ROW_MAPPER = (rs, rowNum) ->

            new InningsSummaryResponse(
                    "innings_summary",
                    rs.getString("match_id"),
                    rs.getLong("innings_id"),
                    rs.getInt("cycle_number"),
                    rs.getInt("innings_number"),
                    rs.getString("batting_team"),
                    rs.getString("bowling_team"),

                    List.of(
                            rs.getString("highlight_one"),
                            rs.getString("highlight_two"),
                            rs.getString("highlight_three")
                    ),

                    SummarySource.valueOf(
                            rs.getString("source")
                    ),

                    rs.getString("model"),

                    rs.getTimestamp("created_at")
                            .toInstant(),

                    rs.getTimestamp("updated_at")
                            .toInstant()
            );

    public Optional<InningsSummaryResponse> findByInningsId(
            long inningsId
    ) {

        String sql = SELECT_SUMMARY + """
                WHERE s.innings_id = ?
                """;

        return jdbcTemplate.query(
                sql,
                ROW_MAPPER,
                inningsId
        ).stream().findFirst();
    }

    public List<InningsSummaryResponse> findRecent(
            String matchId,
            int limit
    ) {

        if (limit < 1 || limit > 50) {

            throw new IllegalArgumentException(
                    "Summary limit must be between 1 and 50"
            );
        }

        String sql = SELECT_SUMMARY + """
                WHERE c.match_id = ?

                ORDER BY
                    c.cycle_number DESC,
                    i.innings_number DESC

                LIMIT ?
                """;

        return jdbcTemplate.query(
                sql,
                ROW_MAPPER,
                matchId,
                limit
        );
    }

    public Optional<InningsSummaryResponse> saveFallback(
            long inningsId,
            List<String> highlights
    ) {

        validateHighlights(highlights);

        String sql = """
                INSERT INTO innings_summaries (
                    innings_id,
                    highlight_one,
                    highlight_two,
                    highlight_three,
                    source,
                    model
                )

                SELECT
                    i.id,
                    ?,
                    ?,
                    ?,
                    'FALLBACK',
                    NULL

                FROM innings i

                WHERE i.id = ?
                  AND i.status = 'COMPLETED'

                ON CONFLICT (innings_id)
                DO NOTHING
                """;

        int inserted = jdbcTemplate.update(
                sql,
                highlights.get(0),
                highlights.get(1),
                highlights.get(2),
                inningsId
        );

        return inserted == 1
                ? findByInningsId(inningsId)
                : Optional.empty();
    }

    public Optional<InningsSummaryResponse> saveAiSummary(
            long inningsId,
            List<String> highlights,
            String model
    ) {

        validateHighlights(highlights);

        if (model == null
                || model.isBlank()
                || model.length() > 100) {

            throw new IllegalArgumentException(
                    "Invalid AI model"
            );
        }

        String sql = """
                UPDATE innings_summaries

                SET
                    highlight_one = ?,
                    highlight_two = ?,
                    highlight_three = ?,
                    source = 'AI',
                    model = ?,
                    updated_at = clock_timestamp()

                WHERE innings_id = ?
                  AND source = 'FALLBACK'
                """;

        int updated = jdbcTemplate.update(
                sql,
                highlights.get(0),
                highlights.get(1),
                highlights.get(2),
                model,
                inningsId
        );

        return updated == 1
                ? findByInningsId(inningsId)
                : Optional.empty();
    }

    public List<Long> findMissingCompletedInnings(
            int limit
    ) {

        if (limit < 1 || limit > 100) {

            throw new IllegalArgumentException(
                    "Recovery limit must be between 1 and 100"
            );
        }

        String sql = """
                SELECT i.id

                FROM innings i

                WHERE i.status = 'COMPLETED'

                  AND i.completed_at <
                      clock_timestamp() - INTERVAL '90 seconds'

                  AND NOT EXISTS (

                      SELECT 1

                      FROM innings_summaries s

                      WHERE s.innings_id = i.id
                  )

                ORDER BY
                    i.completed_at DESC,
                    i.id DESC

                LIMIT ?
                """;

        return jdbcTemplate.queryForList(
                sql,
                Long.class,
                limit
        );
    }

    private void validateHighlights(
            List<String> highlights
    ) {

        if (highlights == null
                || highlights.size() != 3) {

            throw new IllegalArgumentException(
                    "Exactly three highlights are required"
            );
        }

        for (String highlight : highlights) {

            if (highlight == null
                    || highlight.isBlank()
                    || highlight.length() > 500) {

                throw new IllegalArgumentException(
                        "Invalid innings highlight"
                );
            }
        }
    }
}