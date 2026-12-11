use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    tx.query(
        "ALTER TABLE users
         ADD COLUMN public_id text NOT NULL UNIQUE DEFAULT gen_random_uuid()::text,
         ADD COLUMN first_name text NOT NULL DEFAULT '',
         ADD COLUMN last_name text NOT NULL DEFAULT '',
         ADD COLUMN avatar_url text,
         ADD COLUMN tier text NOT NULL DEFAULT 'FREE',
         ADD COLUMN role text NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
         ADD COLUMN favorite_genres jsonb NOT NULL DEFAULT '[]'::jsonb",
    )
    .statement()
    .await?;
    tx.query("CREATE UNIQUE INDEX users_email_lower_unique ON users (lower(email))")
        .statement()
        .await?;
    tx.query(
        "CREATE TABLE api_sessions (
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            access_hash text NOT NULL PRIMARY KEY,
            refresh_hash text NOT NULL UNIQUE,
            access_expires_at timestamptz NOT NULL,
            refresh_expires_at timestamptz NOT NULL
         )",
    )
    .statement()
    .await?;
    tx.query("CREATE INDEX api_sessions_user_id_idx ON api_sessions (user_id)")
        .statement()
        .await?;
    Ok(())
}
