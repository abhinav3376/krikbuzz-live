package com.krikbuzz.live.ask.dto;

import java.util.Objects;

public record ClassifiedQuestion(
        AskIntent intent,
        String playerName
) {

    public ClassifiedQuestion {

        Objects.requireNonNull(intent);

        if (playerName != null) {

            playerName = playerName.strip();

            if (playerName.isEmpty()) {
                playerName = null;
            }
        }
    }

    public static ClassifiedQuestion of(AskIntent intent) {

        return new ClassifiedQuestion(intent, null);
    }

    public static ClassifiedQuestion forPlayer(
            AskIntent intent,
            String playerName
    ) {

        return new ClassifiedQuestion(intent, playerName);
    }

    public static ClassifiedQuestion unsupported() {

        return of(AskIntent.UNSUPPORTED);
    }
}