package com.krikbuzz.live.match.repository;

import com.krikbuzz.live.match.entity.Ball;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface BallRepository
        extends JpaRepository<Ball, Long> {

    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(
            String matchId, long seq, Pageable pageable);

    Optional<Ball> findFirstByMatchIdOrderBySeqDesc(
            String matchId);

    Optional<Ball> findFirstByOverIdOrderByDeliveryNumberDesc(
            Long overId);

    List<Ball> findByOverIdOrderByDeliveryNumberAsc(
            Long overId);

    List<Ball> findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc(
            String matchId, long since, long upperSeq,
            Pageable pageable);
}