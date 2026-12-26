package com.krikbuzz.live.notification.service;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class WebPushDeliveryServiceTest {

    private boolean allowed(String original, String prepared) {

        return WebPushDeliveryService.isAllowedPreparedEndpoint(
                URI.create(original),
                URI.create(prepared)
        );
    }

    @Test
    void allowsUnchangedEndpoint() {

        assertTrue(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token",
                "https://fcm.googleapis.com/fcm/send/test-token"
        ));
    }

    @Test
    void allowsExpectedFcmTransformation() {

        assertTrue(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token",
                "https://fcm.googleapis.com/wp/test-token"
        ));
    }

    @Test
    void allowsUnchangedMozillaEndpoint() {

        assertTrue(allowed(
                "https://updates.push.services.mozilla.com/wpush/v2/test-token",
                "https://updates.push.services.mozilla.com/wpush/v2/test-token"
        ));
    }

    @Test
    void rejectsDifferentSubscriptionToken() {

        assertFalse(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token",
                "https://fcm.googleapis.com/wp/another-token"
        ));
    }

    @Test
    void rejectsDifferentHostname() {

        assertFalse(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token",
                "https://example.com/wp/test-token"
        ));
    }

    @Test
    void rejectsHttpDowngrade() {

        assertFalse(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token",
                "http://fcm.googleapis.com/wp/test-token"
        ));
    }

    @Test
    void rejectsUnexpectedPathTransformation() {

        assertFalse(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token",
                "https://fcm.googleapis.com/other/test-token"
        ));
    }

    @Test
    void rejectsUnexpectedPort() {

        assertFalse(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token",
                "https://fcm.googleapis.com:8443/wp/test-token"
        ));
    }

    @Test
    void rejectsInjectedQuery() {

        assertFalse(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token",
                "https://fcm.googleapis.com/wp/test-token?redirect=evil"
        ));
    }

    @Test
    void preservesOriginalQuery() {

        assertTrue(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token?a=1",
                "https://fcm.googleapis.com/wp/test-token?a=1"
        ));
    }

    @Test
    void rejectsInjectedUserInfo() {

        assertFalse(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token",
                "https://user@fcm.googleapis.com/wp/test-token"
        ));
    }

    @Test
    void rejectsInjectedFragment() {

        assertFalse(allowed(
                "https://fcm.googleapis.com/fcm/send/test-token",
                "https://fcm.googleapis.com/wp/test-token#fragment"
        ));
    }
}
