package com.krikbuzz.live.prediction.repository;

import com.krikbuzz.live.prediction.entity.Prediction;
import com.krikbuzz.live.prediction.entity.PredictionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PredictionRepository
        extends JpaRepository<Prediction, Long> {

    boolean existsByUserIdAndOverId(
            Long userId,
            Long overId
    );

    Optional<Prediction> findByUserIdAndOverId(
            Long userId,
            Long overId
    );

    List<Prediction> findByOverIdAndStatus(
            Long overId,
            PredictionStatus status
    );
}