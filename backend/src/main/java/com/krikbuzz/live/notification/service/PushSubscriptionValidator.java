package com.krikbuzz.live.notification.service;

import com.krikbuzz.live.notification.dto.PushSubscriptionRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;

@Component
public class PushSubscriptionValidator {

    private static final Set<String> TRUSTED_HOSTS = Set.of(
            "fcm.googleapis.com",
            "updates.push.services.mozilla.com",
            "web.push.apple.com"
    );

    public void validate(PushSubscriptionRequest request) {

        validateEndpoint(request.endpoint());

        validateKeys(
                request.keys().p256dh(),
                request.keys().auth()
        );
    }

    public void validateEndpoint(String endpoint) {

        if (endpoint == null
                || endpoint.isBlank()
                || endpoint.length() > 2048) {
            throw invalid("Invalid push endpoint");
        }

        URI uri;

        try {
            uri = URI.create(endpoint);
        } catch (IllegalArgumentException exception) {
            throw invalid("Invalid push endpoint");
        }

        if (!"https".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawFragment() != null
                || (uri.getPort() != -1 && uri.getPort() != 443)
                || uri.getRawPath() == null
                || uri.getRawPath().length() <= 1) {

            throw invalid("Invalid push endpoint");
        }

        String host = uri.getHost()
                .toLowerCase(Locale.ROOT);

        if (!TRUSTED_HOSTS.contains(host)) {
            throw invalid("Unsupported push notification provider");
        }
    }

    private void validateKeys(
            String publicKey,
            String authSecret
    ) {

        byte[] publicKeyBytes = decode(publicKey);
        byte[] authBytes = decode(authSecret);

        if (publicKeyBytes.length != 65
                || publicKeyBytes[0] != 0x04) {

            throw invalid("Invalid subscription public key");
        }

        if (authBytes.length != 16) {
            throw invalid("Invalid subscription authentication key");
        }
    }

    private byte[] decode(String value) {

        if (value == null
                || value.isBlank()
                || value.length() > 128) {

            throw invalid("Invalid subscription encryption key");
        }

        try {
            return Base64.getUrlDecoder().decode(value);
        } catch (IllegalArgumentException exception) {
            throw invalid("Invalid subscription encryption key");
        }
    }

    private ResponseStatusException invalid(String message) {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }
}
