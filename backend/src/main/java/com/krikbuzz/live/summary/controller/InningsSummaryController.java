package com.krikbuzz.live.summary.controller;

import com.krikbuzz.live.match.exception.MatchNotFoundException;
import com.krikbuzz.live.match.repository.MatchRepository;
import com.krikbuzz.live.summary.dto.InningsSummaryHistoryResponse;
import com.krikbuzz.live.summary.repository.InningsSummaryRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/matches/{matchId}/innings-summaries")
public class InningsSummaryController {

    private final MatchRepository matchRepository;

    private final InningsSummaryRepository summaryRepository;

    @GetMapping
    public InningsSummaryHistoryResponse getSummaries(
            @PathVariable String matchId,

            @RequestParam(defaultValue = "10")
            int limit
    ) {

        if (limit < 1 || limit > 50) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Limit must be between 1 and 50"
            );
        }

        if (!matchRepository.existsById(matchId)) {

            throw new MatchNotFoundException(matchId);
        }

        return new InningsSummaryHistoryResponse(
                matchId,
                summaryRepository.findRecent(
                        matchId,
                        limit
                )
        );
    }
}