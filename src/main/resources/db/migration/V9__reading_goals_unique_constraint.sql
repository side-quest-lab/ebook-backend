ALTER TABLE reading_goals
    ADD CONSTRAINT uq_reading_goals_user_type_period
    UNIQUE (user_id, type, period_start, period_end);
