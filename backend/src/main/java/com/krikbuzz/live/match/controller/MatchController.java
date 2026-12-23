package com.krikbuzz.live.match.controller;

import com.krikbuzz.live.match.dto.BallHistoryResponse;
import com.krikbuzz.live.match.dto.MatchResponse;
import com.krikbuzz.live.match.service.MatchQueryService;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
@RequiredArgsConstructor
public class MatchController {

    private final MatchQueryService matchQueryService;

    @GetMapping
    public List<MatchResponse> getMatches() {

        return matchQueryService.getMatches();
    }

    @GetMapping("/{matchId}/balls")
    public BallHistoryResponse getBalls(
            @PathVariable String matchId,
            @RequestParam(defaultValue = "0") long since) {

        return matchQueryService.getBalls(matchId, since);
    }
}