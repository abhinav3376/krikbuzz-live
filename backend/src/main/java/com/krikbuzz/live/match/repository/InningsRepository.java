package com.krikbuzz.live.match.repository;

import com.krikbuzz.live.match.entity.Innings;
import com.krikbuzz.live.match.entity.InningsStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InningsRepository
        extends JpaRepository<Innings, Long> {

    Optional<Innings> findByCycleIdAndStatus(
            Long cycleId, InningsStatus status);

    Optional<Innings> findByCycleIdAndInningsNumber(
            Long cycleId, int inningsNumber);

    List<Innings> findByCycleIdOrderByInningsNumberAsc(
            Long cycleId);
}