package com.krikbuzz.live.match.repository;

import com.krikbuzz.live.match.entity.Over;
import com.krikbuzz.live.match.entity.OverStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OverRepository
        extends JpaRepository<Over, Long> {

    Optional<Over> findByInningsIdAndOverNumber(
            Long inningsId, int overNumber);

    Optional<Over> findFirstByInningsIdOrderByOverNumberDesc(
            Long inningsId);

    List<Over> findByInningsIdAndStatusOrderByOverNumberAsc(
            Long inningsId, OverStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Over o WHERE o.id = :id")
    Optional<Over> findByIdForUpdate(@Param("id") Long id);
}