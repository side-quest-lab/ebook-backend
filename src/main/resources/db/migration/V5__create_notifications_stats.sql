CREATE TABLE notifications (
    id VARCHAR(255) PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL REFERENCES users(id),
    type VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    body TEXT,
    is_read BOOLEAN DEFAULT false,
    action_id VARCHAR(255),
    action_type VARCHAR(50),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE reading_stats (
    id VARCHAR(255) PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL REFERENCES users(id),
    date DATE NOT NULL,
    pages_read INT DEFAULT 0,
    reading_time_minutes INT DEFAULT 0,
    books_completed INT DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    UNIQUE(user_id, date)
);

CREATE TABLE achievements (
    id VARCHAR(255) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    icon_url TEXT,
    category VARCHAR(50),
    threshold INT NOT NULL,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE user_achievements (
    id VARCHAR(255) PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL REFERENCES users(id),
    achievement_id VARCHAR(255) NOT NULL REFERENCES achievements(id),
    unlocked_at TIMESTAMP NOT NULL,
    UNIQUE(user_id, achievement_id)
);

CREATE TABLE reading_goals (
    id VARCHAR(255) PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL REFERENCES users(id),
    type VARCHAR(50) NOT NULL,
    target_value INT NOT NULL,
    current_value INT DEFAULT 0,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_notifications_user_id ON notifications(user_id);
CREATE INDEX idx_notifications_is_read ON notifications(is_read);
CREATE INDEX idx_reading_stats_user_date ON reading_stats(user_id, date);
CREATE INDEX idx_user_achievements_user_id ON user_achievements(user_id);
CREATE INDEX idx_reading_goals_user_id ON reading_goals(user_id);
CREATE INDEX idx_reading_goals_active ON reading_goals(user_id, is_active);
