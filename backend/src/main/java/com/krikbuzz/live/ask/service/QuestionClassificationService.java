
package com.krikbuzz.live.ask.service;

import com.krikbuzz.live.ask.dto.ClassifiedQuestion;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class QuestionClassificationService {

    private final RuleBasedQuestionClassifier ruleBasedClassifier;

    private final PlayerQuestionClassifier playerQuestionClassifier;

    private final AiQuestionClassifier aiClassifier;

    public ClassifiedQuestion classify(
            String question,
            List<String> playerNames
    ) {

        Optional<ClassifiedQuestion> ruleBasedResult =
                ruleBasedClassifier.classify(question);

        if (ruleBasedResult.isPresent()) {

            return ruleBasedResult.get();
        }

        Optional<ClassifiedQuestion> playerResult =
                playerQuestionClassifier.classify(
                        question,
                        playerNames
                );

        if (playerResult.isPresent()) {

            return playerResult.get();
        }

        return aiClassifier.classify(
                question,
                playerNames
        );
    }
}
