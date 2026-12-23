package com.krikbuzz.live.match.repository;

import com.krikbuzz.live.match.entity.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlayerRepository
        extends JpaRepository<Player, Long> {

    List<Player> findByMatchId(String matchId);

    List<Player> findByMatchIdAndTeamSideOrderByIdAsc(
            String matchId, char teamSide);
}