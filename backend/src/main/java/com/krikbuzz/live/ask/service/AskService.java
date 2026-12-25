package com.krikbuzz.live.ask.service;

import com.krikbuzz.live.ai.exception.AiUnavailableException;

import com.krikbuzz.live.ask.dto.AskRequest;
import com.krikbuzz.live.ask.dto.AskResponse;
import com.krikbuzz.live.ask.dto.ClassifiedQuestion;

import com.krikbuzz.live.ask.repository.AskStatisticsRepository;

import com.krikbuzz.live.match.repository.MatchRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AskService {

    private final MatchRepository matchRepository;

    private final AskStatisticsRepository statisticsRepository;

    private final AskRateLimiter rateLimiter;

    private final QuestionClassificationService classificationService;

    private final GroundedAnswerService groundedAnswerService;

    public AskResponse ask(
            String matchId,
            Long userId,
            AskRequest request
    ) {

        if (request == null
                || request.question() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Question is required"
            );
        }

        String question = request.question().strip();

        if (question.isBlank() || question.length() > 300) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Question must contain between 1 and 300 characters"
            );
        }

        if (!matchRepository.existsById(matchId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Match not found"
            );
        }

        if (!rateLimiter.tryAcquire(userId)) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many questions. Please try again later."
            );
        }

        List<String> playerNames =
                statisticsRepository.findPlayerNames(matchId);

        ClassifiedQuestion classifiedQuestion;

        try {

            classifiedQuestion =
                    classificationService.classify(
                            question,
                            playerNames
                    );

        } catch (AiUnavailableException exception) {

            log.debug(
                    "Ask Match AI classification unavailable: matchId={}",
                    matchId
            );

            return new AskResponse(
                    "AI question interpretation is temporarily "
                            + "unavailable. You can still ask common "
                            + "questions such as: current score, "
                            + "run rate, top scorer, top bowler, "
                            + "last ball, target or innings summary."
            );
        }

        String answer = groundedAnswerService.answer(
                matchId,
                classifiedQuestion
        );

        return new AskResponse(answer);
    }
}