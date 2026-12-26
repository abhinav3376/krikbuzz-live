package com.krikbuzz.live.redis.service;

import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class RedisInstanceIdentity {

    private final String instanceId =
            UUID.randomUUID().toString();

    public String getInstanceId() {
        return instanceId;
    }
}
