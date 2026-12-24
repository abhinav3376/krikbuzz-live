package com.krikbuzz.live.chat.service;

import com.krikbuzz.live.chat.dto.ChatMessageResponse;
import com.krikbuzz.live.chat.entity.ChatMessage;
import com.krikbuzz.live.chat.event.ChatCommittedEvent;
import com.krikbuzz.live.chat.repository.ChatMessageRepository;
import com.krikbuzz.live.match.repository.MatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ChatPersistenceService {

    private final ChatMessageRepository chatMessageRepository;

    private final MatchRepository matchRepository;

    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public ChatMessageResponse saveMessage(
            String matchId,
            Long userId,
            String userName,
            String text
    ) {

        matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Match not found"
                        )
                );

        ChatMessage message = new ChatMessage(
                matchId,
                userId,
                text
        );

        ChatMessage savedMessage =
                chatMessageRepository.saveAndFlush(message);

        ChatMessageResponse response =
                ChatMessageResponse.from(
                        savedMessage,
                        userName
                );

        eventPublisher.publishEvent(
                new ChatCommittedEvent(response)
        );

        return response;
    }
}