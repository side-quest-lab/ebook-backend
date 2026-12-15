# E-Library Backend

Laravel Rust API for the E-Library mobile app. It handles accounts, book discovery and reviews, personal shelves, reading progress, loans, notifications, and signed media URLs.

## Setup

Install the Laravel CLI and Docker Compose. To build or run the API on your machine, install Rust 1.99 or later.

From the repository root, create `.env` and generate an application key on first setup.

```sh
cp -n .env.example .env
laravel key:generate
```

Both run modes use the same `.env` and `DATABASE_URL`. URL-encode special characters in database credentials used in the URL.

## Run with Docker Compose

```sh
docker compose up -d --build --wait
```

The example uses `POSTGRES_HOST=postgres` for Docker. Compose runs migrations at startup and publishes the API on port 8000 and PostgreSQL 19 on port 5432, both on all host interfaces. Use `EBOOK_HTTP_PORT` to change the published API port.

To load the sample catalog and the verified demo account `test@example.com` with password `password`, run the seeder. It runs only with `APP_ENV=local`. Reruns add missing sample records and preserve existing rows.

```sh
docker compose exec api ebook-backend db:seed
```

The catalog uses real titles, covers, and edition ISBNs from Project Gutenberg. The physical copies are local lending fixtures.

- [Alice's Adventures in Wonderland](https://www.gutenberg.org/ebooks/11) · [PDF](https://www.gutenberg.org/files/11/old/old/alice30.pdf) · [LibriVox audiobook](https://librivox.org/200)
- [The Wonderful Wizard of Oz](https://www.gutenberg.org/ebooks/43936)
- [Pride and Prejudice](https://www.gutenberg.org/ebooks/1342)

PDF and audio delivery tests require media files in your configured R2 bucket.

PostgreSQL applies `POSTGRES_DB`, `POSTGRES_USER`, and `POSTGRES_PASSWORD` when it initializes an empty volume. The current stack stores data in `postgres19_data`. Older volumes can be used for backup or export.

## Run the API locally

Set `POSTGRES_HOST=localhost` in `.env`, then start PostgreSQL and run the API. `laravel dev` uses npm to launch Cargo.

```sh
docker compose up -d --wait postgres
laravel migrate
laravel db:seed
laravel dev
```

If npm is unavailable, run `cargo run --locked` to start the API directly.

## API reference

- [Health check](http://localhost:8000/up)
- [Swagger UI](http://localhost:8000/api/docs), which loads its assets from jsDelivr
- [OpenAPI JSON](http://localhost:8000/api/openapi.json)

API fields use `snake_case`. The Flutter client should refresh its bearer session when a response has HTTP 200 and `status.code` is `UNAUTHORIZED`. Update [openapi.json](openapi.json) when an endpoint changes.

## Build and test

With PostgreSQL running, use a dedicated test database URL. The test harness creates and refreshes databases using the `ebook_test` prefix. Adjust the example if you changed the database credentials.

```sh
cargo fmt --check
cargo build --locked
DATABASE_URL=postgres://ebook:ebook@localhost:5432/ebook_test cargo test --locked
```

See [Repository Guidelines](AGENTS.md) for contribution conventions.

## Optional integrations

### Cloudflare R2

Set `FILESYSTEM_DISK=s3`, `AWS_BUCKET`, `AWS_ENDPOINT`, and the bucket credentials `AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY` in `.env`. Use `AWS_DEFAULT_REGION=auto` and `AWS_USE_PATH_STYLE_ENDPOINT=true`. [R2 configuration guide](https://developers.cloudflare.com/r2/get-started/s3/)

Downloads use signed URLs. Administrators upload directly to the signed URL using its returned method and headers. Use `chapter_id` to target an audio chapter.

### Account email

Local account emails are logged by default. Set `AUTH_LINKS_WEB_URL` for web verification and password resets, and `AUTH_LINKS_MOBILE_SCHEME` for mobile resets. Include the `://` suffix in the scheme. To send email through Resend, set `MAIL_MAILER=resend`, `MAIL_FROM_ADDRESS`, and `RESEND_API_KEY`.
