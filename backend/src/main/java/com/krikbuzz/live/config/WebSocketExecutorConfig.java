package com.krikbuzz.live.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

@Configuration
public class WebSocketExecutorConfig {

    @Bean(
            name = "webSocketDeliveryExecutor",
            destroyMethod = "shutdownNow"
    )
    public ExecutorService webSocketDeliveryExecutor() {

        return Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual()
                        .name("ws-delivery-", 0)
                        .factory()
        );
    }

    @Bean(
            name = "webSocketDispatcherExecutor",
            destroyMethod = "shutdownNow"
    )
    public ScheduledExecutorService webSocketDispatcherExecutor() {

        return Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform()
                        .name("ws-dispatcher-", 0)
                        .daemon(true)
                        .factory()
        );
    }
}