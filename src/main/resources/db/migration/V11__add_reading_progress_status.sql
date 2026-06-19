ALTER TABLE reading_progress
    ADD COLUMN status VARCHAR(20);

CREATE INDEX idx_reading_progress_user_status ON reading_progress(user_id, status);
