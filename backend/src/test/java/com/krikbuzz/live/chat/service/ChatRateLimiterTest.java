
package com.krikbuzz.live.chat.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ChatRateLimiterTest {

    private ChatRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new ChatRateLimiter();
    }

    @Test
    void allowsFirstFiveAttempts() {

        for (int i = 0; i < 5; i++) {
            assertTrue(rateLimiter.tryAcquire(1L));
        }
    }

    @Test
    void rejectsSixthAttempt() {

        for (int i = 0; i < 5; i++) {
            assertTrue(rateLimiter.tryAcquire(1L));
        }

        assertFalse(rateLimiter.tryAcquire(1L));
    }

    @Test
    void maintainsIndependentLimitsForDifferentUsers() {

        for (int i = 0; i < 5; i++) {
            assertTrue(rateLimiter.tryAcquire(1L));
        }

        assertFalse(rateLimiter.tryAcquire(1L));

        for (int i = 0; i < 5; i++) {
            assertTrue(rateLimiter.tryAcquire(2L));
        }

        assertFalse(rateLimiter.tryAcquire(2L));
    }

    @Test
    void rejectsRepeatedAttemptsAfterLimitIsReached() {

        for (int i = 0; i < 5; i++) {
            assertTrue(rateLimiter.tryAcquire(1L));
        }

        for (int i = 0; i < 10; i++) {
            assertFalse(rateLimiter.tryAcquire(1L));
        }
    }

    @Test
    void enforcesLimitUnderConcurrentRequests()
            throws InterruptedException {

        int requests = 20;

        ExecutorService executor =
                Executors.newFixedThreadPool(requests);

        CountDownLatch start = new CountDownLatch(1);

        CountDownLatch finished =
                new CountDownLatch(requests);

        AtomicInteger accepted = new AtomicInteger();

        try {

            for (int i = 0; i < requests; i++) {

                executor.submit(() -> {

                    try {

                        start.await();

                        if (rateLimiter.tryAcquire(1L)) {
                            accepted.incrementAndGet();
                        }

                    } catch (InterruptedException exception) {

                        Thread.currentThread().interrupt();

                    } finally {

                        finished.countDown();
                    }
                });
            }

            start.countDown();

            assertTrue(
                    finished.await(5, TimeUnit.SECONDS)
            );

            assertEquals(5, accepted.get());

        } finally {

            executor.shutdownNow();
        }
    }
}
