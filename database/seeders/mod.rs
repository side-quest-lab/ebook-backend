use laravel::config::{app::App, config};
use laravel::db::{self, seeder};
use laravel::hash;

const DEMO_EMAIL: &str = "test@example.com";

#[seeder(default, without_events)]
pub async fn database() -> laravel::Result<()> {
    if !config().get::<App>().is_some_and(|app| app.env.is_local()) {
        return Ok(());
    }
    seed_demo().await
}

async fn seed_demo() -> laravel::Result<()> {
    let password = hash::make("password").await?;
    db::transaction(async |tx| {
        tx.query(
            "INSERT INTO users (name, first_name, last_name, email, password, email_verified_at, created_at, updated_at)
             VALUES ('Test User', 'Test', 'User', $1, $2, now(), now(), now())
             ON CONFLICT (lower(email)) DO NOTHING",
        )
        .bind(DEMO_EMAIL)
        .bind(password.as_ref())
        .statement()
        .await?;

        for sql in [
            "INSERT INTO categories (id, name) VALUES ('local-fantasy', 'Fantasy'), ('local-romance', 'Romance')
             ON CONFLICT DO NOTHING",
            "INSERT INTO books (id, title, author, isbn, cover_url, formats, is_featured, is_trending, description, summary,
                                page_count, available_copies, total_copies)
             VALUES ('gutenberg-11', 'Alice''s Adventures in Wonderland', 'Lewis Carroll', '9798238000114',
                     'https://www.gutenberg.org/cache/epub/11/pg11.cover.medium.jpg', ARRAY['physical'], true, true,
                     'A fantasy novel first published in 1865.', 'Alice follows a rabbit into a world with rules of its own.', 92, 1, 1),
                    ('gutenberg-43936', 'The Wonderful Wizard of Oz', 'L. Frank Baum', '9798238439365',
                     'https://www.gutenberg.org/cache/epub/43936/pg43936.cover.medium.jpg', ARRAY['physical'], true, false,
                     'An illustrated fantasy novel first published in 1900.', 'Dorothy crosses Oz in search of a way home.', NULL, 1, 1),
                    ('gutenberg-1342', 'Pride and Prejudice', 'Jane Austen', '9798238013428',
                     'https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg', ARRAY['physical'], false, true,
                     'A novel of courtship and class first published in 1813.', 'Elizabeth Bennet reconsiders her first impressions of Mr. Darcy.', NULL, 1, 1)
             ON CONFLICT DO NOTHING",
            "INSERT INTO book_categories (book_id, category_id)
             SELECT links.book_id, categories.id FROM (VALUES ('gutenberg-11', 'Fantasy'),
                    ('gutenberg-43936', 'Fantasy'), ('gutenberg-1342', 'Romance')) links(book_id, name)
             JOIN categories ON categories.name = links.name ON CONFLICT DO NOTHING",
            "INSERT INTO book_copies (book_id, format, copy_code)
             VALUES ('gutenberg-11', 'physical', 'PG-11-01'),
                    ('gutenberg-43936', 'physical', 'PG-43936-01'),
                    ('gutenberg-1342', 'physical', 'PG-1342-01')
             ON CONFLICT DO NOTHING",
        ] {
            tx.query(sql).statement().await?;
        }

        for sql in [
            "INSERT INTO user_library (user_id, book_id, shelf_type)
             SELECT id, 'gutenberg-11', 'saved' FROM users WHERE lower(email) = $1
             ON CONFLICT DO NOTHING",
            "INSERT INTO reading_progress (user_id, book_id, progress_percent, current_page)
             SELECT id, 'gutenberg-11', 25, 23 FROM users WHERE lower(email) = $1
             ON CONFLICT DO NOTHING",
            "INSERT INTO notifications (id, user_id, type, title, body)
             SELECT 'local-demo-welcome', id, 'system', 'Welcome to E-Library', 'Explore the sample catalog.'
             FROM users WHERE lower(email) = $1 ON CONFLICT DO NOTHING",
        ] {
            tx.query(sql).bind(DEMO_EMAIL).statement().await?;
        }

        Ok(())
    })
    .await
}

#[cfg(test)]
mod tests {
    use laravel::testing::prelude::*;

    use super::{DEMO_EMAIL, seed_demo};

    #[laravel::test(app = crate::testing::create)]
    async fn demo_seed_can_be_rerun_after_checkout(app: Application) {
        app.seed(seed_demo).await;
        let login = app
            .post("/api/auth/login")
            .json(json!({"email": DEMO_EMAIL, "password": "password"}))
            .await
            .json();
        assert_eq!(login["status"]["code"], "SUCCESS", "{login}");
        assert_eq!(login["data"]["user"]["email_verified"], true);

        let token = login["data"]["tokens"]["access_token"].as_str().unwrap();
        let book_id = "gutenberg-11";
        let search = app.get("/api/books/search?q=9798238000114").await.json();
        assert_eq!(search["data"][0]["id"], book_id);
        let checkout = app
            .post("/api/borrows")
            .token(token)
            .json(json!({"book_id": book_id, "format_type": "physical"}))
            .await
            .json();
        assert_eq!(checkout["status"]["code"], "SUCCESS", "{checkout}");

        app.seed(seed_demo).await;
        app.assert_database_count("users", 1).await;
        app.assert_database_count("books", 3).await;
        app.assert_database_count("book_copies", 3).await;
        app.assert_database_count("user_library", 1).await;
        app.assert_database_count("reading_progress", 1).await;
        app.assert_database_count("notifications", 2).await;
        app.assert_database_has("books", json!({"id": book_id, "available_copies": 0}))
            .await;
    }
}
