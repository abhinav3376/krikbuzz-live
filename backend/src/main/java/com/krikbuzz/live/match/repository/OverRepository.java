package com.krikbuzz.live.match.repository;

import com.krikbuzz.live.match.entity.Over;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OverRepository
        extends JpaRepository<Over, Long> {

    Optional<Over> findByInningsIdAndOverNumber(
            Long inningsId, int overNumber);

    Optional<Over> findFirstByInningsIdOrderByOverNumberDesc(
            Long inningsId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Over o WHERE o.id = :id")
    Optional<Over> findByIdForUpdate(@Param("id") Long id);
}