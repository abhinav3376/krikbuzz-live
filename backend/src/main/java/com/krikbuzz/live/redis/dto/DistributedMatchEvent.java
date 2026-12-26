package com.krikbuzz.live.redis.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record DistributedMatchEvent(
        int version,
        String originInstanceId,
        String matchId,
        String eventType,
        Long sequence,
        JsonNode payload
) {
}
