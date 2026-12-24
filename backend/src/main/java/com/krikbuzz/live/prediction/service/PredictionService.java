package com.krikbuzz.live.prediction.service;

import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.exception.MatchNotFoundException;
import com.krikbuzz.live.match.repository.*;
import com.krikbuzz.live.prediction.dto.PredictionRequest;
import com.krikbuzz.live.prediction.dto.PredictionResponse;
import com.krikbuzz.live.prediction.entity.Prediction;
import com.krikbuzz.live.prediction.entity.PredictionBucket;
import com.krikbuzz.live.prediction.repository.PredictionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class PredictionService {

    private final MatchRepository matchRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final InningsRepository inningsRepository;
    private final OverRepository overRepository;
    private final PredictionRepository predictionRepository;

    @Transactional
    public PredictionResponse submitPrediction(
            String matchId,
            Long userId,
            PredictionRequest request
    ) {

        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new MatchNotFoundException(matchId));

        MatchCycle cycle = matchCycleRepository
                .findByMatchIdAndStatus(matchId, CycleStatus.LIVE)
                .orElseThrow(() -> conflict("No active match cycle"));

        if (request.cycleNumber() != null
                && request.cycleNumber() != cycle.getCycleNumber()) {
            throw conflict("Match cycle has changed");
        }

        Innings innings = inningsRepository
                .findByCycleIdAndStatus(
                        cycle.getId(),
                        InningsStatus.LIVE
                )
                .orElseThrow(() -> conflict("No active innings"));

        if (request.innings() != innings.getInningsNumber()) {
            throw conflict("Prediction is not for the active innings");
        }

        if (request.over() > match.getOversPerInnings()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid over number"
            );
        }

        int currentOverNumber = innings.getLegalBalls() / 6 + 1;

        Over currentOver = overRepository
                .findByInningsIdAndOverNumber(
                        innings.getId(),
                        currentOverNumber
                )
                .orElseThrow(() -> conflict("Current over unavailable"));

        int eligibleOverNumber =
                currentOver.getStatus() == OverStatus.OPEN
                        ? currentOverNumber
                        : currentOverNumber + 1;

        if (request.over() != eligibleOverNumber) {
            throw conflict("Predictions are allowed only for the next unstarted over");
        }

        Over targetOver = overRepository
                .findByInningsIdAndOverNumber(
                        innings.getId(),
                        request.over()
                )
                .orElseGet(() -> overRepository.saveAndFlush(
                        new Over(
                                innings.getId(),
                                request.over()
                        )
                ));

        Over lockedOver = overRepository
                .findByIdForUpdate(targetOver.getId())
                .orElseThrow(() -> conflict("Over unavailable"));

        if (lockedOver.getStatus() != OverStatus.OPEN) {
            throw conflict("Prediction window is closed");
        }

        if (predictionRepository.existsByUserIdAndOverId(
                userId,
                lockedOver.getId()
        )) {
            throw conflict("You have already predicted this over");
        }

        PredictionBucket bucket;

        try {
            bucket = PredictionBucket.fromValue(request.bucket());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid prediction bucket"
            );
        }

        Prediction prediction = new Prediction(
                userId,
                lockedOver.getId(),
                bucket
        );

        Prediction savedPrediction =
                predictionRepository.saveAndFlush(prediction);

        return PredictionResponse.from(
                savedPrediction,
                matchId,
                cycle.getCycleNumber(),
                innings.getInningsNumber(),
                lockedOver.getOverNumber()
        );
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                message
        );
    }
}