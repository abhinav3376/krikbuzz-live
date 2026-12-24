
package com.krikbuzz.live.ai.quota;

import com.krikbuzz.live.ai.exception.AiUnavailableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static com.krikbuzz.live.ai.quota.AiTaskType.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "krikbuzz.ai.enabled=true",
        "krikbuzz.ai.api-key=test-only-key",
        "krikbuzz.ai.model=test-interactive-model",
        "krikbuzz.ai.background-model=test-background-model",
        "krikbuzz.ai.interactive-requests-per-minute=5",
        "krikbuzz.ai.background-requests-per-minute=5",
        "krikbuzz.ai.interactive-tokens-per-minute=1000",
        "krikbuzz.ai.background-tokens-per-minute=1000",
        "krikbuzz.ai.interactive-requests-per-day=8",
        "krikbuzz.ai.background-requests-per-day=8",
        "krikbuzz.ai.moderation-daily-budget=5",
        "krikbuzz.ai.ask-daily-budget=3",
        "krikbuzz.ai.commentary-daily-budget=6",
        "krikbuzz.ai.summary-daily-budget=2",
        "krikbuzz.ai.provider-cooldown-seconds=60"
})
@ActiveProfiles("test")
class AiQuotaManagerIntegrationTest {

    private static final String INTERACTIVE =
            "test-interactive-model";

    private static final String BACKGROUND =
            "test-background-model";

    @Autowired
    private AiQuotaManager quotaManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        clearTestData();
    }

    @AfterEach
    void tearDown() {
        clearTestData();
    }

    @Test
    void shouldPersistSuccessfulReservation() {

        quotaManager.reserve(MODERATION, 100);

        assertEquals(1L, countUsage(INTERACTIVE));

        Integer tokens = jdbcTemplate.queryForObject("""
                SELECT reserved_tokens
                FROM ai_request_usage
                WHERE model = ?
                """, Integer.class, INTERACTIVE);

        assertEquals(100, tokens);
    }

    @Test
    void shouldRejectRequestsExceedingRpm() {

        for (int i = 0; i < 5; i++) {
            quotaManager.reserve(MODERATION, 100);
        }

        AiUnavailableException exception = assertThrows(
                AiUnavailableException.class,
                () -> quotaManager.reserve(ASK_MATCH, 100)
        );

        assertTrue(exception.getMessage()
                .contains("requests-per-minute"));

        assertEquals(5L, countUsage(INTERACTIVE));
    }

    @Test
    void shouldRecoverAfterMinuteWindowExpires() {

        for (int i = 0; i < 5; i++) {
            quotaManager.reserve(MODERATION, 100);
        }

        moveUsageOutsideMinuteWindow(INTERACTIVE);

        assertDoesNotThrow(
                () -> quotaManager.reserve(ASK_MATCH, 100)
        );

        assertEquals(6L, countUsage(INTERACTIVE));
    }

    @Test
    void shouldAllowExactTokenLimit() {

        quotaManager.reserve(MODERATION, 600);

        assertDoesNotThrow(
                () -> quotaManager.reserve(ASK_MATCH, 400)
        );

        assertEquals(2L, countUsage(INTERACTIVE));
    }

    @Test
    void shouldRejectRequestsExceedingTpm() {

        quotaManager.reserve(MODERATION, 700);

        AiUnavailableException exception = assertThrows(
                AiUnavailableException.class,
                () -> quotaManager.reserve(ASK_MATCH, 301)
        );

        assertTrue(exception.getMessage()
                .contains("tokens-per-minute"));

        assertEquals(1L, countUsage(INTERACTIVE));
    }

    @Test
    void shouldRecoverTokenCapacityAfterMinuteExpires() {

        quotaManager.reserve(MODERATION, 1000);

        moveUsageOutsideMinuteWindow(INTERACTIVE);

        assertDoesNotThrow(
                () -> quotaManager.reserve(ASK_MATCH, 1000)
        );
    }

    @Test
    void shouldRejectRequestsExceedingDailyLimit() {

        for (int i = 0; i < 5; i++) {
            quotaManager.reserve(MODERATION, 100);
        }

        moveUsageOutsideMinuteWindow(INTERACTIVE);

        for (int i = 0; i < 3; i++) {
            quotaManager.reserve(ASK_MATCH, 100);
        }

        AiUnavailableException exception = assertThrows(
                AiUnavailableException.class,
                () -> quotaManager.reserve(MODERATION, 100)
        );

        assertTrue(exception.getMessage()
                .contains("daily request limit"));

        assertEquals(8L, countUsage(INTERACTIVE));
    }

    @Test
    void shouldResetDailyQuotaOnNewQuotaDay() {

        for (int i = 0; i < 5; i++) {
            quotaManager.reserve(MODERATION, 100);
        }

        jdbcTemplate.update("""
                UPDATE ai_request_usage
                SET created_at =
                    clock_timestamp() - INTERVAL '2 days'
                WHERE model = ?
                """, INTERACTIVE);

        assertDoesNotThrow(
                () -> quotaManager.reserve(MODERATION, 100)
        );

        assertEquals(6L, countUsage(INTERACTIVE));
    }

    @Test
    void shouldEnforceModerationTaskBudget() {

        for (int i = 0; i < 5; i++) {
            quotaManager.reserve(MODERATION, 100);
        }

        moveUsageOutsideMinuteWindow(INTERACTIVE);

        AiUnavailableException exception = assertThrows(
                AiUnavailableException.class,
                () -> quotaManager.reserve(MODERATION, 100)
        );

        assertTrue(exception.getMessage()
                .contains("task daily budget"));

        assertDoesNotThrow(
                () -> quotaManager.reserve(ASK_MATCH, 100)
        );
    }

    @Test
    void shouldEnforceAskMatchTaskBudget() {

        for (int i = 0; i < 3; i++) {
            quotaManager.reserve(ASK_MATCH, 100);
        }

        AiUnavailableException exception = assertThrows(
                AiUnavailableException.class,
                () -> quotaManager.reserve(ASK_MATCH, 100)
        );

        assertTrue(exception.getMessage()
                .contains("task daily budget"));
    }

    @Test
    void shouldEnforceCommentaryTaskBudget() {

        for (int i = 0; i < 5; i++) {
            quotaManager.reserve(COMMENTARY, 100);
        }

        moveUsageOutsideMinuteWindow(BACKGROUND);

        quotaManager.reserve(COMMENTARY, 100);

        AiUnavailableException exception = assertThrows(
                AiUnavailableException.class,
                () -> quotaManager.reserve(COMMENTARY, 100)
        );

        assertTrue(exception.getMessage()
                .contains("task daily budget"));

        assertDoesNotThrow(
                () -> quotaManager.reserve(INNINGS_SUMMARY, 100)
        );
    }

    @Test
    void shouldEnforceSummaryTaskBudget() {

        quotaManager.reserve(INNINGS_SUMMARY, 100);
        quotaManager.reserve(INNINGS_SUMMARY, 100);

        assertThrows(
                AiUnavailableException.class,
                () -> quotaManager.reserve(INNINGS_SUMMARY, 100)
        );
    }

    @Test
    void shouldIsolateInteractiveAndBackgroundModels() {

        for (int i = 0; i < 5; i++) {
            quotaManager.reserve(COMMENTARY, 100);
        }

        assertThrows(
                AiUnavailableException.class,
                () -> quotaManager.reserve(COMMENTARY, 100)
        );

        assertDoesNotThrow(
                () -> quotaManager.reserve(MODERATION, 100)
        );

        assertEquals(5L, countUsage(BACKGROUND));
        assertEquals(1L, countUsage(INTERACTIVE));
    }

    @Test
    void shouldRejectRequestsDuringCooldown() {

        quotaManager.activateCooldown(MODERATION);

        AiUnavailableException exception = assertThrows(
                AiUnavailableException.class,
                () -> quotaManager.reserve(MODERATION, 100)
        );

        assertTrue(exception.getMessage()
                .contains("cooling down"));

        assertEquals(0L, countUsage(INTERACTIVE));
    }

    @Test
    void shouldRecoverAfterCooldownExpires() {

        quotaManager.activateCooldown(MODERATION);

        jdbcTemplate.update("""
                UPDATE ai_provider_state
                SET cooldown_until =
                    clock_timestamp() - INTERVAL '1 second'
                WHERE model = ?
                """, INTERACTIVE);

        assertDoesNotThrow(
                () -> quotaManager.reserve(MODERATION, 100)
        );
    }

    @Test
    void shouldIsolateModelCooldowns() {

        quotaManager.activateCooldown(COMMENTARY);

        assertThrows(
                AiUnavailableException.class,
                () -> quotaManager.reserve(COMMENTARY, 100)
        );

        assertDoesNotThrow(
                () -> quotaManager.reserve(MODERATION, 100)
        );
    }

    @Test
    void shouldRejectInvalidTokenReservation() {

        assertThrows(
                IllegalArgumentException.class,
                () -> quotaManager.reserve(MODERATION, 0)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> quotaManager.reserve(MODERATION, -100)
        );

        assertEquals(0L, countUsage(INTERACTIVE));
    }

    @Test
    void shouldPreventConcurrentRequestsExceedingQuota()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(10);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<Boolean>> results =
                new ArrayList<>();

        try {

            for (int i = 0; i < 20; i++) {

                results.add(executor.submit(() -> {

                    start.await();

                    try {

                        quotaManager.reserve(
                                MODERATION,
                                100
                        );

                        return true;

                    } catch (AiUnavailableException exception) {

                        return false;
                    }
                }));
            }

            start.countDown();

            int accepted = 0;

            for (Future<Boolean> result : results) {

                if (result.get(20, TimeUnit.SECONDS)) {
                    accepted++;
                }
            }

            assertEquals(5, accepted);
            assertEquals(5L, countUsage(INTERACTIVE));

        } finally {

            executor.shutdownNow();
            executor.awaitTermination(
                    20,
                    TimeUnit.SECONDS
            );
        }
    }

    @Test
    void shouldPreserveReservationAfterOuterTransactionRollback() {

        transactionTemplate.executeWithoutResult(status -> {

            quotaManager.reserve(MODERATION, 100);

            status.setRollbackOnly();
        });

        assertEquals(1L, countUsage(INTERACTIVE));
    }

    private long countUsage(String model) {

        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM ai_request_usage
                WHERE model = ?
                """, Long.class, model);

        return count == null ? 0L : count;
    }

    private void moveUsageOutsideMinuteWindow(
            String model
    ) {

        jdbcTemplate.update("""
                UPDATE ai_request_usage
                SET created_at =
                    clock_timestamp() - INTERVAL '61 seconds'
                WHERE model = ?
                """, model);
    }

    private void clearTestData() {

        jdbcTemplate.update("""
                DELETE FROM ai_request_usage
                WHERE model IN (?, ?)
                """, INTERACTIVE, BACKGROUND);

        jdbcTemplate.update("""
                DELETE FROM ai_provider_state
                WHERE model IN (?, ?)
                """, INTERACTIVE, BACKGROUND);
    }
}
