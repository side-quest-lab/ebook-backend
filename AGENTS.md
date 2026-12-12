# Repository Guidelines

## Project Structure

This Laravel Rust API serves the E-Library mobile app. Application setup lives in `src/app.rs`, configuration in `src/config/`, and models in `src/models/`. API routes and handlers live in `src/routes/api.rs` and `src/routes/api/`. Put schema changes in `database/migrations/` and local sample data in `database/seeders/`. Mail and Swagger UI templates live in `resources/`. The API contract is `openapi.json`.

## Build and Run

Install Rust 1.99 or later, the Laravel CLI, and Docker Compose.

- `cp -n .env.example .env` and `laravel key:generate` prepare local configuration. Keep credentials in your local environment.
- `docker compose up -d --wait postgres` starts PostgreSQL on port 5432. Run `laravel migrate` to apply the schema.
- `cargo build --locked` compiles the backend. `cargo run --locked` starts it. Check `/up` for health or open `/api/docs` for Swagger UI.
- `docker compose up -d --build --wait` builds and starts the full stack. Use `docker compose exec api ebook-backend db:seed` to load local sample data.

## Coding Style

Use Rust 2024 conventions with four-space indentation, `snake_case` for functions and modules, and `PascalCase` for types. Run `cargo fmt --check`. The repository sets a 120-column formatting width. Keep API response fields in `snake_case`, use the shared response envelope, and update `openapi.json` whenever an endpoint changes.

## Testing

Add API coverage in `tests/api.rs` or cross-feature workflows in `tests/port.rs`. Use async `#[laravel::test]` functions with names that describe the expected behavior, such as `bearer_session_rotates_and_can_be_revoked`. The test harness refreshes the database, so point it at a dedicated test database.

```sh
DATABASE_URL=postgres://ebook:ebook@127.0.0.1:5432/ebook_test cargo test --locked
```

## Commits and Pull Requests

Follow the scoped Conventional Commit style in history, such as `fix(api): handle expired sessions`. Omit author trailers. In pull requests, summarize the behavior change, link the issue if applicable, and report verification. Call out any migration or client-facing API changes.
