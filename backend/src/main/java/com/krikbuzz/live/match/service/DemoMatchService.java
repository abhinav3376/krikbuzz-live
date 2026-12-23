package com.krikbuzz.live.match.service;

import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class DemoMatchService {

    private static final String MATCH_ID = "demo";

    private final MatchRepository matchRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final PlayerRepository playerRepository;
    private final InningsRepository inningsRepository;
    private final OverRepository overRepository;

    @Transactional
    public void initialize() {

        if (matchRepository.existsById(MATCH_ID)) {
            log.info("Demo match already exists. Preserving existing data.");
            return;
        }

        Match match = new Match(MATCH_ID, "India", "Australia", 20);
        match.start();
        matchRepository.saveAndFlush(match);

        createPlayers();

        MatchCycle cycle = matchCycleRepository.saveAndFlush(
                new MatchCycle(MATCH_ID, 1)
        );

        Innings firstInnings = new Innings(cycle.getId(), 1, 'A');
        firstInnings.start();

        inningsRepository.saveAndFlush(firstInnings);

        Innings secondInnings = new Innings(cycle.getId(), 2, 'B');
        inningsRepository.saveAndFlush(secondInnings);

        overRepository.saveAndFlush(
                new Over(firstInnings.getId(), 1)
        );

        log.info("Demo match initialized successfully.");
    }

    private void createPlayers() {

        List<Player> players = List.of(
                new Player(MATCH_ID, "Rohit Sharma", 'A', PlayerRole.BATTER),
                new Player(MATCH_ID, "Shubman Gill", 'A', PlayerRole.BATTER),
                new Player(MATCH_ID, "Virat Kohli", 'A', PlayerRole.BATTER),
                new Player(MATCH_ID, "Suryakumar Yadav", 'A', PlayerRole.BATTER),
                new Player(MATCH_ID, "Rishabh Pant", 'A', PlayerRole.WICKET_KEEPER),
                new Player(MATCH_ID, "Hardik Pandya", 'A', PlayerRole.ALL_ROUNDER),
                new Player(MATCH_ID, "Ravindra Jadeja", 'A', PlayerRole.ALL_ROUNDER),
                new Player(MATCH_ID, "Axar Patel", 'A', PlayerRole.ALL_ROUNDER),
                new Player(MATCH_ID, "Jasprit Bumrah", 'A', PlayerRole.BOWLER),
                new Player(MATCH_ID, "Mohammed Siraj", 'A', PlayerRole.BOWLER),
                new Player(MATCH_ID, "Kuldeep Yadav", 'A', PlayerRole.BOWLER),

                new Player(MATCH_ID, "Travis Head", 'B', PlayerRole.BATTER),
                new Player(MATCH_ID, "David Warner", 'B', PlayerRole.BATTER),
                new Player(MATCH_ID, "Mitchell Marsh", 'B', PlayerRole.ALL_ROUNDER),
                new Player(MATCH_ID, "Steve Smith", 'B', PlayerRole.BATTER),
                new Player(MATCH_ID, "Glenn Maxwell", 'B', PlayerRole.ALL_ROUNDER),
                new Player(MATCH_ID, "Marcus Stoinis", 'B', PlayerRole.ALL_ROUNDER),
                new Player(MATCH_ID, "Matthew Wade", 'B', PlayerRole.WICKET_KEEPER),
                new Player(MATCH_ID, "Pat Cummins", 'B', PlayerRole.BOWLER),
                new Player(MATCH_ID, "Mitchell Starc", 'B', PlayerRole.BOWLER),
                new Player(MATCH_ID, "Josh Hazlewood", 'B', PlayerRole.BOWLER),
                new Player(MATCH_ID, "Adam Zampa", 'B', PlayerRole.BOWLER)
        );

        playerRepository.saveAllAndFlush(players);
    }
}