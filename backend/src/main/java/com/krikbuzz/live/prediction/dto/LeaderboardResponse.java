package com.krikbuzz.live.prediction.dto;

import java.util.List;

public record LeaderboardResponse(
        String matchId,
        List<LeaderboardEntry> leaderboard
) {
}