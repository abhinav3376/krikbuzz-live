
package com.krikbuzz.live.ask.service;

import com.krikbuzz.live.ask.dto.AskIntent;
import com.krikbuzz.live.ask.dto.ClassifiedQuestion;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class PlayerQuestionClassifier {

    private record QuestionPattern(
            Pattern pattern,
            AskIntent intent
    ) {
    }

    private static final List<QuestionPattern> PATTERNS = List.of(

            new QuestionPattern(
                    Pattern.compile(
                            "^how many runs (?:has|did) (.+?) (?:scored|score)$"
                    ),
                    AskIntent.PLAYER_RUNS
            ),

            new QuestionPattern(
                    Pattern.compile(
                            "^how many runs (?:has|did) (.+?) (?:made|make)$"
                    ),
                    AskIntent.PLAYER_RUNS
            ),

            new QuestionPattern(
                    Pattern.compile(
                            "^(.+?)(?:'s)? (?:total )?runs$"
                    ),
                    AskIntent.PLAYER_RUNS
            ),

            new QuestionPattern(
                    Pattern.compile(
                            "^how many wickets (?:has|did) (.+?) (?:taken|take)$"
                    ),
                    AskIntent.PLAYER_WICKETS
            ),

            new QuestionPattern(
                    Pattern.compile(
                            "^(.+?)(?:'s)? (?:total )?wickets$"
                    ),
                    AskIntent.PLAYER_WICKETS
            ),

            new QuestionPattern(
                    Pattern.compile(
                            "^(.+?)(?:'s)? batting (?:stats|statistics)$"
                    ),
                    AskIntent.PLAYER_BATTING_STATS
            ),

            new QuestionPattern(
                    Pattern.compile(
                            "^(.+?)(?:'s)? bowling (?:stats|statistics)$"
                    ),
                    AskIntent.PLAYER_BOWLING_STATS
            ),

            new QuestionPattern(
                    Pattern.compile(
                            "^(?:show|give me) batting (?:stats|statistics) (?:for|of) (.+)$"
                    ),
                    AskIntent.PLAYER_BATTING_STATS
            ),

            new QuestionPattern(
                    Pattern.compile(
                            "^(?:show|give me) bowling (?:stats|statistics) (?:for|of) (.+)$"
                    ),
                    AskIntent.PLAYER_BOWLING_STATS
            )
    );

    public Optional<ClassifiedQuestion> classify(
            String question,
            List<String> playerNames
    ) {

        if (question == null
                || question.isBlank()
                || playerNames == null
                || playerNames.isEmpty()) {

            return Optional.empty();
        }

        String normalizedQuestion = normalize(question)
                .replaceAll("[?!.]+$", "")
                .strip();

        for (QuestionPattern questionPattern : PATTERNS) {

            Matcher matcher = questionPattern.pattern()
                    .matcher(normalizedQuestion);

            if (!matcher.matches()) {
                continue;
            }

            String requestedName = matcher.group(1).strip();

            Optional<String> resolvedPlayer = resolvePlayer(
                    requestedName,
                    playerNames
            );

            if (resolvedPlayer.isEmpty()) {
                return Optional.of(
                        ClassifiedQuestion.unsupported()
                );
            }

            return Optional.of(
                    ClassifiedQuestion.forPlayer(
                            questionPattern.intent(),
                            resolvedPlayer.get()
                    )
            );
        }

        return Optional.empty();
    }

    private Optional<String> resolvePlayer(
            String requestedName,
            List<String> playerNames
    ) {

        if (requestedName.isBlank()) {
            return Optional.empty();
        }

        List<String> exactMatches = playerNames.stream()
                .filter(name -> name != null)
                .filter(name ->
                        normalize(name).equals(requestedName)
                )
                .distinct()
                .toList();

        if (exactMatches.size() == 1) {
            return Optional.of(exactMatches.getFirst());
        }

        if (exactMatches.size() > 1) {
            return Optional.empty();
        }

        List<String> partialMatches = playerNames.stream()
                .filter(name -> name != null)
                .filter(name -> {

                    String normalizedName = normalize(name);

                    return (" " + normalizedName + " ")
                            .contains(" " + requestedName + " ");
                })
                .distinct()
                .toList();

        if (partialMatches.size() != 1) {
            return Optional.empty();
        }

        return Optional.of(partialMatches.getFirst());
    }

    private String normalize(String value) {

        return value
                .toLowerCase(Locale.ROOT)
                .replace('\u2019', '\'')
                .strip()
                .replaceAll("\\s+", " ");
    }
}
