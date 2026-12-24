
package com.krikbuzz.live.commentary.controller;

import com.krikbuzz.live.commentary.dto.CommentaryHistoryResponse;
import com.krikbuzz.live.commentary.repository.CommentaryRepository;
import com.krikbuzz.live.match.repository.MatchRepository;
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
@RequestMapping("/api/matches/{matchId}/commentary")
public class CommentaryController {

    private final CommentaryRepository commentaryRepository;

    private final MatchRepository matchRepository;

    @GetMapping
    public CommentaryHistoryResponse getCommentary(
            @PathVariable String matchId,
            @RequestParam(defaultValue = "100") int limit
    ) {

        if (limit < 1 || limit > 500) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Commentary limit must be between 1 and 500"
            );
        }

        if (!matchRepository.existsById(matchId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Match not found"
            );
        }

        return new CommentaryHistoryResponse(
                matchId,
                commentaryRepository.findRecent(
                        matchId,
                        limit
                )
        );
    }
}
