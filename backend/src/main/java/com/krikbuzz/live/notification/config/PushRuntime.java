package com.krikbuzz.live.notification.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Utils;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Component;

import java.net.http.HttpClient;
import java.security.Security;
import java.time.Duration;

@Slf4j
@Component
@RequiredArgsConstructor
public class PushRuntime {

    private final PushProperties properties;

    private volatile PushService pushService;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @PostConstruct
    public void initialize() {

        if (!properties.isEnabled()) {
            log.info("Web Push notifications are disabled");
            return;
        }

        try {

            if (Security.getProvider("BC") == null) {
                Security.addProvider(new BouncyCastleProvider());
            }

            String publicKey = properties.getPublicKey();
            String privateKey = properties.getPrivateKey();
            String subject = properties.getSubject();

            if (publicKey == null || publicKey.isBlank()
                    || privateKey == null || privateKey.isBlank()
                    || subject == null || subject.isBlank()) {

                throw new IllegalArgumentException(
                        "Missing VAPID configuration"
                );
            }

            if (!subject.startsWith("mailto:")
                    && !subject.startsWith("https://")) {

                throw new IllegalArgumentException(
                        "Invalid VAPID subject"
                );
            }

            if (properties.getTtlSeconds() < 1
                    || properties.getTtlSeconds() > 300) {

                throw new IllegalArgumentException(
                        "Invalid notification TTL"
                );
            }

            PushService candidate = new PushService(
                    publicKey,
                    privateKey,
                    subject
            );

            if (!Utils.verifyKeyPair(
                    candidate.getPrivateKey(),
                    candidate.getPublicKey()
            )) {

                throw new IllegalArgumentException(
                        "Invalid VAPID key pair"
                );
            }

            pushService = candidate;

            log.info("Web Push notifications initialized");

        } catch (Exception exception) {

            pushService = null;

            log.error(
                    "Web Push initialization failed: {}",
                    exception.getClass().getSimpleName()
            );
        }
    }

    public boolean isReady() {
        return pushService != null;
    }

    public PushService getPushService() {

        if (!isReady()) {
            throw new IllegalStateException(
                    "Web Push is unavailable"
            );
        }

        return pushService;
    }

    public HttpClient getHttpClient() {
        return httpClient;
    }
}
