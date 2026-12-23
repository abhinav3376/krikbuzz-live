ALTER TABLE innings
    ADD COLUMN striker_id BIGINT REFERENCES players(id),
    ADD COLUMN non_striker_id BIGINT REFERENCES players(id),
    ADD COLUMN current_bowler_id BIGINT REFERENCES players(id),
    ADD COLUMN next_batter_index INTEGER NOT NULL DEFAULT 2;

ALTER TABLE innings
    ADD CONSTRAINT chk_innings_distinct_batters
        CHECK (striker_id <> non_striker_id),
    ADD CONSTRAINT chk_innings_distinct_bowler
        CHECK (
            current_bowler_id <> striker_id
            AND current_bowler_id <> non_striker_id
        ),
    ADD CONSTRAINT chk_innings_next_batter_index
        CHECK (next_batter_index BETWEEN 2 AND 11);