# E-Library Backend

Laravel Rust backend for the E-Library mobile app.

## Local development

Install Rust 1.99+, Laravel CLI, and Docker Compose.

```sh
cp -n .env.example .env
laravel key:generate
docker compose up -d --wait postgres
laravel migrate
cargo run --locked
```

The health check is at `http://127.0.0.1:8000/up`. PostgreSQL 19 listens on `127.0.0.1:15432`.

PostgreSQL 19 initializes a fresh Compose volume. The previous `postgres_data` volume remains available for backup or export.

```sh
DATABASE_URL=postgres://ebook:ebook@127.0.0.1:15432/ebook_test cargo test --locked
```
