package com.krikbuzz.live.notification.service;

import com.krikbuzz.live.notification.config.PushProperties;
import com.krikbuzz.live.notification.config.PushRuntime;
import com.krikbuzz.live.notification.dto.StoredPushSubscription;
import com.krikbuzz.live.notification.repository.PushSubscriptionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import nl.martijndwars.webpush.Encoding;
import nl.martijndwars.webpush.Notification;

import org.apache.http.Header;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.util.EntityUtils;

import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebPushDeliveryService {

    private final PushRuntime runtime;

    private final PushProperties properties;

    private final PushSubscriptionValidator validator;

    private final PushSubscriptionRepository repository;

    static boolean isAllowedPreparedEndpoint(
            URI original,
            URI prepared
    ) {

        if (original.equals(prepared)) {
            return true;
        }

        if (!"https".equalsIgnoreCase(original.getScheme())
                || !"fcm.googleapis.com".equalsIgnoreCase(original.getHost())
                || original.getRawUserInfo() != null
                || original.getRawFragment() != null
                || (original.getPort() != -1 && original.getPort() != 443)) {

            return false;
        }

        String originalPath = original.getRawPath();

        if (originalPath == null
                || !originalPath.startsWith("/fcm/send/")
                || originalPath.length() <= "/fcm/send/".length()) {

            return false;
        }

        String expectedPath = "/wp/"
                + originalPath.substring("/fcm/send/".length());

        String expectedEndpoint = "https://"
                + original.getRawAuthority()
                + expectedPath;

        if (original.getRawQuery() != null) {

            expectedEndpoint += "?" + original.getRawQuery();
        }

        return URI.create(expectedEndpoint).equals(prepared);
    }

    public boolean deliver(
            StoredPushSubscription subscription,
            String payload
    ) {

        if (!runtime.isReady()) {
            log.warn("Push skipped: runtime unavailable");
            return false;
        }

        try {

            validator.validateEndpoint(subscription.endpoint());

            URI original = URI.create(subscription.endpoint());

            byte[] payloadBytes = payload.getBytes(
                    StandardCharsets.UTF_8
            );

            if (payloadBytes.length > 2048) {

                log.warn(
                        "Push skipped: payload too large, bytes={}",
                        payloadBytes.length
                );

                return false;
            }

            Notification notification = new Notification(
                    subscription.endpoint(),
                    subscription.p256dh(),
                    subscription.authSecret(),
                    payloadBytes,
                    properties.getTtlSeconds()
            );

            HttpPost prepared;

            synchronized (runtime.getPushService()) {

                prepared = runtime.getPushService()
                        .preparePost(
                                notification,
                                Encoding.AES128GCM
                        );
            }

            URI endpoint = prepared.getURI();

            validator.validateEndpoint(endpoint.toString());

            if (!isAllowedPreparedEndpoint(original, endpoint)) {

                log.warn(
                        "Push skipped: unexpected endpoint transformation, subscription={}",
                        subscription.id()
                );

                return false;
            }

            byte[] encryptedPayload = EntityUtils.toByteArray(
                    prepared.getEntity()
            );

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(endpoint)
                    .timeout(Duration.ofSeconds(8))
                    .POST(
                            HttpRequest.BodyPublishers.ofByteArray(
                                    encryptedPayload
                            )
                    );

            for (Header header : prepared.getAllHeaders()) {

                String name = header.getName();

                if (name.equalsIgnoreCase("Authorization")
                        || name.equalsIgnoreCase("Content-Encoding")
                        || name.equalsIgnoreCase("Content-Type")
                        || name.equalsIgnoreCase("TTL")
                        || name.equalsIgnoreCase("Urgency")
                        || name.equalsIgnoreCase("Topic")
                        || name.equalsIgnoreCase("Crypto-Key")
                        || name.equalsIgnoreCase("Encryption")) {

                    builder.header(name, header.getValue());
                }
            }

            if (!prepared.containsHeader("Content-Type")) {

                builder.header(
                        "Content-Type",
                        "application/octet-stream"
                );
            }

            HttpResponse<Void> response = runtime.getHttpClient()
                    .send(
                            builder.build(),
                            HttpResponse.BodyHandlers.discarding()
                    );

            int status = response.statusCode();

            if (status >= 200 && status < 300) {

                log.debug(
                        "Push delivery accepted: subscription={}, status={}",
                        subscription.id(),
                        status
                );

                return true;
            }

            if (status == 404 || status == 410) {

                repository.deleteExpired(subscription);

                log.info(
                        "Removed expired push subscription: {}, status={}",
                        subscription.id(),
                        status
                );

                return false;
            }

            log.warn(
                    "Push delivery rejected: subscription={}, status={}",
                    subscription.id(),
                    status
            );

            return false;

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            return false;

        } catch (Exception exception) {

            log.warn(
                    "Push delivery failed: subscription={}, reason={}",
                    subscription.id(),
                    exception.getClass().getSimpleName()
            );

            return false;
        }
    }
}
