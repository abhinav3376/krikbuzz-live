
package com.krikbuzz.live.prediction.controller;

import com.krikbuzz.live.auth.security.AuthenticatedUser;
import com.krikbuzz.live.prediction.dto.PredictionHistoryResponse;
import com.krikbuzz.live.prediction.dto.PredictionRequest;
import com.krikbuzz.live.prediction.dto.PredictionResponse;
import com.krikbuzz.live.prediction.dto.PredictionWindowResponse;
import com.krikbuzz.live.prediction.service.PredictionQueryService;
import com.krikbuzz.live.prediction.service.PredictionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{matchId}")
@RequiredArgsConstructor
public class PredictionController {

    private final PredictionService predictionService;
    private final PredictionQueryService predictionQueryService;

    @PostMapping("/predictions")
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

    @GetMapping("/prediction-window")
    public PredictionWindowResponse getPredictionWindow(
            @PathVariable String matchId
    ) {

        return predictionQueryService.getPredictionWindow(
                matchId
        );
    }

    @GetMapping("/predictions/me")
    public PredictionHistoryResponse getMyPredictions(
            @PathVariable String matchId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {

        return predictionQueryService.getPredictionHistory(
                matchId,
                user.id()
        );
    }
}
