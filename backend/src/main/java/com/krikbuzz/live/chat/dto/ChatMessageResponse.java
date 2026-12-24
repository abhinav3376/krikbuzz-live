
package com.krikbuzz.live.chat.dto;

import com.krikbuzz.live.chat.entity.ChatMessage;

import java.time.Instant;

public record ChatMessageResponse(
        String type,
        Long id,
        String matchId,
        Long userId,
        String name,
        String text,
        Instant createdAt
) {

    public static ChatMessageResponse from(
            ChatMessage message,
            String name
    ) {
        return new ChatMessageResponse(
                "chat",
                message.getId(),
                message.getMatchId(),
                message.getUserId(),
                name,
                message.getText(),
                message.getCreatedAt()
        );
    }
}
