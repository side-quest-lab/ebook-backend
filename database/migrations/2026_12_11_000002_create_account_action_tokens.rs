use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    tx.query(
        "CREATE TABLE account_action_tokens (
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            purpose text NOT NULL CHECK (purpose IN ('reset-password', 'verify-email')),
            token_hash text NOT NULL UNIQUE,
            expires_at timestamptz NOT NULL,
            PRIMARY KEY (user_id, purpose)
         )",
    )
    .statement()
    .await?;
    Ok(())
}
