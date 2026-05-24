CREATE TABLE user_library (
    id VARCHAR(255) PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL REFERENCES users(id),
    book_id VARCHAR(255) NOT NULL REFERENCES books(id),
    shelf_type VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    UNIQUE(user_id, book_id, shelf_type)
);

CREATE TABLE reading_progress (
    id VARCHAR(255) PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL REFERENCES users(id),
    book_id VARCHAR(255) NOT NULL REFERENCES books(id),
    progress_percent DECIMAL(5,2) DEFAULT 0,
    current_page INT DEFAULT 0,
    current_chapter INT,
    last_read_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    UNIQUE(user_id, book_id)
);

ALTER TABLE users ADD COLUMN IF NOT EXISTS bio TEXT;
ALTER TABLE users ADD COLUMN IF NOT EXISTS phone VARCHAR(50);
ALTER TABLE users ADD COLUMN IF NOT EXISTS favorite_genres TEXT;
ALTER TABLE users ADD COLUMN IF NOT EXISTS books_read INT DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS current_streak INT DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS longest_streak INT DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS total_reading_time_minutes INT DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS join_date DATE;

CREATE INDEX idx_user_library_user_id ON user_library(user_id);
CREATE INDEX idx_user_library_book_id ON user_library(book_id);
CREATE INDEX idx_reading_progress_user_id ON reading_progress(user_id);
CREATE INDEX idx_reading_progress_book_id ON reading_progress(book_id);
