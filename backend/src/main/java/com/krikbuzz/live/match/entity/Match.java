package com.krikbuzz.live.match.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;

import java.time.Instant;

@Entity
@Table(name = "matches")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Match {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "team_a", nullable = false, length = 100)
    private String teamA;

    @Column(name = "team_b", nullable = false, length = 100)
    private String teamB;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchStatus status = MatchStatus.UPCOMING;

    @Column(name = "overs_per_innings", nullable = false)
    private int oversPerInnings = 20;

    @Column(name = "last_seq", nullable = false)
    private long lastSeq = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Match(String id, String teamA, String teamB,
                 int oversPerInnings) {

        if (oversPerInnings <= 0) {
            throw new IllegalArgumentException("Invalid overs");
        }

        if (teamA.equals(teamB)) {
            throw new IllegalArgumentException("Teams must differ");
        }

        this.id = id;
        this.teamA = teamA;
        this.teamB = teamB;
        this.oversPerInnings = oversPerInnings;
    }

    public void start() {
        this.status = MatchStatus.LIVE;
    }

    public void complete() {
        this.status = MatchStatus.COMPLETED;
    }

    public long nextSequence() {
        return ++lastSeq;
    }
}