use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    for statement in [
        "CREATE TABLE reading_progress (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            book_id text NOT NULL REFERENCES books(id) ON DELETE CASCADE,
            progress_percent numeric(5, 2) NOT NULL DEFAULT 0,
            current_page integer NOT NULL DEFAULT 0,
            current_chapter integer,
            status text NOT NULL DEFAULT 'reading',
            last_read_at timestamptz NOT NULL DEFAULT now(),
            UNIQUE (user_id, book_id)
        )",
        "CREATE TABLE reading_stats (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            date date NOT NULL,
            pages_read integer NOT NULL DEFAULT 0,
            reading_time_minutes integer NOT NULL DEFAULT 0,
            books_completed integer NOT NULL DEFAULT 0,
            UNIQUE (user_id, date)
        )",
        "CREATE TABLE achievements (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            name text NOT NULL UNIQUE,
            description text,
            icon_url text,
            category text NOT NULL,
            threshold integer NOT NULL
        )",
        "CREATE TABLE user_achievements (
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            achievement_id text NOT NULL REFERENCES achievements(id) ON DELETE CASCADE,
            unlocked_at timestamptz NOT NULL DEFAULT now(),
            PRIMARY KEY (user_id, achievement_id)
        )",
        "CREATE TABLE reading_goals (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            type text NOT NULL CHECK (type IN ('pages', 'minutes', 'time', 'books')),
            target_value integer NOT NULL CHECK (target_value > 0),
            period_start date NOT NULL,
            period_end date NOT NULL CHECK (period_end >= period_start),
            is_active boolean NOT NULL DEFAULT true,
            UNIQUE (user_id, type, period_start, period_end)
        )",
        "CREATE VIEW reading_goal_responses AS
         SELECT g.*, COALESCE((SELECT sum(CASE g.type WHEN 'pages' THEN s.pages_read
                    WHEN 'books' THEN s.books_completed ELSE s.reading_time_minutes END)
                    FROM reading_stats s WHERE s.user_id = g.user_id
                      AND s.date BETWEEN g.period_start AND LEAST(g.period_end, CURRENT_DATE)), 0) AS current_value
         FROM reading_goals g",
    ] {
        tx.query(statement).statement().await?;
    }
    Ok(())
}
