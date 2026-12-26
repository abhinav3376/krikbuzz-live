package com.krikbuzz.live.redis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.redis.config.RedisProperties;
import com.krikbuzz.live.redis.dto.DistributedMatchEvent;

import jakarta.annotation.PreDestroy;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
public class RedisMatchEventPublisher {

    private static final Set<String> PAYLOAD_EVENTS = Set.of(
            "chat",
            "commentary",
            "innings_summary"
    );

    private final RedisProperties properties;
    private final RedisInstanceIdentity identity;
    private final ObjectMapper objectMapper;

    private final ObjectProvider<StringRedisTemplate> redisProvider;

    private final ThreadPoolExecutor executor =
            new ThreadPoolExecutor(
                    1,
                    1,
                    0L,
                    TimeUnit.MILLISECONDS,
                    new ArrayBlockingQueue<>(256),
                    task -> {
                        Thread thread = new Thread(
                                task,
                                "redis-match-publisher"
                        );

                        thread.setDaemon(true);

                        return thread;
                    },
                    new ThreadPoolExecutor.AbortPolicy()
            );

    public RedisMatchEventPublisher(
            RedisProperties properties,
            RedisInstanceIdentity identity,
            ObjectMapper objectMapper,
            ObjectProvider<StringRedisTemplate> redisProvider
    ) {
        this.properties = properties;
        this.identity = identity;
        this.objectMapper = objectMapper;
        this.redisProvider = redisProvider;
    }

    public void publishBall(
            String matchId,
            long sequence
    ) {

        if (!properties.isEnabled() || sequence <= 0) {
            return;
        }

        enqueue(
                new DistributedMatchEvent(
                        1,
                        identity.getInstanceId(),
                        matchId,
                        "ball",
                        sequence,
                        null
                )
        );
    }

    public void publishEvent(
            String matchId,
            String eventType,
            String payloadJson
    ) {

        if (!properties.isEnabled()
                || !PAYLOAD_EVENTS.contains(eventType)) {
            return;
        }

        try {

            JsonNode payload =
                    objectMapper.readTree(payloadJson);

            enqueue(
                    new DistributedMatchEvent(
                            1,
                            identity.getInstanceId(),
                            matchId,
                            eventType,
                            null,
                            payload
                    )
            );

        } catch (Exception exception) {

            log.warn(
                    "Unable to prepare Redis event: type={}",
                    eventType
            );
        }
    }

    private void enqueue(
            DistributedMatchEvent event
    ) {

        try {

            executor.execute(() -> publish(event));

        } catch (RejectedExecutionException exception) {

            log.warn(
                    "Redis event queue unavailable: type={}",
                    event.eventType()
            );
        }
    }

    private void publish(
            DistributedMatchEvent event
    ) {

        try {

            StringRedisTemplate redis =
                    redisProvider.getIfAvailable();

            if (redis == null) {
                return;
            }

            String json =
                    objectMapper.writeValueAsString(event);

            redis.convertAndSend(
                    properties.getChannel(),
                    json
            );

            log.debug(
                    "Redis event published: matchId={}, type={}",
                    event.matchId(),
                    event.eventType()
            );

        } catch (Exception exception) {

            log.warn(
                    "Redis publish failed: type={}, reason={}",
                    event.eventType(),
                    exception.getClass().getSimpleName()
            );
        }
    }

    @PreDestroy
    public void shutdown() {

        executor.shutdownNow();
    }
}
