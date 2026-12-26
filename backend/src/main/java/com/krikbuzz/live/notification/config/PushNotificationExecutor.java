package com.krikbuzz.live.notification.config;

import jakarta.annotation.PreDestroy;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
public class PushNotificationExecutor {

    private final AtomicInteger threadCounter =
            new AtomicInteger();

    private final ThreadPoolExecutor executor =
            new ThreadPoolExecutor(
                    2,
                    2,
                    30,
                    TimeUnit.SECONDS,
                    new ArrayBlockingQueue<>(64),
                    runnable -> {

                        Thread thread = new Thread(
                                runnable,
                                "wicket-push-"
                                        + threadCounter.incrementAndGet()
                        );

                        thread.setDaemon(true);

                        return thread;
                    },
                    new ThreadPoolExecutor.AbortPolicy()
            );

    public boolean submit(Runnable task) {

        try {

            executor.execute(task);

            return true;

        } catch (RejectedExecutionException exception) {

            log.warn(
                    "Push notification queue unavailable; task dropped"
            );

            return false;
        }
    }

    @PreDestroy
    public void shutdown() {

        executor.shutdownNow();
    }
}
