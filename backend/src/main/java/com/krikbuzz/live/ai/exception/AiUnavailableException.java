package com.krikbuzz.live.ai.exception;

public class AiUnavailableException extends RuntimeException {

    private final Integer providerStatus;

    public AiUnavailableException(String message) {
        super(message);
        this.providerStatus = null;
    }

    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
        this.providerStatus = null;
    }

    public AiUnavailableException(String message, int providerStatus) {
        super(message);
        this.providerStatus = providerStatus;
    }

    public Integer getProviderStatus() {
        return providerStatus;
    }
}