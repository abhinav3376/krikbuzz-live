
package com.krikbuzz.live.prediction.dto;

import java.util.List;

public record PredictionHistoryResponse(
        String matchId,
        List<PredictionResponse> predictions
) {
}
