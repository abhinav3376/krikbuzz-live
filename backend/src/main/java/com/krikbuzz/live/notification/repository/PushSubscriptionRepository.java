package com.krikbuzz.live.notification.repository;

import com.krikbuzz.live.notification.dto.StoredPushSubscription;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class PushSubscriptionRepository {

    private final JdbcTemplate jdbcTemplate;

    public boolean lockUser(Long userId) {

        return !jdbcTemplate.query(
                """
                SELECT id
                FROM users
                WHERE id = ?
                FOR UPDATE
                """,
                (rs, rowNum) -> rs.getLong("id"),
                userId
        ).isEmpty();
    }

    public long countByUserId(Long userId) {

        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM push_subscriptions
                WHERE user_id = ?
                """,
                Long.class,
                userId
        );

        return count == null ? 0 : count;
    }

    public Optional<StoredPushSubscription> findByMatchAndEndpoint(
            String matchId,
            String endpoint
    ) {

        return jdbcTemplate.query(
                """
                SELECT id, user_id, match_id,
                       endpoint, p256dh, auth_secret
                FROM push_subscriptions
                WHERE match_id = ?
                  AND endpoint = ?
                """,
                this::mapSubscription,
                matchId,
                endpoint
        ).stream().findFirst();
    }

    public boolean save(
            Long userId,
            String matchId,
            String endpoint,
            String p256dh,
            String authSecret
    ) {

        int affected = jdbcTemplate.update(
                """
                INSERT INTO push_subscriptions (
                    user_id,
                    match_id,
                    endpoint,
                    p256dh,
                    auth_secret
                )
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (match_id, endpoint)
                DO UPDATE SET
                    p256dh = EXCLUDED.p256dh,
                    auth_secret = EXCLUDED.auth_secret,
                    updated_at = CURRENT_TIMESTAMP
                WHERE push_subscriptions.user_id =
                      EXCLUDED.user_id
                """,
                userId,
                matchId,
                endpoint,
                p256dh,
                authSecret
        );

        return affected == 1;
    }

    public List<StoredPushSubscription> findByMatchId(
            String matchId,
            long afterId,
            int limit
    ) {

        if (limit < 1 || limit > 500) {
            throw new IllegalArgumentException(
                    "Invalid subscription batch size"
            );
        }

        return jdbcTemplate.query(
                """
                SELECT id, user_id, match_id,
                       endpoint, p256dh, auth_secret
                FROM push_subscriptions
                WHERE match_id = ?
                  AND id > ?
                ORDER BY id
                LIMIT ?
                """,
                this::mapSubscription,
                matchId,
                afterId,
                limit
        );
    }

    public boolean deleteOwned(
            Long userId,
            String matchId,
            String endpoint
    ) {

        return jdbcTemplate.update(
                """
                DELETE FROM push_subscriptions
                WHERE user_id = ?
                  AND match_id = ?
                  AND endpoint = ?
                """,
                userId,
                matchId,
                endpoint
        ) > 0;
    }

    public void deleteExpired(
            StoredPushSubscription subscription
    ) {

        jdbcTemplate.update(
                """
                DELETE FROM push_subscriptions
                WHERE id = ?
                  AND endpoint = ?
                  AND p256dh = ?
                  AND auth_secret = ?
                """,
                subscription.id(),
                subscription.endpoint(),
                subscription.p256dh(),
                subscription.authSecret()
        );
    }

    private StoredPushSubscription mapSubscription(
            java.sql.ResultSet rs,
            int rowNum
    ) throws java.sql.SQLException {

        return new StoredPushSubscription(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getString("match_id"),
                rs.getString("endpoint"),
                rs.getString("p256dh"),
                rs.getString("auth_secret")
        );
    }
}
