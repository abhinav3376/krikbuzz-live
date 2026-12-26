package com.krikbuzz.live.notification.service;

import com.krikbuzz.live.match.exception.MatchNotFoundException;
import com.krikbuzz.live.match.repository.MatchRepository;
import com.krikbuzz.live.notification.config.PushProperties;
import com.krikbuzz.live.notification.config.PushRuntime;
import com.krikbuzz.live.notification.dto.PushConfigurationResponse;
import com.krikbuzz.live.notification.dto.PushSubscriptionRequest;
import com.krikbuzz.live.notification.dto.PushSubscriptionResponse;
import com.krikbuzz.live.notification.repository.PushSubscriptionRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class PushSubscriptionService {

    private final PushProperties properties;

    private final PushRuntime runtime;

    private final PushSubscriptionValidator validator;

    private final PushSubscriptionRepository repository;

    private final MatchRepository matchRepository;

    public PushConfigurationResponse getConfiguration() {

        boolean available = runtime.isReady();

        return new PushConfigurationResponse(
                available,
                available ? properties.getPublicKey() : ""
        );
    }

    @Transactional
    public PushSubscriptionResponse subscribe(
            Long userId,
            String matchId,
            PushSubscriptionRequest request
    ) {

        if (!getConfiguration().enabled()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Push notifications are unavailable"
            );
        }

        requireMatch(matchId);

        validator.validate(request);

        if (!repository.lockUser(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED
            );
        }

        var existing = repository.findByMatchAndEndpoint(
                matchId,
                request.endpoint()
        );

        if (existing.isPresent()) {

            if (!existing.get().userId().equals(userId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Subscription is already registered"
                );
            }

        } else if (
                repository.countByUserId(userId)
                        >= properties.getMaxSubscriptionsPerUser()
        ) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Subscription limit reached"
            );
        }

        boolean saved = repository.save(
                userId,
                matchId,
                request.endpoint(),
                request.keys().p256dh(),
                request.keys().auth()
        );

        if (!saved) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Subscription is already registered"
            );
        }

        return new PushSubscriptionResponse(true);
    }

    @Transactional
    public PushSubscriptionResponse unsubscribe(
            Long userId,
            String matchId,
            String endpoint
    ) {

        requireMatch(matchId);

        validator.validateEndpoint(endpoint);

        repository.deleteOwned(
                userId,
                matchId,
                endpoint
        );

        return new PushSubscriptionResponse(false);
    }

    private void requireMatch(String matchId) {

        if (!matchRepository.existsById(matchId)) {
            throw new MatchNotFoundException(matchId);
        }
    }
}
