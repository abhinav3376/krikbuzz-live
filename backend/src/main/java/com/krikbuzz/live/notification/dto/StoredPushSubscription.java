package com.krikbuzz.live.notification.dto;

public record StoredPushSubscription(
        Long id,
        Long userId,
        String matchId,
        String endpoint,
        String p256dh,
        String authSecret
) {

    @Override
    public String toString() {

        return "StoredPushSubscription[id=" + id
                + ", userId=" + userId
                + ", matchId=" + matchId + "]";
    }
}
