package com.krikbuzz.live.notification.controller;

import com.krikbuzz.live.auth.security.AuthenticatedUser;
import com.krikbuzz.live.notification.dto.PushConfigurationResponse;
import com.krikbuzz.live.notification.dto.PushSubscriptionRequest;
import com.krikbuzz.live.notification.dto.PushSubscriptionResponse;
import com.krikbuzz.live.notification.dto.PushUnsubscribeRequest;
import com.krikbuzz.live.notification.service.PushSubscriptionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PushSubscriptionController {

    private final PushSubscriptionService subscriptionService;

    @GetMapping("/push/config")
    public PushConfigurationResponse getConfiguration() {

        return subscriptionService.getConfiguration();
    }

    @PostMapping("/matches/{matchId}/push/subscribe")
    public PushSubscriptionResponse subscribe(
            @PathVariable String matchId,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody PushSubscriptionRequest request
    ) {

        return subscriptionService.subscribe(
                user.id(),
                matchId,
                request
        );
    }

    @PostMapping("/matches/{matchId}/push/unsubscribe")
    public PushSubscriptionResponse unsubscribe(
            @PathVariable String matchId,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody PushUnsubscribeRequest request
    ) {

        return subscriptionService.unsubscribe(
                user.id(),
                matchId,
                request.endpoint()
        );
    }
}
