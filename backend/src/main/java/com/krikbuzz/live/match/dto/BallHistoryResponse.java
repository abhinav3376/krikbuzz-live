package com.krikbuzz.live.match.dto;

import java.util.List;

public record BallHistoryResponse(
        List<BallResponse> balls
) {
}