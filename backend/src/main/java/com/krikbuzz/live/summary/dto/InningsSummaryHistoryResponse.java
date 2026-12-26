package com.krikbuzz.live.summary.dto;

import java.util.List;

public record InningsSummaryHistoryResponse(
        String matchId,
        List<InningsSummaryResponse> summaries
) {

    public InningsSummaryHistoryResponse {

        summaries = List.copyOf(summaries);
    }
}