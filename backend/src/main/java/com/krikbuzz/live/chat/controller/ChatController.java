
package com.krikbuzz.live.chat.controller;

import com.krikbuzz.live.auth.security.AuthenticatedUser;
import com.krikbuzz.live.chat.dto.ChatHistoryResponse;
import com.krikbuzz.live.chat.dto.ChatMessageResponse;
import com.krikbuzz.live.chat.dto.ChatRequest;
import com.krikbuzz.live.chat.service.ChatQueryService;
import com.krikbuzz.live.chat.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/matches/{matchId}/chat")
public class ChatController {

    private final ChatService chatService;

    private final ChatQueryService chatQueryService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChatMessageResponse sendMessage(
            @PathVariable String matchId,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody ChatRequest request
    ) {

        return chatService.sendMessage(
                matchId,
                user,
                request
        );
    }

    @GetMapping
    public ChatHistoryResponse getHistory(
            @PathVariable String matchId
    ) {

        return chatQueryService.getHistory(matchId);
    }
}
