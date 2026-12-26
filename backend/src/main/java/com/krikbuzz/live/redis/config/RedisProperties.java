package com.krikbuzz.live.redis.config;

import lombok.Getter;
import lombok.Setter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "krikbuzz.redis")
public class RedisProperties {

    private boolean enabled = false;

    private String channel = "krikbuzz:match-events:v1";
}
