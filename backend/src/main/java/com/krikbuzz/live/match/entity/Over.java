package com.krikbuzz.live.match.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "overs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Over {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "innings_id", nullable = false)
    private Long inningsId;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns = 0;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls = 0;

    @Column(nullable = false)
    private int wickets = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OverStatus status = OverStatus.OPEN;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Over(Long inningsId, int overNumber) {

        if (overNumber <= 0) {
            throw new IllegalArgumentException("Invalid over number");
        }

        this.inningsId = inningsId;
        this.overNumber = overNumber;
    }

    public void lock() {

        if (status != OverStatus.OPEN) {
            throw new IllegalStateException("Over cannot be locked");
        }

        this.status = OverStatus.LOCKED;
        this.startedAt = Instant.now();
    }

    public void recordDelivery(
            int runs,
            boolean legal,
            boolean wicket
    ) {

        if (status != OverStatus.LOCKED || legalBalls >= 6) {
            throw new IllegalStateException("Over is not active");
        }

        if (runs < 0) {
            throw new IllegalArgumentException("Invalid runs");
        }

        this.totalRuns += runs;

        if (legal) {
            this.legalBalls++;
        }

        if (wicket) {
            this.wickets++;
        }
    }

    public boolean isComplete() {
        return legalBalls == 6;
    }

    public void markScored() {

        if (status != OverStatus.LOCKED) {
            throw new IllegalStateException("Over cannot be scored");
        }

        this.status = OverStatus.SCORED;
        this.completedAt = Instant.now();
    }

    public void cancel() {

        if (status != OverStatus.OPEN
                || startedAt != null
                || legalBalls != 0
                || totalRuns != 0
                || wickets != 0) {

            throw new IllegalStateException(
                    "Only unplayed overs can be cancelled"
            );
        }

        this.status = OverStatus.CANCELLED;
        this.completedAt = Instant.now();
    }
}