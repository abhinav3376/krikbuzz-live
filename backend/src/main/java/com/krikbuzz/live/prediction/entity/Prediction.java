package com.krikbuzz.live.prediction.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(
        name = "predictions",
        uniqueConstraints = @UniqueConstraint(
                columnNames = {"user_id", "over_id"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "over_id", nullable = false)
    private Long overId;

    @Convert(converter = PredictionBucketConverter.class)
    @Column(nullable = false, length = 5)
    private PredictionBucket bucket;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PredictionStatus status;

    @Column(nullable = false)
    private int points;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "scored_at")
    private Instant scoredAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    public Prediction(
            Long userId,
            Long overId,
            PredictionBucket bucket
    ) {
        this.userId = Objects.requireNonNull(userId);
        this.overId = Objects.requireNonNull(overId);
        this.bucket = Objects.requireNonNull(bucket);
        this.status = PredictionStatus.PENDING;
        this.points = 0;
        this.createdAt = Instant.now();
    }

    public void settle(int points) {

        if (status != PredictionStatus.PENDING) {
            throw new IllegalStateException(
                    "Prediction is not pending"
            );
        }

        if (points != 0 && points != 3 && points != 10) {
            throw new IllegalArgumentException(
                    "Invalid prediction points"
            );
        }

        this.points = points;
        this.status = PredictionStatus.SCORED;
        this.scoredAt = Instant.now();
    }

    public void cancel() {

        if (status != PredictionStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending predictions can be cancelled"
            );
        }

        this.status = PredictionStatus.CANCELLED;
        this.points = 0;
        this.cancelledAt = Instant.now();
    }
}