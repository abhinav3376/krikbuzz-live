
package com.krikbuzz.live.ai.quota;

public enum AiTaskType {

    MODERATION,
    ASK_MATCH,
    COMMENTARY,
    INNINGS_SUMMARY;

    public boolean isInteractive() {
        return this == MODERATION
                || this == ASK_MATCH;
    }
}
