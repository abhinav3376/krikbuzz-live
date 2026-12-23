package com.krikbuzz.live.match.repository;

import com.krikbuzz.live.match.entity.CycleStatus;
import com.krikbuzz.live.match.entity.MatchCycle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MatchCycleRepository
        extends JpaRepository<MatchCycle, Long> {

    Optional<MatchCycle> findByMatchIdAndStatus(
            String matchId, CycleStatus status);

    Optional<MatchCycle> findFirstByMatchIdOrderByCycleNumberDesc(
            String matchId);
}