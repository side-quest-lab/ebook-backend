use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    for statement in [
        "CREATE TABLE notifications (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            type text NOT NULL,
            title text NOT NULL,
            body text,
            is_read boolean NOT NULL DEFAULT false,
            action_id text,
            action_type text,
            created_at timestamptz NOT NULL DEFAULT now()
        )",
        "CREATE INDEX notifications_user_date_idx ON notifications (user_id, created_at DESC)",
        "CREATE INDEX notifications_unread_idx ON notifications (user_id) WHERE NOT is_read",
        "CREATE TABLE notification_preferences (
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            type text NOT NULL,
            enabled boolean NOT NULL DEFAULT true,
            PRIMARY KEY (user_id, type)
        )",
    ] {
        tx.query(statement).statement().await?;
    }
    Ok(())
}
