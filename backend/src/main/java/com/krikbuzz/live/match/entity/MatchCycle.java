package com.krikbuzz.live.match.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "match_cycles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MatchCycle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "cycle_number", nullable = false)
    private int cycleNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CycleStatus status = CycleStatus.LIVE;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;

    public MatchCycle(String matchId, int cycleNumber) {
        if (cycleNumber <= 0) {
            throw new IllegalArgumentException("Invalid cycle number");
        }

        this.matchId = matchId;
        this.cycleNumber = cycleNumber;
    }

    public void complete() {
        if (status != CycleStatus.LIVE) {
            throw new IllegalStateException("Cycle is not live");
        }

        this.status = CycleStatus.COMPLETED;
        this.completedAt = Instant.now();
    }
}