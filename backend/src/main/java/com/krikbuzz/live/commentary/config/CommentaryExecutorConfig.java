
package com.krikbuzz.live.commentary.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Configuration
public class CommentaryExecutorConfig {

    @Bean(
            name = "commentaryExecutor",
            destroyMethod = "shutdownNow"
    )
    public ExecutorService commentaryExecutor() {

        return new ThreadPoolExecutor(
                2,
                2,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(32),
                Thread.ofPlatform()
                        .name("commentary-worker-", 0)
                        .factory(),
                new ThreadPoolExecutor.AbortPolicy()
        );
    }
}
