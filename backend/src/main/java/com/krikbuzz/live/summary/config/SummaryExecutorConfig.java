package com.krikbuzz.live.summary.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Configuration
public class SummaryExecutorConfig {

    @Bean(
            name = "inningsSummaryExecutor",
            destroyMethod = "shutdown"
    )
    public ExecutorService inningsSummaryExecutor() {

        return new ThreadPoolExecutor(
                1,
                1,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(16),

                runnable -> {

                    Thread thread = new Thread(
                            runnable,
                            "innings-summary-worker"
                    );

                    thread.setDaemon(true);

                    return thread;
                },

                new ThreadPoolExecutor.AbortPolicy()
        );
    }
}