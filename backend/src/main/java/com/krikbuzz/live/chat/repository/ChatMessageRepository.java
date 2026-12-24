
package com.krikbuzz.live.chat.repository;

import com.krikbuzz.live.chat.entity.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository
        extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findByMatchIdOrderByIdDesc(
            String matchId,
            Pageable pageable
    );

    List<ChatMessage> findByMatchIdAndIdGreaterThanOrderByIdAsc(
            String matchId,
            Long id,
            Pageable pageable
    );
}
