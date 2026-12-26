package com.krikbuzz.live.notification.dto;

public record PushConfigurationResponse(
        boolean enabled,
        String publicKey
) {
}
