package com.krikbuzz.live.ask.controller;

import com.krikbuzz.live.ask.dto.AskRequest;
import com.krikbuzz.live.ask.dto.AskResponse;
import com.krikbuzz.live.ask.service.AskService;

import com.krikbuzz.live.auth.security.AuthenticatedUser;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/matches/{matchId}/ask")
public class AskController {

    private final AskService askService;

    @PostMapping
    public AskResponse ask(

            @PathVariable String matchId,

            @AuthenticationPrincipal AuthenticatedUser user,

            @Valid @RequestBody AskRequest request

    ) {

        return askService.ask(
                matchId,
                user.id(),
                request
        );
    }
}