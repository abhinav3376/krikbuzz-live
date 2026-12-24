ALTER TABLE overs
DROP CONSTRAINT overs_status_check;

ALTER TABLE overs
    ADD CONSTRAINT overs_status_check
        CHECK (
            status IN (
                       'OPEN',
                       'LOCKED',
                       'SCORED',
                       'CANCELLED'
                )
            );

ALTER TABLE predictions
DROP CONSTRAINT predictions_status_check;

ALTER TABLE predictions
    ADD CONSTRAINT predictions_status_check
        CHECK (
            status IN (
                       'PENDING',
                       'SCORED',
                       'CANCELLED'
                )
            );

ALTER TABLE predictions
    ADD COLUMN cancelled_at TIMESTAMPTZ;

ALTER TABLE predictions
DROP CONSTRAINT predictions_check;

ALTER TABLE predictions
    ADD CONSTRAINT predictions_lifecycle_check
        CHECK (
            (
                status = 'PENDING'
                    AND points = 0
                    AND scored_at IS NULL
                    AND cancelled_at IS NULL
                )
                OR
            (
                status = 'SCORED'
                    AND scored_at IS NOT NULL
                    AND cancelled_at IS NULL
                )
                OR
            (
                status = 'CANCELLED'
                    AND points = 0
                    AND scored_at IS NULL
                    AND cancelled_at IS NOT NULL
                )
            );

ALTER TABLE overs
    ADD CONSTRAINT overs_cancelled_state_check
        CHECK (
            status <> 'CANCELLED'
                OR (
                total_runs = 0
                    AND legal_balls = 0
                    AND wickets = 0
                    AND started_at IS NULL
                    AND completed_at IS NOT NULL
                )
            );