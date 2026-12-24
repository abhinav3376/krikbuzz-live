package com.krikbuzz.live.prediction.controller;

import com.krikbuzz.live.auth.security.AuthenticatedUser;
import com.krikbuzz.live.prediction.dto.PredictionRequest;
import com.krikbuzz.live.prediction.dto.PredictionResponse;
import com.krikbuzz.live.prediction.service.PredictionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{matchId}/predictions")
@RequiredArgsConstructor
public class PredictionController {

    private final PredictionService predictionService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PredictionResponse submitPrediction(
            @PathVariable String matchId,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody PredictionRequest request
    ) {

        return predictionService.submitPrediction(
                matchId,
                user.id(),
                request
        );
    }
}