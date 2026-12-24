
package com.krikbuzz.live.chat.service;

import com.krikbuzz.live.chat.dto.ChatHistoryResponse;
import com.krikbuzz.live.chat.dto.ChatMessageResponse;
import com.krikbuzz.live.match.repository.MatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatQueryService {

    private final JdbcTemplate jdbcTemplate;

    private final MatchRepository matchRepository;

    private static final int HISTORY_LIMIT = 50;

    @Transactional(readOnly = true)
    public ChatHistoryResponse getHistory(String matchId) {

        if (!matchRepository.existsById(matchId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Match not found"
            );
        }

        String sql = """
                SELECT recent.*
                FROM (
                    SELECT
                        cm.id,
                        cm.match_id,
                        cm.user_id,
                        u.name,
                        cm.text,
                        cm.created_at
                    FROM chat_messages cm
                    JOIN users u ON u.id = cm.user_id
                    WHERE cm.match_id = ?
                    ORDER BY cm.id DESC
                    LIMIT ?
                ) recent
                ORDER BY recent.id ASC
                """;

        List<ChatMessageResponse> messages =
                jdbcTemplate.query(
                        sql,
                        (rs, rowNum) ->
                                new ChatMessageResponse(
                                        "chat",
                                        rs.getLong("id"),
                                        rs.getString("match_id"),
                                        rs.getLong("user_id"),
                                        rs.getString("name"),
                                        rs.getString("text"),
                                        rs.getTimestamp(
                                                "created_at"
                                        ).toInstant()
                                ),
                        matchId,
                        HISTORY_LIMIT
                );

        return new ChatHistoryResponse(
                matchId,
                messages
        );
    }
}
