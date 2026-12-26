package com.krikbuzz.live.summary.dto;

import java.util.Objects;

public record InningsHighlightCandidate(
        String id,
        String text
) {

    public InningsHighlightCandidate {

        Objects.requireNonNull(id);
        Objects.requireNonNull(text);

        if (id.isBlank()
                || text.isBlank()
                || text.length() > 500) {

            throw new IllegalArgumentException(
                    "Invalid innings highlight candidate"
            );
        }
    }
}