package com.krikbuzz.live.redis.config;

import com.krikbuzz.live.redis.service.RedisMatchEventSubscriber;

import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
@Slf4j
@ConditionalOnProperty(
        prefix = "krikbuzz.redis",
        name = "enabled",
        havingValue = "true"
)
public class RedisPubSubConfig {

    @Bean
    public RedisMessageListenerContainer redisMatchListenerContainer(
            RedisConnectionFactory connectionFactory,
            RedisProperties properties,
            RedisMatchEventSubscriber subscriber
    ) {

        RedisMessageListenerContainer container =
                new RedisMessageListenerContainer();

        container.setConnectionFactory(connectionFactory);

        container.setRecoveryInterval(5000L);

        container.setErrorHandler(exception ->
                log.warn(
                        "Redis subscription error: reason={}",
                        exception.getClass().getSimpleName()
                )
        );

        container.addMessageListener(
                subscriber,
                new ChannelTopic(properties.getChannel())
        );

        log.info(
                "Redis match subscription configured: channel={}",
                properties.getChannel()
        );

        return container;
    }
}
