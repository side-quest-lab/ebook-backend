use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    for statement in [
        "CREATE TABLE categories (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            name text NOT NULL UNIQUE,
            icon text
        )",
        "CREATE TABLE books (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            title text NOT NULL,
            author text NOT NULL,
            cover_url text,
            description text,
            isbn text,
            page_count integer,
            published_date date,
            publisher text,
            language text NOT NULL DEFAULT 'en',
            rating numeric(3, 2) NOT NULL DEFAULT 0,
            rating_count integer NOT NULL DEFAULT 0,
            formats text[] NOT NULL DEFAULT '{}',
            status text NOT NULL DEFAULT 'available',
            available_copies integer NOT NULL DEFAULT 0 CHECK (available_copies >= 0),
            total_copies integer NOT NULL DEFAULT 0 CHECK (total_copies >= available_copies),
            pdf_key text,
            audio_key text,
            duration_minutes integer,
            narrator text,
            shelf_location text,
            summary text,
            key_points text[] NOT NULL DEFAULT '{}',
            is_featured boolean NOT NULL DEFAULT false,
            is_trending boolean NOT NULL DEFAULT false,
            created_at timestamptz NOT NULL DEFAULT now(),
            updated_at timestamptz NOT NULL DEFAULT now()
        )",
        "CREATE TABLE book_categories (
            book_id text NOT NULL REFERENCES books(id) ON DELETE CASCADE,
            category_id text NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
            PRIMARY KEY (book_id, category_id)
        )",
        "CREATE INDEX book_categories_category_id_idx ON book_categories (category_id, book_id)",
        "CREATE TABLE banners (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            title text NOT NULL,
            subtitle text,
            image_url text NOT NULL,
            book_id text REFERENCES books(id) ON DELETE SET NULL,
            action_url text,
            display_order integer NOT NULL DEFAULT 0,
            is_active boolean NOT NULL DEFAULT true
        )",
        "CREATE VIEW book_list_items AS
         SELECT id, title, author, cover_url, rating, rating_count, formats, status, available_copies FROM books",
        "CREATE TABLE book_copies (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            book_id text NOT NULL REFERENCES books(id) ON DELETE CASCADE,
            format text NOT NULL,
            copy_code text UNIQUE,
            status text NOT NULL DEFAULT 'available',
            location text
        )",
        "CREATE INDEX book_copies_book_id_idx ON book_copies (book_id)",
        "CREATE TABLE reviews (
            id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
            book_id text NOT NULL REFERENCES books(id) ON DELETE CASCADE,
            user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            rating integer NOT NULL CHECK (rating BETWEEN 1 AND 5),
            content text,
            helpful_count integer NOT NULL DEFAULT 0,
            created_at timestamptz NOT NULL DEFAULT now(),
            updated_at timestamptz NOT NULL DEFAULT now(),
            UNIQUE (book_id, user_id)
        )",
        "CREATE VIEW review_responses AS
         SELECT r.id, r.book_id, u.public_id AS user_id, u.name AS user_name, u.avatar_url AS user_avatar_url,
                r.rating, r.content, r.helpful_count, r.created_at, r.updated_at
         FROM reviews r JOIN users u ON u.id = r.user_id",
    ] {
        tx.query(statement).statement().await?;
    }
    Ok(())
}
