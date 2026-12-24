package com.krikbuzz.live.chat.moderation;

public record ModerationDecision(
        boolean allowed,
        String reason
) {

    public static ModerationDecision allow() {
        return new ModerationDecision(true, null);
    }

    public static ModerationDecision reject(String reason) {
        return new ModerationDecision(false, reason);
    }
}