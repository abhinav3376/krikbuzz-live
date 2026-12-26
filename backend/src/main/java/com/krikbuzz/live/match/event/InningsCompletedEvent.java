package com.krikbuzz.live.match.event;

public record InningsCompletedEvent(
        String matchId,
        Long cycleId,
        Long inningsId
) {
}
