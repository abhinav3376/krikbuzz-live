
package com.krikbuzz.live.commentary.dto;

public enum AiCommentaryStyle {

    NEUTRAL("Match update: "),
    EXCITED("What a moment! "),
    ANALYTICAL("Delivery update: "),
    CONCISE("");

    private final String prefix;

    AiCommentaryStyle(String prefix) {

        this.prefix = prefix;
    }

    public String apply(String factualCommentary) {

        return prefix + factualCommentary;
    }
}
