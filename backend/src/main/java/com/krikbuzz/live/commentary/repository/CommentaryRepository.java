
package com.krikbuzz.live.commentary.repository;

import com.krikbuzz.live.commentary.dto.CommentaryResponse;
import com.krikbuzz.live.commentary.dto.CommentarySource;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class CommentaryRepository {

    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<CommentaryResponse> ROW_MAPPER =
            (rs, rowNum) -> new CommentaryResponse(
                    "commentary",
                    rs.getString("match_id"),
                    rs.getLong("ball_seq"),
                    rs.getString("commentary"),
                    CommentarySource.valueOf(
                            rs.getString("source")
                    ),
                    rs.getString("model"),
                    rs.getTimestamp("created_at").toInstant(),
                    rs.getTimestamp("updated_at").toInstant()
            );

    public Optional<CommentaryResponse> findByMatchIdAndSeq(
            String matchId,
            long seq
    ) {

        List<CommentaryResponse> results =
                jdbcTemplate.query("""
                        SELECT *
                        FROM ball_commentary
                        WHERE match_id = ?
                          AND ball_seq = ?
                        """,
                        ROW_MAPPER,
                        matchId,
                        seq
                );

        return results.stream().findFirst();
    }

    public Optional<CommentaryResponse> saveFallback(
            String matchId,
            long seq,
            String commentary
    ) {

        List<CommentaryResponse> results =
                jdbcTemplate.query("""
                        INSERT INTO ball_commentary (
                            match_id,
                            ball_seq,
                            commentary,
                            source,
                            model
                        )
                        VALUES (?, ?, ?, 'FALLBACK', NULL)
                        ON CONFLICT (match_id, ball_seq)
                        DO NOTHING
                        RETURNING *
                        """,
                        ROW_MAPPER,
                        matchId,
                        seq,
                        commentary
                );

        return results.stream().findFirst();
    }

    public Optional<CommentaryResponse> saveAiCommentary(
            String matchId,
            long seq,
            String commentary,
            String model
    ) {

        List<CommentaryResponse> results =
                jdbcTemplate.query("""
                        INSERT INTO ball_commentary (
                            match_id,
                            ball_seq,
                            commentary,
                            source,
                            model
                        )
                        VALUES (?, ?, ?, 'AI', ?)
                        ON CONFLICT (match_id, ball_seq)
                        DO UPDATE SET
                            commentary = EXCLUDED.commentary,
                            source = EXCLUDED.source,
                            model = EXCLUDED.model,
                            updated_at = clock_timestamp()
                        WHERE ball_commentary.source = 'FALLBACK'
                        RETURNING *
                        """,
                        ROW_MAPPER,
                        matchId,
                        seq,
                        commentary,
                        model
                );

        return results.stream().findFirst();
    }

    public List<CommentaryResponse> findRecent(
            String matchId,
            int limit
    ) {

        if (limit < 1 || limit > 500) {

            throw new IllegalArgumentException(
                    "Commentary limit must be between 1 and 500"
            );
        }

        return jdbcTemplate.query("""
                SELECT *
                FROM (
                    SELECT *
                    FROM ball_commentary
                    WHERE match_id = ?
                    ORDER BY ball_seq DESC
                    LIMIT ?
                ) recent
                ORDER BY ball_seq ASC
                """,
                ROW_MAPPER,
                matchId,
                limit
        );
    }
}
