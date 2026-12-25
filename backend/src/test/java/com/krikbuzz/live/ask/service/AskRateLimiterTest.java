package com.krikbuzz.live.ask.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class AskRateLimiterTest {

    private AskRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {

        rateLimiter = new AskRateLimiter();
    }

    @Test
    void shouldAllowFirstQuestion() {

        assertTrue(
                rateLimiter.tryAcquire(1L)
        );
    }

    @Test
    void shouldAllowFiveQuestions() {

        for (int i = 0; i < 5; i++) {

            assertTrue(
                    rateLimiter.tryAcquire(1L)
            );
        }
    }

    @Test
    void shouldRejectSixthQuestion() {

        for (int i = 0; i < 5; i++) {

            assertTrue(
                    rateLimiter.tryAcquire(1L)
            );
        }

        assertFalse(
                rateLimiter.tryAcquire(1L)
        );
    }

    @Test
    void shouldMaintainIndependentUserLimits() {

        for (int i = 0; i < 5; i++) {

            assertTrue(
                    rateLimiter.tryAcquire(1L)
            );
        }

        assertFalse(
                rateLimiter.tryAcquire(1L)
        );

        for (int i = 0; i < 5; i++) {

            assertTrue(
                    rateLimiter.tryAcquire(2L)
            );
        }

        assertFalse(
                rateLimiter.tryAcquire(2L)
        );
    }

    @Test
    void shouldContinueRejectingAfterLimitReached() {

        for (int i = 0; i < 5; i++) {

            assertTrue(
                    rateLimiter.tryAcquire(1L)
            );
        }

        for (int i = 0; i < 10; i++) {

            assertFalse(
                    rateLimiter.tryAcquire(1L)
            );
        }
    }

    @Test
    void shouldEnforceLimitUnderConcurrentRequests()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(20);

        CountDownLatch startSignal =
                new CountDownLatch(1);

        try {

            List<Callable<Boolean>> tasks =
                    new ArrayList<>();

            for (int i = 0; i < 20; i++) {

                tasks.add(() -> {

                    startSignal.await();

                    return rateLimiter.tryAcquire(1L);
                });
            }

            List<Future<Boolean>> results =
                    new ArrayList<>();

            for (Callable<Boolean> task : tasks) {

                results.add(executor.submit(task));
            }

            startSignal.countDown();

            int accepted = 0;

            for (Future<Boolean> result : results) {

                if (result.get(5, TimeUnit.SECONDS)) {

                    accepted++;
                }
            }

            assertEquals(5, accepted);

        } finally {

            executor.shutdownNow();
        }
    }
}