package com.krikbuzz.live.summary.dto;

import java.time.Instant;
import java.util.List;

public record InningsSummaryResponse(
        String type,
        String matchId,
        Long inningsId,
        int cycleNumber,
        int inningsNumber,
        String battingTeam,
        String bowlingTeam,
        List<String> highlights,
        SummarySource source,
        String model,
        Instant createdAt,
        Instant updatedAt
) {

    public InningsSummaryResponse {

        highlights = List.copyOf(highlights);

        if (highlights.size() != 3) {
            throw new IllegalArgumentException(
                    "Exactly three highlights are required"
            );
        }

        for (String highlight : highlights) {

            if (highlight.isBlank()
                    || highlight.length() > 500) {

                throw new IllegalArgumentException(
                        "Invalid innings highlight"
                );
            }
        }
    }
}