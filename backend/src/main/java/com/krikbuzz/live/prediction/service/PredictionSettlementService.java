package com.krikbuzz.live.prediction.service;

import com.krikbuzz.live.match.entity.Over;
import com.krikbuzz.live.match.entity.OverStatus;
import com.krikbuzz.live.match.repository.OverRepository;
import com.krikbuzz.live.prediction.entity.Prediction;
import com.krikbuzz.live.prediction.entity.PredictionStatus;
import com.krikbuzz.live.prediction.repository.PredictionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class PredictionSettlementService {

    private final PredictionRepository predictionRepository;
    private final OverRepository overRepository;
    private final PredictionScoringEngine scoringEngine;

    public void settleOver(Over over) {

        if (over.getStatus() != OverStatus.SCORED) {
            throw new IllegalStateException(
                    "Over must be completed before settlement"
            );
        }

        List<Prediction> predictions =
                predictionRepository.findByOverIdAndStatus(
                        over.getId(),
                        PredictionStatus.PENDING
                );

        for (Prediction prediction : predictions) {

            int points = scoringEngine.calculatePoints(
                    prediction.getBucket(),
                    over.getTotalRuns()
            );

            prediction.settle(points);
        }
    }

    public void cancelUnplayedOvers(Long inningsId) {

        List<Over> openOvers =
                overRepository
                        .findByInningsIdAndStatusOrderByOverNumberAsc(
                                inningsId,
                                OverStatus.OPEN
                        );

        for (Over openOver : openOvers) {

            Over over = overRepository
                    .findByIdForUpdate(openOver.getId())
                    .orElseThrow();

            over.cancel();

            List<Prediction> predictions =
                    predictionRepository.findByOverIdAndStatus(
                            over.getId(),
                            PredictionStatus.PENDING
                    );

            for (Prediction prediction : predictions) {
                prediction.cancel();
            }
        }
    }
}