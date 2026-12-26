package com.krikbuzz.live.notification.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "krikbuzz.push")
public class PushProperties {

    private boolean enabled = false;

    private String publicKey = "";

    private String privateKey = "";

    private String subject = "";

    private int ttlSeconds = 60;

    private int maxSubscriptionsPerUser = 5;
}
