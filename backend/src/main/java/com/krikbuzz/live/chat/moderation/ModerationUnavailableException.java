package com.krikbuzz.live.chat.moderation;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class ModerationUnavailableException
        extends RuntimeException {

    public ModerationUnavailableException() {
        super("Chat moderation is temporarily unavailable");
    }

    public ModerationUnavailableException(Throwable cause) {
        super(
                "Chat moderation is temporarily unavailable",
                cause
        );
    }
}