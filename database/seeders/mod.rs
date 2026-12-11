use laravel::config::{app::App, config};
use laravel::db::{self, seeder};
use laravel::model::create;

use crate::models::User;

#[seeder(default, without_events)]
pub async fn database() -> laravel::Result<()> {
    if !config().get::<App>().is_some_and(|app| app.env.is_local()) {
        return Ok(());
    }
    if User::first_where(User::email.eq("test@example.com")).await?.is_none() {
        create!(User::factory() {
            name: "Test User",
            first_name: "Test",
            last_name: "User",
            email: "test@example.com",
        })
        .await?;
    }

    db::transaction(async |tx| {
        tx.query(
            "INSERT INTO categories (id, name) VALUES ('reference', 'Reference') ON CONFLICT DO NOTHING",
        ).statement().await?;
        tx.query(
            "INSERT INTO books (id, title, author, formats, is_featured, description, summary, available_copies, total_copies)
             VALUES ('local-sample-book', 'Library Field Notes', 'E-Library', ARRAY['physical'], true,
                'A sample title for local development.', 'Notes on using a library.', 1, 1)
             ON CONFLICT DO NOTHING",
        ).statement().await?;
        tx.query(
            "INSERT INTO book_categories (book_id, category_id)
             VALUES ('local-sample-book', 'reference') ON CONFLICT DO NOTHING",
        ).statement().await?;
        tx.query(
            "INSERT INTO book_copies (book_id, format, copy_code)
             VALUES ('local-sample-book', 'physical', 'LOCAL-SAMPLE-01') ON CONFLICT DO NOTHING",
        ).statement().await?;
        Ok(())
    }).await?;

    Ok(())
}
