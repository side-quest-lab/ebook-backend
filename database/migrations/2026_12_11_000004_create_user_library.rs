use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    for statement in [
        "ALTER TABLE users ADD COLUMN bio text, ADD COLUMN phone text",
        "CREATE TABLE user_library (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            book_id text NOT NULL REFERENCES books(id) ON DELETE CASCADE,
            shelf_type text NOT NULL,
            added_at timestamptz NOT NULL DEFAULT now(),
            UNIQUE (user_id, book_id, shelf_type)
        )",
        "CREATE VIEW library_responses AS
         SELECT l.id, l.user_id, l.book_id, b.title, b.author, b.cover_url, l.shelf_type, l.added_at
         FROM user_library l JOIN books b ON b.id = l.book_id",
        "CREATE TABLE devices (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            platform text NOT NULL,
            token text NOT NULL UNIQUE,
            app_version text,
            updated_at timestamptz NOT NULL DEFAULT now()
        )",
    ] {
        tx.query(statement).statement().await?;
    }
    Ok(())
}
