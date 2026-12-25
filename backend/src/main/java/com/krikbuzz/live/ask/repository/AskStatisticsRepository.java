package com.krikbuzz.live.ask.repository;

import com.krikbuzz.live.ask.dto.MatchAggregateStats;
import com.krikbuzz.live.ask.dto.PlayerMatchStats;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AskStatisticsRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<String> findPlayerNames(String matchId) {

        String sql = """
                SELECT name
                FROM players
                WHERE match_id = ?
                ORDER BY name
                """;

        return jdbcTemplate.queryForList(
                sql,
                String.class,
                matchId
        );
    }

    public Optional<Long> findActiveCycleId(String matchId) {

        String sql = """
                SELECT id
                FROM match_cycles
                WHERE match_id = ?
                  AND status = 'LIVE'
                """;

        List<Long> results = jdbcTemplate.queryForList(
                sql,
                Long.class,
                matchId
        );

        return results.stream().findFirst();
    }

    public List<PlayerMatchStats> findPlayerStatistics(
            String matchId,
            long cycleId
    ) {

        String sql = """
                WITH batting AS (

                    SELECT
                        batter_id,

                        SUM(batter_runs) AS runs,

                        COUNT(*) FILTER (
                            WHERE extra_type <> 'WIDE'
                        ) AS balls_faced,

                        COUNT(*) FILTER (
                            WHERE batter_runs = 4
                        ) AS fours,

                        COUNT(*) FILTER (
                            WHERE batter_runs = 6
                        ) AS sixes,

                        COUNT(*) AS deliveries_faced

                    FROM balls

                    WHERE match_id = ?
                      AND cycle_id = ?

                    GROUP BY batter_id

                ),

                bowling AS (

                    SELECT
                        bowler_id,

                        COUNT(*) FILTER (
                            WHERE is_wicket
                        ) AS wickets,

                        COUNT(*) FILTER (
                            WHERE is_legal
                        ) AS legal_balls_bowled,

                        SUM(
                            batter_runs +

                            CASE
                                WHEN extra_type IN (
                                    'WIDE',
                                    'NO_BALL'
                                )
                                THEN extra_runs

                                ELSE 0
                            END
                        ) AS runs_conceded,

                        COUNT(*) AS deliveries_bowled

                    FROM balls

                    WHERE match_id = ?
                      AND cycle_id = ?

                    GROUP BY bowler_id

                )

                SELECT
                    p.name AS player_name,

                    COALESCE(b.runs, 0) AS runs,

                    COALESCE(b.balls_faced, 0)
                        AS balls_faced,

                    COALESCE(b.fours, 0) AS fours,

                    COALESCE(b.sixes, 0) AS sixes,

                    COALESCE(w.wickets, 0) AS wickets,

                    COALESCE(w.legal_balls_bowled, 0)
                        AS legal_balls_bowled,

                    COALESCE(w.runs_conceded, 0)
                        AS runs_conceded,

                    COALESCE(b.deliveries_faced, 0)
                        AS deliveries_faced,

                    COALESCE(w.deliveries_bowled, 0)
                        AS deliveries_bowled

                FROM players p

                LEFT JOIN batting b
                    ON b.batter_id = p.id

                LEFT JOIN bowling w
                    ON w.bowler_id = p.id

                WHERE p.match_id = ?

                ORDER BY p.name
                """;

        return jdbcTemplate.query(
                sql,

                (rs, rowNum) -> new PlayerMatchStats(

                        rs.getString("player_name"),

                        rs.getLong("runs"),

                        rs.getLong("balls_faced"),

                        rs.getLong("fours"),

                        rs.getLong("sixes"),

                        rs.getLong("wickets"),

                        rs.getLong("legal_balls_bowled"),

                        rs.getLong("runs_conceded"),

                        rs.getLong("deliveries_faced"),

                        rs.getLong("deliveries_bowled")
                ),

                matchId,
                cycleId,
                matchId,
                cycleId,
                matchId
        );
    }

    public MatchAggregateStats findMatchStatistics(
            String matchId,
            long cycleId
    ) {

        String sql = """
                SELECT

                    COUNT(*) AS total_deliveries,

                    COUNT(*) FILTER (
                        WHERE is_legal
                    ) AS legal_deliveries,

                    COALESCE(
                        SUM(batter_runs + extra_runs),
                        0
                    ) AS total_runs,

                    COUNT(*) FILTER (
                        WHERE is_wicket
                    ) AS total_wickets,

                    COUNT(*) FILTER (
                        WHERE batter_runs = 4
                    ) AS fours,

                    COUNT(*) FILTER (
                        WHERE batter_runs = 6
                    ) AS sixes,

                    COALESCE(
                        SUM(extra_runs),
                        0
                    ) AS total_extras,

                    COALESCE(
                        SUM(extra_runs) FILTER (
                            WHERE extra_type = 'WIDE'
                        ),
                        0
                    ) AS wides,

                    COALESCE(
                        SUM(extra_runs) FILTER (
                            WHERE extra_type = 'NO_BALL'
                        ),
                        0
                    ) AS no_balls,

                    COALESCE(
                        SUM(extra_runs) FILTER (
                            WHERE extra_type = 'BYE'
                        ),
                        0
                    ) AS byes,

                    COALESCE(
                        SUM(extra_runs) FILTER (
                            WHERE extra_type = 'LEG_BYE'
                        ),
                        0
                    ) AS leg_byes

                FROM balls

                WHERE match_id = ?
                  AND cycle_id = ?
                """;

        return jdbcTemplate.queryForObject(
                sql,

                (rs, rowNum) -> new MatchAggregateStats(

                        rs.getLong("total_deliveries"),

                        rs.getLong("legal_deliveries"),

                        rs.getLong("total_runs"),

                        rs.getLong("total_wickets"),

                        rs.getLong("fours"),

                        rs.getLong("sixes"),

                        rs.getLong("total_extras"),

                        rs.getLong("wides"),

                        rs.getLong("no_balls"),

                        rs.getLong("byes"),

                        rs.getLong("leg_byes")
                ),

                matchId,
                cycleId
        );
    }
}