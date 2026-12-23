package com.krikbuzz.live.match.event;

public record BallCommittedEvent(
        String matchId,
        long seq
) {

    public BallCommittedEvent {

        if (matchId == null || matchId.isBlank()) {
            throw new IllegalArgumentException(
                    "Match ID is required"
            );
        }

        if (seq <= 0) {
            throw new IllegalArgumentException(
                    "Sequence must be positive"
            );
        }
    }
}