package com.krikbuzz.live.prediction.controller;

import com.krikbuzz.live.prediction.dto.LeaderboardResponse;
import com.krikbuzz.live.prediction.service.LeaderboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{matchId}/leaderboard")
@RequiredArgsConstructor
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    @GetMapping
    public LeaderboardResponse getLeaderboard(
            @PathVariable String matchId
    ) {
        return leaderboardService.getLeaderboard(matchId);
    }
}