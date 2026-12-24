
package com.krikbuzz.live.ai.quota;

import com.krikbuzz.live.ai.config.AiProperties;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AiQuotaManager {

    private static final ZoneId QUOTA_ZONE =
            ZoneId.of("America/Los_Angeles");

    private final JdbcTemplate jdbcTemplate;
    private final AiProperties properties;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reserve(
            AiTaskType taskType,
            int reservedTokens
    ) {

        Objects.requireNonNull(taskType);

        if (!properties.isEnabled()) {
            throw new AiUnavailableException(
                    "AI functionality is disabled"
            );
        }

        if (reservedTokens < 1) {
            throw new IllegalArgumentException(
                    "Reserved tokens must be positive"
            );
        }

        String model = properties.getModelFor(taskType);

        jdbcTemplate.update("""
                INSERT INTO ai_provider_state (model)
                VALUES (?)
                ON CONFLICT (model) DO NOTHING
                """, model);

        Timestamp cooldownUntil = jdbcTemplate.queryForObject("""
                SELECT cooldown_until
                FROM ai_provider_state
                WHERE model = ?
                FOR UPDATE
                """, Timestamp.class, model);

        Instant now = getDatabaseTime();

        if (cooldownUntil != null
                && cooldownUntil.toInstant().isAfter(now)) {

            throw new AiUnavailableException(
                    "AI provider is temporarily cooling down"
            );
        }

        Instant minuteStart =
                now.minus(60, ChronoUnit.SECONDS);

        Instant dayStart = now.atZone(QUOTA_ZONE)
                .toLocalDate()
                .atStartOfDay(QUOTA_ZONE)
                .toInstant();

        Long minuteRequests = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM ai_request_usage
                WHERE model = ?
                  AND created_at > ?
                """,
                Long.class,
                model,
                Timestamp.from(minuteStart)
        );

        if (valueOrZero(minuteRequests)
                >= properties.getRequestsPerMinuteFor(taskType)) {

            throw new AiUnavailableException(
                    "AI requests-per-minute limit reached"
            );
        }

        Long minuteTokens = jdbcTemplate.queryForObject("""
                SELECT COALESCE(SUM(reserved_tokens), 0)
                FROM ai_request_usage
                WHERE model = ?
                  AND created_at > ?
                """,
                Long.class,
                model,
                Timestamp.from(minuteStart)
        );

        if (valueOrZero(minuteTokens) + reservedTokens
                > properties.getTokensPerMinuteFor(taskType)) {

            throw new AiUnavailableException(
                    "AI tokens-per-minute limit reached"
            );
        }

        Long dailyRequests = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM ai_request_usage
                WHERE model = ?
                  AND created_at >= ?
                """,
                Long.class,
                model,
                Timestamp.from(dayStart)
        );

        if (valueOrZero(dailyRequests)
                >= properties.getRequestsPerDayFor(taskType)) {

            throw new AiUnavailableException(
                    "AI daily request limit reached"
            );
        }

        Long taskRequests = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM ai_request_usage
                WHERE task_type = ?
                  AND created_at >= ?
                """,
                Long.class,
                taskType.name(),
                Timestamp.from(dayStart)
        );

        if (valueOrZero(taskRequests)
                >= properties.getDailyBudgetFor(taskType)) {

            throw new AiUnavailableException(
                    "AI task daily budget exhausted"
            );
        }

        jdbcTemplate.update("""
                INSERT INTO ai_request_usage (
                    model,
                    task_type,
                    reserved_tokens,
                    created_at
                )
                VALUES (?, ?, ?, ?)
                """,
                model,
                taskType.name(),
                reservedTokens,
                Timestamp.from(now)
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void activateCooldown(AiTaskType taskType) {

        Objects.requireNonNull(taskType);

        String model = properties.getModelFor(taskType);

        jdbcTemplate.update("""
                INSERT INTO ai_provider_state (
                    model,
                    cooldown_until
                )
                VALUES (
                    ?,
                    clock_timestamp()
                        + (? * INTERVAL '1 second')
                )
                ON CONFLICT (model)
                DO UPDATE SET cooldown_until = GREATEST(
                    ai_provider_state.cooldown_until,
                    EXCLUDED.cooldown_until
                )
                """,
                model,
                properties.getProviderCooldownSeconds()
        );
    }

    private Instant getDatabaseTime() {

        Timestamp timestamp = jdbcTemplate.queryForObject(
                "SELECT clock_timestamp()",
                Timestamp.class
        );

        return Objects.requireNonNull(timestamp)
                .toInstant();
    }

    private long valueOrZero(Long value) {
        return value == null ? 0L : value;
    }
}
