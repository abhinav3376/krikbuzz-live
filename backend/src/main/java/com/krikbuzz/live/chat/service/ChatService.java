
package com.krikbuzz.live.chat.service;

import com.krikbuzz.live.auth.security.AuthenticatedUser;
import com.krikbuzz.live.chat.dto.ChatMessageResponse;
import com.krikbuzz.live.chat.dto.ChatRequest;
import com.krikbuzz.live.chat.moderation.ModerationDecision;
import com.krikbuzz.live.chat.moderation.ModerationService;
import com.krikbuzz.live.match.repository.MatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final MatchRepository matchRepository;

    private final ChatRateLimiter chatRateLimiter;

    private final ModerationService moderationService;

    private final ChatPersistenceService chatPersistenceService;

    public ChatMessageResponse sendMessage(
            String matchId,
            AuthenticatedUser user,
            ChatRequest request
    ) {

        String text = request.text().strip();

        if (text.isBlank() || text.length() > 500) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid chat message"
            );
        }

        if (!matchRepository.existsById(matchId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Match not found"
            );
        }

        if (!chatRateLimiter.tryAcquire(user.id())) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "You can send only 5 messages every 10 seconds"
            );
        }

        ModerationDecision decision =
                moderationService.moderate(text);

        if (!decision.allowed()) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    decision.reason()
            );
        }

        return chatPersistenceService.saveMessage(
                matchId,
                user.id(),
                user.name(),
                text
        );
    }
}
