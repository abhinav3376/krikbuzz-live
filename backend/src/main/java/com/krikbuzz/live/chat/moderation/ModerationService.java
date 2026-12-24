package com.krikbuzz.live.chat.moderation;

public interface ModerationService {

    ModerationDecision moderate(String text);
}