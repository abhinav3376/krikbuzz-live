
package com.krikbuzz.live.chat.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "chat_messages")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 500)
    private String text;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public ChatMessage(
            String matchId,
            Long userId,
            String text
    ) {
        this.matchId = Objects.requireNonNull(matchId);
        this.userId = Objects.requireNonNull(userId);

        String normalizedText =
                Objects.requireNonNull(text).strip();

        if (normalizedText.isBlank()
                || normalizedText.length() > 500) {
            throw new IllegalArgumentException(
                    "Chat message must contain 1 to 500 characters"
            );
        }

        this.text = normalizedText;
        this.createdAt = Instant.now();
    }
}
