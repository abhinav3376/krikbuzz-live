package com.krikbuzz.live.ask.service;

import com.krikbuzz.live.ask.dto.AskIntent;
import com.krikbuzz.live.ask.dto.ClassifiedQuestion;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Component
public class RuleBasedQuestionClassifier {

    private static final Map<String, AskIntent> QUESTIONS =
            Map.ofEntries(

                    Map.entry("score", AskIntent.CURRENT_SCORE),
                    Map.entry("current score", AskIntent.CURRENT_SCORE),
                    Map.entry("live score", AskIntent.CURRENT_SCORE),
                    Map.entry("what is the score", AskIntent.CURRENT_SCORE),
                    Map.entry("what is the current score", AskIntent.CURRENT_SCORE),
                    Map.entry("what is the live score", AskIntent.CURRENT_SCORE),

                    Map.entry("run rate", AskIntent.CURRENT_RUN_RATE),
                    Map.entry("current run rate", AskIntent.CURRENT_RUN_RATE),
                    Map.entry("what is the run rate", AskIntent.CURRENT_RUN_RATE),
                    Map.entry("what is the current run rate", AskIntent.CURRENT_RUN_RATE),

                    Map.entry("wickets", AskIntent.CURRENT_WICKETS),
                    Map.entry("how many wickets", AskIntent.CURRENT_WICKETS),
                    Map.entry("how many wickets have fallen", AskIntent.CURRENT_WICKETS),

                    Map.entry("current overs", AskIntent.CURRENT_OVERS),
                    Map.entry("how many overs", AskIntent.CURRENT_OVERS),
                    Map.entry("how many overs have been bowled", AskIntent.CURRENT_OVERS),

                    Map.entry("who is batting", AskIntent.CURRENT_BATTERS),
                    Map.entry("current batters", AskIntent.CURRENT_BATTERS),
                    Map.entry("who are the current batters", AskIntent.CURRENT_BATTERS),

                    Map.entry("who is bowling", AskIntent.CURRENT_BOWLER),
                    Map.entry("current bowler", AskIntent.CURRENT_BOWLER),
                    Map.entry("who is the current bowler", AskIntent.CURRENT_BOWLER),

                    Map.entry("which team is batting", AskIntent.BATTING_TEAM),
                    Map.entry("batting team", AskIntent.BATTING_TEAM),

                    Map.entry("which team is bowling", AskIntent.BOWLING_TEAM),
                    Map.entry("bowling team", AskIntent.BOWLING_TEAM),

                    Map.entry("top batter", AskIntent.TOP_BATTER),
                    Map.entry("top scorer", AskIntent.TOP_BATTER),
                    Map.entry("highest run scorer", AskIntent.TOP_BATTER),
                    Map.entry("who has scored the most runs", AskIntent.TOP_BATTER),
                    Map.entry("who scored the most runs", AskIntent.TOP_BATTER),

                    Map.entry("top bowler", AskIntent.TOP_BOWLER),
                    Map.entry("highest wicket taker", AskIntent.TOP_BOWLER),
                    Map.entry("who has taken the most wickets", AskIntent.TOP_BOWLER),
                    Map.entry("who took the most wickets", AskIntent.TOP_BOWLER),

                    Map.entry("boundaries", AskIntent.MATCH_BOUNDARIES),
                    Map.entry("total boundaries", AskIntent.MATCH_BOUNDARIES),
                    Map.entry("how many boundaries have been hit", AskIntent.MATCH_BOUNDARIES),

                    Map.entry("extras", AskIntent.MATCH_EXTRAS),
                    Map.entry("total extras", AskIntent.MATCH_EXTRAS),
                    Map.entry("how many extras", AskIntent.MATCH_EXTRAS),

                    Map.entry("last ball", AskIntent.LAST_BALL),
                    Map.entry("what happened on the last ball", AskIntent.LAST_BALL),

                    Map.entry("last over", AskIntent.LAST_OVER),
                    Map.entry("what happened in the last over", AskIntent.LAST_OVER),

                    Map.entry("target", AskIntent.TARGET),
                    Map.entry("what is the target", AskIntent.TARGET),

                    Map.entry("runs required", AskIntent.RUNS_REQUIRED),
                    Map.entry("runs needed", AskIntent.RUNS_REQUIRED),
                    Map.entry("how many runs are needed to win", AskIntent.RUNS_REQUIRED),
                    Map.entry("how many runs are required to win", AskIntent.RUNS_REQUIRED),

                    Map.entry("balls remaining", AskIntent.BALLS_REMAINING),
                    Map.entry("how many balls are left", AskIntent.BALLS_REMAINING),
                    Map.entry("how many balls are remaining", AskIntent.BALLS_REMAINING),

                    Map.entry("required run rate", AskIntent.REQUIRED_RUN_RATE),
                    Map.entry("what is the required run rate", AskIntent.REQUIRED_RUN_RATE),

                    Map.entry("innings summary", AskIntent.INNINGS_SUMMARY),
                    Map.entry("summarize the innings", AskIntent.INNINGS_SUMMARY),
                    Map.entry("give me an innings summary", AskIntent.INNINGS_SUMMARY)
            );

    public Optional<ClassifiedQuestion> classify(String question) {

        if (question == null || question.isBlank()) {
            return Optional.empty();
        }

        String normalized = normalize(question);

        AskIntent intent = QUESTIONS.get(normalized);

        if (intent == null) {
            return Optional.empty();
        }

        return Optional.of(
                ClassifiedQuestion.of(intent)
        );
    }

    private String normalize(String question) {

        return question
                .toLowerCase(Locale.ROOT)
                .strip()
                .replaceAll("[?!\\.]+$", "")
                .replaceAll("\\s+", " ")
                .strip();
    }
}