
package com.krikbuzz.live.commentary.service;

import com.krikbuzz.live.commentary.repository.CommentaryRepository;
import com.krikbuzz.live.match.dto.BallResponse;
import com.krikbuzz.live.match.service.MatchQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommentaryRecoveryService {

    private static final int BATCH_SIZE = 100;

    private final JdbcTemplate jdbcTemplate;

    private final MatchQueryService matchQueryService;

    private final CommentaryRepository commentaryRepository;

    private final FallbackCommentaryGenerator fallbackGenerator;

    public void recoverMissingCommentary() {

        List<MissingBall> missingBalls =
                jdbcTemplate.query("""
                        SELECT b.match_id, b.seq
                        FROM balls b
                        WHERE b.created_at <
                            clock_timestamp() - INTERVAL '90 seconds'
                          AND NOT EXISTS (
                              SELECT 1
                              FROM ball_commentary c
                              WHERE c.match_id = b.match_id
                                AND c.ball_seq = b.seq
                          )
                        ORDER BY b.created_at, b.match_id, b.seq
                        LIMIT ?
                        """,
                        (rs, rowNum) -> new MissingBall(
                                rs.getString("match_id"),
                                rs.getLong("seq")
                        ),
                        BATCH_SIZE
                );

        int recovered = 0;

        for (MissingBall missing : missingBalls) {

            try {

                List<BallResponse> balls =
                        matchQueryService.getBallBatch(
                                missing.matchId(),
                                missing.seq() - 1,
                                1
                        );

                if (balls.isEmpty()
                        || balls.getFirst().seq()
                        != missing.seq()) {

                    continue;
                }

                BallResponse ball = balls.getFirst();

                String commentary =
                        fallbackGenerator.generate(ball);

                if (commentaryRepository.saveFallback(
                        missing.matchId(),
                        missing.seq(),
                        commentary
                ).isPresent()) {

                    recovered++;
                }

            } catch (RuntimeException exception) {

                log.warn(
                        "Commentary recovery failed: matchId={}, seq={}",
                        missing.matchId(),
                        missing.seq()
                );
            }
        }

        if (recovered > 0) {

            log.info(
                    "Recovered missing commentary records: count={}",
                    recovered
            );
        }
    }

    private record MissingBall(
            String matchId,
            long seq
    ) {
    }
}
