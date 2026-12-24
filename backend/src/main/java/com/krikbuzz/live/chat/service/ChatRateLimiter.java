
package com.krikbuzz.live.chat.service;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
public class ChatRateLimiter {

    private static final int MAX_ATTEMPTS = 5;

    private static final long WINDOW_NANOS =
            TimeUnit.SECONDS.toNanos(10);

    private static final long CLEANUP_INTERVAL_NANOS =
            TimeUnit.SECONDS.toNanos(30);

    private final Map<Long, Deque<Long>> attempts =
            new HashMap<>();

    private long lastCleanup = System.nanoTime();

    public synchronized boolean tryAcquire(Long userId) {

        long now = System.nanoTime();

        if (now - lastCleanup >= CLEANUP_INTERVAL_NANOS) {
            cleanup(now);
            lastCleanup = now;
        }

        Deque<Long> timestamps = attempts.computeIfAbsent(
                userId,
                ignored -> new ArrayDeque<>()
        );

        removeExpired(timestamps, now);

        if (timestamps.size() >= MAX_ATTEMPTS) {
            return false;
        }

        timestamps.addLast(now);

        return true;
    }

    private void removeExpired(
            Deque<Long> timestamps,
            long now
    ) {
        while (!timestamps.isEmpty()
                && now - timestamps.peekFirst() >= WINDOW_NANOS) {

            timestamps.removeFirst();
        }
    }

    private void cleanup(long now) {

        Iterator<Map.Entry<Long, Deque<Long>>> iterator =
                attempts.entrySet().iterator();

        while (iterator.hasNext()) {

            Map.Entry<Long, Deque<Long>> entry =
                    iterator.next();

            removeExpired(entry.getValue(), now);

            if (entry.getValue().isEmpty()) {
                iterator.remove();
            }
        }
    }
}
