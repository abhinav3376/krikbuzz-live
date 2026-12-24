
package com.krikbuzz.live.prediction.dto;

public record PredictionWindowResponse(
        String matchId,
        long lastSeq,
        int cycleNumber,
        int innings,
        Integer over,
        boolean open
) {
}
