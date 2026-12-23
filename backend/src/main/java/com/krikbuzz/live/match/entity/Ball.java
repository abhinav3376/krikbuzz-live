package com.krikbuzz.live.match.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "balls")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ball {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "cycle_id", nullable = false)
    private Long cycleId;

    @Column(name = "over_id", nullable = false)
    private Long overId;

    @Column(nullable = false)
    private long seq;

    @Column(name = "delivery_number", nullable = false)
    private int deliveryNumber;

    @Column(name = "batter_id", nullable = false)
    private Long batterId;

    @Column(name = "bowler_id", nullable = false)
    private Long bowlerId;

    @Column(name = "batter_runs", nullable = false)
    private int batterRuns;

    @Column(name = "extra_runs", nullable = false)
    private int extraRuns;

    @Enumerated(EnumType.STRING)
    @Column(name = "extra_type", nullable = false, length = 15)
    private ExtraType extraType;

    @Column(name = "is_legal", nullable = false)
    private boolean legal;

    @Column(name = "is_wicket", nullable = false)
    private boolean wicket;

    @Column(name = "dismissed_player_id")
    private Long dismissedPlayerId;

    @Column(name = "score_after", nullable = false)
    private int scoreAfter;

    @Column(name = "wickets_after", nullable = false)
    private int wicketsAfter;

    @Column(name = "legal_balls_after", nullable = false)
    private int legalBallsAfter;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Ball(String matchId, Long cycleId, Long overId,
                long seq, int deliveryNumber,
                Long batterId, Long bowlerId,
                int batterRuns, int extraRuns,
                ExtraType extraType, boolean wicket,
                Long dismissedPlayerId, int scoreAfter,
                int wicketsAfter, int legalBallsAfter) {

        Objects.requireNonNull(extraType);

        if (seq <= 0 || deliveryNumber <= 0) {
            throw new IllegalArgumentException("Invalid delivery");
        }

        if (batterRuns < 0 || extraRuns < 0) {
            throw new IllegalArgumentException("Invalid runs");
        }

        if ((extraType == ExtraType.NONE && extraRuns != 0)
                || (extraType != ExtraType.NONE && extraRuns == 0)) {
            throw new IllegalArgumentException("Invalid extras");
        }

        if (extraType == ExtraType.WIDE && batterRuns != 0) {
            throw new IllegalArgumentException("Invalid wide");
        }

        if (wicket != (dismissedPlayerId != null)) {
            throw new IllegalArgumentException("Invalid dismissal");
        }

        if (scoreAfter < 0 || wicketsAfter < 0
                || wicketsAfter > 10 || legalBallsAfter < 0) {
            throw new IllegalArgumentException("Invalid scoreboard");
        }

        this.matchId = matchId;
        this.cycleId = cycleId;
        this.overId = overId;
        this.seq = seq;
        this.deliveryNumber = deliveryNumber;
        this.batterId = batterId;
        this.bowlerId = bowlerId;
        this.batterRuns = batterRuns;
        this.extraRuns = extraRuns;
        this.extraType = extraType;

        this.legal = extraType != ExtraType.WIDE
                && extraType != ExtraType.NO_BALL;

        this.wicket = wicket;
        this.dismissedPlayerId = dismissedPlayerId;
        this.scoreAfter = scoreAfter;
        this.wicketsAfter = wicketsAfter;
        this.legalBallsAfter = legalBallsAfter;
    }

    public int getTotalRuns() {
        return batterRuns + extraRuns;
    }
}