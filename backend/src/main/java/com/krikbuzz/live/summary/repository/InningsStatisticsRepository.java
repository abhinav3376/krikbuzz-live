package com.krikbuzz.live.summary.repository;

import com.krikbuzz.live.summary.dto.InningsStatistics;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class InningsStatisticsRepository {

    private final JdbcTemplate jdbcTemplate;

    public Optional<InningsStatistics> findCompletedInnings(
            long inningsId
    ) {

        String sql = """
                WITH innings_info AS (

                    SELECT
                        i.id AS innings_id,
                        c.match_id,
                        c.id AS cycle_id,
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

                        i.runs,
                        i.wickets,
                        i.legal_balls,
                        i.completed_at,

                        CASE
                            WHEN i.innings_number = 2
                            THEN first_innings.runs + 1
                            ELSE NULL
                        END AS target

                    FROM innings i

                    JOIN match_cycles c
                        ON c.id = i.cycle_id

                    JOIN matches m
                        ON m.id = c.match_id

                    LEFT JOIN innings first_innings
                        ON first_innings.cycle_id = c.id
                        AND first_innings.innings_number = 1

                    WHERE i.id = ?
                      AND i.status = 'COMPLETED'

                ),

                innings_balls AS (

                    SELECT b.*

                    FROM innings_info info

                    JOIN overs o
                        ON o.innings_id = info.innings_id

                    JOIN balls b
                        ON b.over_id = o.id
                        AND b.match_id = info.match_id
                        AND b.cycle_id = info.cycle_id

                ),

                aggregate_stats AS (

                    SELECT

                        COUNT(*) AS total_deliveries,

                        COUNT(*) FILTER (
                            WHERE batter_runs = 4
                        ) AS fours,

                        COUNT(*) FILTER (
                            WHERE batter_runs = 6
                        ) AS sixes,

                        COALESCE(
                            SUM(extra_runs),
                            0
                        ) AS extras

                    FROM innings_balls

                ),

                batting_stats AS (

                    SELECT

                        batter_id,

                        SUM(batter_runs) AS runs,

                        COUNT(*) FILTER (
                            WHERE extra_type <> 'WIDE'
                        ) AS balls_faced

                    FROM innings_balls

                    GROUP BY batter_id

                ),

                top_batter AS (

                    SELECT
                        p.name,
                        b.runs,
                        b.balls_faced

                    FROM batting_stats b

                    JOIN players p
                        ON p.id = b.batter_id

                    ORDER BY
                        b.runs DESC,
                        b.balls_faced ASC,
                        p.id ASC

                    LIMIT 1

                ),

                bowling_stats AS (

                    SELECT

                        bowler_id,

                        COUNT(*) FILTER (
                            WHERE is_wicket
                        ) AS wickets,

                        COUNT(*) FILTER (
                            WHERE is_legal
                        ) AS legal_balls,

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
                        ) AS runs_conceded

                    FROM innings_balls

                    GROUP BY bowler_id

                ),

                top_bowler AS (

                    SELECT
                        p.name,
                        b.wickets,
                        b.legal_balls,
                        b.runs_conceded

                    FROM bowling_stats b

                    JOIN players p
                        ON p.id = b.bowler_id

                    ORDER BY
                        b.wickets DESC,
                        b.runs_conceded ASC,
                        b.legal_balls DESC,
                        p.id ASC

                    LIMIT 1

                )

                SELECT

                    info.*,

                    stats.total_deliveries,
                    stats.fours,
                    stats.sixes,
                    stats.extras,

                    batter.name AS top_batter,

                    COALESCE(
                        batter.runs, 0
                    ) AS top_batter_runs,

                    COALESCE(
                        batter.balls_faced, 0
                    ) AS top_batter_balls,

                    bowler.name AS top_bowler,

                    COALESCE(
                        bowler.wickets, 0
                    ) AS top_bowler_wickets,

                    COALESCE(
                        bowler.runs_conceded, 0
                    ) AS top_bowler_runs_conceded,

                    COALESCE(
                        bowler.legal_balls, 0
                    ) AS top_bowler_legal_balls

                FROM innings_info info

                CROSS JOIN aggregate_stats stats

                LEFT JOIN top_batter batter
                    ON TRUE

                LEFT JOIN top_bowler bowler
                    ON TRUE
                """;

        List<InningsStatistics> results = jdbcTemplate.query(
                sql,

                (rs, rowNum) -> new InningsStatistics(

                        rs.getLong("innings_id"),
                        rs.getString("match_id"),
                        rs.getLong("cycle_id"),
                        rs.getInt("cycle_number"),
                        rs.getInt("innings_number"),
                        rs.getString("batting_team"),
                        rs.getString("bowling_team"),
                        rs.getInt("runs"),
                        rs.getInt("wickets"),
                        rs.getInt("legal_balls"),
                        rs.getLong("total_deliveries"),
                        rs.getLong("fours"),
                        rs.getLong("sixes"),
                        rs.getLong("extras"),
                        rs.getString("top_batter"),
                        rs.getLong("top_batter_runs"),
                        rs.getLong("top_batter_balls"),
                        rs.getString("top_bowler"),
                        rs.getLong("top_bowler_wickets"),
                        rs.getLong("top_bowler_runs_conceded"),
                        rs.getLong("top_bowler_legal_balls"),
                        rs.getObject("target", Integer.class),
                        rs.getTimestamp("completed_at").toInstant()
                ),

                inningsId
        );

        return results.stream().findFirst();
    }
}