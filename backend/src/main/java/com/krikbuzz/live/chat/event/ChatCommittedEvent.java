package com.krikbuzz.live.chat.event;

import com.krikbuzz.live.chat.dto.ChatMessageResponse;

import java.util.Objects;

public record ChatCommittedEvent(
        ChatMessageResponse message
) {

    public ChatCommittedEvent {
        Objects.requireNonNull(
                message,
                "Chat message is required"
        );
    }
}