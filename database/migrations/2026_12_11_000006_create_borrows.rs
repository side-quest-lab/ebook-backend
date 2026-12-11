use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    for statement in [
        "CREATE TABLE membership_limits (
            tier text PRIMARY KEY,
            max_physical_books integer NOT NULL,
            max_digital_books integer NOT NULL,
            max_total_borrows integer NOT NULL,
            max_renewals integer NOT NULL,
            borrow_duration_days integer NOT NULL,
            daily_late_fee numeric(10, 2) NOT NULL,
            max_fee_per_book numeric(10, 2) NOT NULL,
            replacement_fee numeric(10, 2) NOT NULL
        )",
        "INSERT INTO membership_limits VALUES
            ('FREE', 2, 3, 3, 1, 14, 0.50, 15.00, 25.00),
            ('PREMIUM', 5, 10, 12, 3, 21, 0.25, 10.00, 20.00),
            ('VIP', 10, 20, 25, 5, 30, 0.00, 0.00, 15.00)",
        "ALTER TABLE users ADD FOREIGN KEY (tier) REFERENCES membership_limits(tier)",
        "CREATE TABLE borrows (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            user_id bigint NOT NULL REFERENCES users(id),
            book_id text NOT NULL REFERENCES books(id),
            copy_id text REFERENCES book_copies(id),
            format_type text NOT NULL,
            status text NOT NULL DEFAULT 'active',
            borrowed_at timestamptz NOT NULL DEFAULT now(),
            due_date timestamptz NOT NULL,
            returned_at timestamptz,
            renewal_count integer NOT NULL DEFAULT 0,
            max_renewals integer NOT NULL,
            late_fee_per_day numeric(10, 2) NOT NULL,
            total_fee numeric(10, 2) NOT NULL DEFAULT 0,
            CHECK ((format_type = 'physical') = (copy_id IS NOT NULL))
        )",
        "CREATE INDEX borrows_user_status_idx ON borrows (user_id, status, borrowed_at DESC)",
        "CREATE UNIQUE INDEX borrows_active_copy ON borrows (copy_id) WHERE status = 'active'",
        "CREATE VIEW borrow_responses AS
         SELECT l.*, b.title AS book_title, b.author AS book_author, b.cover_url, b.available_copies
         FROM borrows l JOIN books b ON b.id = l.book_id",
    ] {
        tx.query(statement).statement().await?;
    }
    Ok(())
}
