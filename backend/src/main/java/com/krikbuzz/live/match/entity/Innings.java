package com.krikbuzz.live.match.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "innings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Innings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cycle_id", nullable = false)
    private Long cycleId;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "batting_side", nullable = false, columnDefinition = "char(1)")
    private char battingSide;

    @Column(nullable = false)
    private int runs = 0;

    @Column(nullable = false)
    private int wickets = 0;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InningsStatus status = InningsStatus.UPCOMING;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Innings(Long cycleId, int inningsNumber, char battingSide) {

        if (inningsNumber < 1 || inningsNumber > 2) {
            throw new IllegalArgumentException("Invalid innings number");
        }

        if (battingSide != 'A' && battingSide != 'B') {
            throw new IllegalArgumentException("Invalid batting side");
        }

        this.cycleId = cycleId;
        this.inningsNumber = inningsNumber;
        this.battingSide = battingSide;
    }

    public void start() {
        if (status != InningsStatus.UPCOMING) {
            throw new IllegalStateException("Innings cannot start");
        }

        this.status = InningsStatus.LIVE;
        this.startedAt = Instant.now();
    }

    public void recordDelivery(int totalRuns, boolean legal,
                               boolean wicket) {

        if (status != InningsStatus.LIVE || wickets >= 10) {
            throw new IllegalStateException("Innings is not active");
        }

        if (totalRuns < 0) {
            throw new IllegalArgumentException("Invalid runs");
        }

        this.runs += totalRuns;

        if (legal) {
            this.legalBalls++;
        }

        if (wicket) {
            this.wickets++;
        }
    }

    public void complete() {
        if (status != InningsStatus.LIVE) {
            throw new IllegalStateException("Innings is not live");
        }

        this.status = InningsStatus.COMPLETED;
        this.completedAt = Instant.now();
    }

    public String getOvers() {
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public double getRunRate() {
        return legalBalls == 0 ? 0.0 : runs * 6.0 / legalBalls;
    }
}