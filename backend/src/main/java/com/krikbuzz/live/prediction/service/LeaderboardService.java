package com.krikbuzz.live.prediction.service;

import com.krikbuzz.live.match.exception.MatchNotFoundException;
import com.krikbuzz.live.match.repository.MatchRepository;
import com.krikbuzz.live.prediction.dto.LeaderboardEntry;
import com.krikbuzz.live.prediction.dto.LeaderboardResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaderboardService {

    private final JdbcTemplate jdbcTemplate;
    private final MatchRepository matchRepository;

    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(String matchId) {

        if (!matchRepository.existsById(matchId)) {
            throw new MatchNotFoundException(matchId);
        }

        List<LeaderboardEntry> entries = jdbcTemplate.query(
                """
                WITH totals AS (
                    SELECT
                        u.id AS user_id,
                        u.name,
                        SUM(p.points) AS total_points,
                        COUNT(*) AS total_predictions,
                        COUNT(*) FILTER (
                            WHERE p.points = 10
                        ) AS correct_predictions,
                        COUNT(*) FILTER (
                            WHERE p.points = 3
                        ) AS near_predictions
                    FROM predictions p
                    JOIN users u ON u.id = p.user_id
                    JOIN overs o ON o.id = p.over_id
                    JOIN innings i ON i.id = o.innings_id
                    JOIN match_cycles c ON c.id = i.cycle_id
                    WHERE c.match_id = ?
                      AND p.status = 'SCORED'
                    GROUP BY u.id, u.name
                )
                SELECT
                    RANK() OVER (
                        ORDER BY total_points DESC
                    ) AS rank,
                    user_id,
                    name,
                    total_points,
                    total_predictions,
                    correct_predictions,
                    near_predictions
                FROM totals
                ORDER BY
                    total_points DESC,
                    correct_predictions DESC,
                    user_id ASC
                LIMIT 100
                """,
                (rs, rowNum) -> new LeaderboardEntry(
                        rs.getLong("rank"),
                        rs.getLong("user_id"),
                        rs.getString("name"),
                        rs.getLong("total_points"),
                        rs.getLong("total_predictions"),
                        rs.getLong("correct_predictions"),
                        rs.getLong("near_predictions")
                ),
                matchId
        );

        return new LeaderboardResponse(matchId, entries);
    }
}