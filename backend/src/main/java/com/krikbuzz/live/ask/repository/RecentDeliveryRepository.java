package com.krikbuzz.live.ask.repository;

import com.krikbuzz.live.ask.dto.OverMatchStats;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class RecentDeliveryRepository {

    private final JdbcTemplate jdbcTemplate;

    public Optional<Long> findLatestBallSequence(
            String matchId,
            long cycleId
    ) {

        String sql = """
                SELECT seq
                FROM balls
                WHERE match_id = ?
                  AND cycle_id = ?
                ORDER BY seq DESC
                LIMIT 1
                """;

        List<Long> results = jdbcTemplate.queryForList(
                sql,
                Long.class,
                matchId,
                cycleId
        );

        return results.stream().findFirst();
    }

    public Optional<OverMatchStats> findLastCompletedOver(
            String matchId,
            long cycleId
    ) {

        String sql = """
                SELECT
                    i.innings_number,
                    o.over_number,
                    o.total_runs,
                    o.wickets,
                    o.legal_balls,

                    CASE
                        WHEN i.batting_side = 'A'
                        THEN m.team_a
                        ELSE m.team_b
                    END AS batting_team

                FROM overs o

                JOIN innings i
                    ON i.id = o.innings_id

                JOIN match_cycles c
                    ON c.id = i.cycle_id

                JOIN matches m
                    ON m.id = c.match_id

                WHERE c.match_id = ?
                  AND c.id = ?
                  AND o.status = 'SCORED'
                  AND o.legal_balls = 6

                ORDER BY
                    i.innings_number DESC,
                    o.over_number DESC

                LIMIT 1
                """;

        List<OverMatchStats> results = jdbcTemplate.query(
                sql,

                (rs, rowNum) -> new OverMatchStats(

                        rs.getInt("innings_number"),

                        rs.getInt("over_number"),

                        rs.getInt("total_runs"),

                        rs.getInt("wickets"),

                        rs.getInt("legal_balls"),

                        rs.getString("batting_team")
                ),

                matchId,
                cycleId
        );

        return results.stream().findFirst();
    }
}