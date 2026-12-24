
package com.krikbuzz.live.prediction.service;

import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.exception.MatchNotFoundException;
import com.krikbuzz.live.match.repository.*;
import com.krikbuzz.live.prediction.dto.PredictionHistoryResponse;
import com.krikbuzz.live.prediction.dto.PredictionResponse;
import com.krikbuzz.live.prediction.dto.PredictionWindowResponse;
import com.krikbuzz.live.prediction.entity.PredictionStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PredictionQueryService {

    private static final int HISTORY_LIMIT = 50;

    private final MatchRepository matchRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final InningsRepository inningsRepository;
    private final OverRepository overRepository;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ
    )
    public PredictionWindowResponse getPredictionWindow(
            String matchId
    ) {

        Match match = findMatch(matchId);

        MatchCycle cycle = matchCycleRepository
                .findByMatchIdAndStatus(
                        matchId,
                        CycleStatus.LIVE
                )
                .orElse(null);

        if (cycle == null) {
            return new PredictionWindowResponse(
                    matchId,
                    match.getLastSeq(),
                    0,
                    0,
                    null,
                    false
            );
        }

        Innings innings = inningsRepository
                .findByCycleIdAndStatus(
                        cycle.getId(),
                        InningsStatus.LIVE
                )
                .orElse(null);

        if (innings == null) {
            return new PredictionWindowResponse(
                    matchId,
                    match.getLastSeq(),
                    cycle.getCycleNumber(),
                    0,
                    null,
                    false
            );
        }

        int currentOverNumber =
                innings.getLegalBalls() / 6 + 1;

        Over currentOver = overRepository
                .findByInningsIdAndOverNumber(
                        innings.getId(),
                        currentOverNumber
                )
                .orElse(null);

        Integer eligibleOver = null;

        if (currentOver != null) {

            if (currentOver.getStatus() == OverStatus.OPEN) {
                eligibleOver = currentOverNumber;
            } else if (
                    currentOver.getStatus() == OverStatus.LOCKED
            ) {
                eligibleOver = currentOverNumber + 1;
            }
        }

        if (eligibleOver != null
                && eligibleOver > match.getOversPerInnings()) {
            eligibleOver = null;
        }

        if (eligibleOver != null) {

            Over targetOver = overRepository
                    .findByInningsIdAndOverNumber(
                            innings.getId(),
                            eligibleOver
                    )
                    .orElse(null);

            if (targetOver != null
                    && targetOver.getStatus() != OverStatus.OPEN) {
                eligibleOver = null;
            }
        }

        return new PredictionWindowResponse(
                matchId,
                match.getLastSeq(),
                cycle.getCycleNumber(),
                innings.getInningsNumber(),
                eligibleOver,
                eligibleOver != null
        );
    }

    @Transactional(readOnly = true)
    public PredictionHistoryResponse getPredictionHistory(
            String matchId,
            Long userId
    ) {

        findMatch(matchId);

        String sql = """
                SELECT
                    p.id,
                    c.match_id,
                    c.cycle_number,
                    i.innings_number,
                    o.over_number,
                    p.bucket,
                    p.status,
                    p.points,
                    p.created_at,
                    p.scored_at
                FROM predictions p
                JOIN overs o
                    ON o.id = p.over_id
                JOIN innings i
                    ON i.id = o.innings_id
                JOIN match_cycles c
                    ON c.id = i.cycle_id
                WHERE c.match_id = ?
                    AND p.user_id = ?
                ORDER BY p.id DESC
                LIMIT ?
                """;

        List<PredictionResponse> predictions =
                jdbcTemplate.query(
                        sql,
                        (rs, rowNum) -> {

                            Timestamp scoredAt =
                                    rs.getTimestamp("scored_at");

                            return new PredictionResponse(
                                    rs.getLong("id"),
                                    rs.getString("match_id"),
                                    rs.getInt("cycle_number"),
                                    rs.getInt("innings_number"),
                                    rs.getInt("over_number"),
                                    rs.getString("bucket"),
                                    PredictionStatus.valueOf(
                                            rs.getString("status")
                                    ),
                                    rs.getInt("points"),
                                    rs.getTimestamp("created_at")
                                            .toInstant(),
                                    scoredAt == null
                                            ? null
                                            : scoredAt.toInstant()
                            );
                        },
                        matchId,
                        userId,
                        HISTORY_LIMIT
                );

        return new PredictionHistoryResponse(
                matchId,
                predictions
        );
    }

    private Match findMatch(String matchId) {

        return matchRepository.findById(matchId)
                .orElseThrow(
                        () -> new MatchNotFoundException(matchId)
                );
    }
}
