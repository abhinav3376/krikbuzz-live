package com.krikbuzz.live.match.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "players")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Player {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "team_side", nullable = false, columnDefinition = "char(1)")
    private char teamSide;

    @Enumerated(EnumType.STRING)
    @Column(name = "player_role", nullable = false, length = 20)
    private PlayerRole playerRole;

    public Player(String matchId, String name,
                  char teamSide, PlayerRole playerRole) {

        if (teamSide != 'A' && teamSide != 'B') {
            throw new IllegalArgumentException("Invalid team side");
        }

        this.matchId = matchId;
        this.name = name;
        this.teamSide = teamSide;
        this.playerRole = playerRole;
    }
}