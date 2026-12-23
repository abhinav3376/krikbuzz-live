
CREATE TABLE users (
                       id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                       name VARCHAR(100) NOT NULL,
                       email VARCHAR(255) NOT NULL UNIQUE,
                       password_hash VARCHAR(255) NOT NULL,
                       role VARCHAR(10) NOT NULL DEFAULT 'FAN',
                       created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                       CHECK (role IN ('FAN', 'ADMIN')),
                       CHECK (email = LOWER(email))
);

CREATE TABLE matches (
                         id VARCHAR(64) PRIMARY KEY,
                         team_a VARCHAR(100) NOT NULL,
                         team_b VARCHAR(100) NOT NULL,
                         status VARCHAR(20) NOT NULL DEFAULT 'UPCOMING',
                         overs_per_innings INTEGER NOT NULL DEFAULT 20,
                         last_seq BIGINT NOT NULL DEFAULT 0,
                         created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                         CHECK (team_a <> team_b),
                         CHECK (status IN ('UPCOMING', 'LIVE', 'COMPLETED')),
                         CHECK (overs_per_innings > 0),
                         CHECK (last_seq >= 0)
);

CREATE TABLE match_cycles (
                              id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                              match_id VARCHAR(64) NOT NULL REFERENCES matches(id),
                              cycle_number INTEGER NOT NULL,
                              status VARCHAR(20) NOT NULL DEFAULT 'LIVE',
                              started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                              completed_at TIMESTAMPTZ,

                              UNIQUE (match_id, cycle_number),
                              UNIQUE (id, match_id),

                              CHECK (cycle_number > 0),
                              CHECK (status IN ('LIVE', 'COMPLETED')),
                              CHECK (
                                  (status = 'LIVE' AND completed_at IS NULL)
                                      OR
                                  (status = 'COMPLETED' AND completed_at IS NOT NULL)
                                  )
);

CREATE UNIQUE INDEX uq_active_match_cycle
    ON match_cycles(match_id)
    WHERE status = 'LIVE';

CREATE TABLE players (
                         id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                         match_id VARCHAR(64) NOT NULL REFERENCES matches(id),
                         name VARCHAR(100) NOT NULL,
                         team_side CHAR(1) NOT NULL,
                         player_role VARCHAR(20) NOT NULL,

                         UNIQUE (match_id, team_side, name),
                         UNIQUE (id, match_id),

                         CHECK (team_side IN ('A', 'B')),
                         CHECK (player_role IN (
                                                'BATTER',
                                                'BOWLER',
                                                'ALL_ROUNDER',
                                                'WICKET_KEEPER'
                             ))
);

CREATE TABLE innings (
                         id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                         cycle_id BIGINT NOT NULL REFERENCES match_cycles(id),
                         innings_number INTEGER NOT NULL,
                         batting_side CHAR(1) NOT NULL,
                         runs INTEGER NOT NULL DEFAULT 0,
                         wickets INTEGER NOT NULL DEFAULT 0,
                         legal_balls INTEGER NOT NULL DEFAULT 0,
                         status VARCHAR(20) NOT NULL DEFAULT 'UPCOMING',
                         started_at TIMESTAMPTZ,
                         completed_at TIMESTAMPTZ,

                         UNIQUE (cycle_id, innings_number),

                         CHECK (innings_number IN (1, 2)),
                         CHECK (batting_side IN ('A', 'B')),
                         CHECK (runs >= 0),
                         CHECK (wickets BETWEEN 0 AND 10),
                         CHECK (legal_balls >= 0),
                         CHECK (status IN ('UPCOMING', 'LIVE', 'COMPLETED'))
);

CREATE UNIQUE INDEX uq_active_innings
    ON innings(cycle_id)
    WHERE status = 'LIVE';

CREATE TABLE overs (
                       id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                       innings_id BIGINT NOT NULL REFERENCES innings(id),
                       over_number INTEGER NOT NULL,
                       total_runs INTEGER NOT NULL DEFAULT 0,
                       legal_balls INTEGER NOT NULL DEFAULT 0,
                       wickets INTEGER NOT NULL DEFAULT 0,
                       status VARCHAR(10) NOT NULL DEFAULT 'OPEN',
                       started_at TIMESTAMPTZ,
                       completed_at TIMESTAMPTZ,

                       UNIQUE (innings_id, over_number),

                       CHECK (over_number > 0),
                       CHECK (total_runs >= 0),
                       CHECK (legal_balls BETWEEN 0 AND 6),
                       CHECK (wickets BETWEEN 0 AND 10),
                       CHECK (status IN ('OPEN', 'LOCKED', 'SCORED'))
);

CREATE TABLE balls (
                       id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                       match_id VARCHAR(64) NOT NULL REFERENCES matches(id),
                       cycle_id BIGINT NOT NULL,
                       over_id BIGINT NOT NULL REFERENCES overs(id),
                       seq BIGINT NOT NULL,
                       delivery_number INTEGER NOT NULL,
                       batter_id BIGINT NOT NULL,
                       bowler_id BIGINT NOT NULL,
                       batter_runs INTEGER NOT NULL DEFAULT 0,
                       extra_runs INTEGER NOT NULL DEFAULT 0,
                       extra_type VARCHAR(15) NOT NULL DEFAULT 'NONE',
                       is_legal BOOLEAN NOT NULL DEFAULT TRUE,
                       is_wicket BOOLEAN NOT NULL DEFAULT FALSE,
                       dismissed_player_id BIGINT,
                       score_after INTEGER NOT NULL,
                       wickets_after INTEGER NOT NULL,
                       legal_balls_after INTEGER NOT NULL,
                       created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                       UNIQUE (match_id, seq),
                       UNIQUE (over_id, delivery_number),

                       FOREIGN KEY (cycle_id, match_id)
                           REFERENCES match_cycles(id, match_id),

                       FOREIGN KEY (batter_id, match_id)
                           REFERENCES players(id, match_id),

                       FOREIGN KEY (bowler_id, match_id)
                           REFERENCES players(id, match_id),

                       FOREIGN KEY (dismissed_player_id, match_id)
                           REFERENCES players(id, match_id),

                       CHECK (seq > 0),
                       CHECK (delivery_number > 0),
                       CHECK (batter_runs >= 0),
                       CHECK (extra_runs >= 0),
                       CHECK (extra_type IN (
                                             'NONE',
                                             'WIDE',
                                             'NO_BALL',
                                             'BYE',
                                             'LEG_BYE'
                           )),
                       CHECK (
                           (extra_type = 'NONE' AND extra_runs = 0)
                               OR
                           (extra_type <> 'NONE' AND extra_runs > 0)
                           ),
                       CHECK (
                           is_legal = (extra_type NOT IN ('WIDE', 'NO_BALL'))
                           ),
                       CHECK (extra_type <> 'WIDE' OR batter_runs = 0),
                       CHECK (
                           (is_wicket AND dismissed_player_id IS NOT NULL)
                               OR
                           (NOT is_wicket AND dismissed_player_id IS NULL)
                           ),
                       CHECK (score_after >= 0),
                       CHECK (wickets_after BETWEEN 0 AND 10),
                       CHECK (legal_balls_after >= 0)
);

CREATE TABLE predictions (
                             id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                             user_id BIGINT NOT NULL REFERENCES users(id),
                             over_id BIGINT NOT NULL REFERENCES overs(id),
                             bucket VARCHAR(5) NOT NULL,
                             status VARCHAR(10) NOT NULL DEFAULT 'PENDING',
                             points INTEGER NOT NULL DEFAULT 0,
                             created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                             scored_at TIMESTAMPTZ,

                             UNIQUE (user_id, over_id),

                             CHECK (bucket IN ('0-5', '6-10', '11+')),
                             CHECK (status IN ('PENDING', 'SCORED')),
                             CHECK (points IN (0, 3, 10)),
                             CHECK (
                                 (status = 'PENDING' AND points = 0 AND scored_at IS NULL)
                                     OR
                                 (status = 'SCORED' AND scored_at IS NOT NULL)
                                 )
);

CREATE INDEX idx_predictions_over
    ON predictions(over_id);

CREATE INDEX idx_predictions_scored_user
    ON predictions(user_id)
    WHERE status = 'SCORED';
