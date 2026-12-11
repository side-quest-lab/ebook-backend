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

Generate `APP_KEY` before starting the Compose stack and seeding the local database.

```sh
docker compose up -d --build --wait
docker compose exec api ebook-backend db:seed
```

The local seeder adds a sample book and the verified account `test@example.com` with password `password`. Use `EBOOK_HTTP_PORT` or `EBOOK_POSTGRES_PORT` when a default host port is occupied. When running Cargo on the host, update `DATABASE_URL` to match a changed PostgreSQL port.

```sh
DATABASE_URL=postgres://ebook:ebook@127.0.0.1:15432/ebook_test cargo test --locked
```

## API documentation

Open [Swagger UI](http://127.0.0.1:8000/api/docs) to browse and try endpoints. The UI loads Swagger assets from jsDelivr. For clients and tooling, fetch the [OpenAPI document](http://127.0.0.1:8000/api/openapi.json). Update [`openapi.json`](openapi.json) when you add or change an endpoint.

## Cloudflare R2

Set `FILESYSTEM_DISK=s3` in `.env` to use R2. Set `AWS_BUCKET` to your bucket name, `AWS_ENDPOINT` to your account's S3 API endpoint, and `AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY` to credentials scoped to that bucket. Use `AWS_DEFAULT_REGION=auto` and `AWS_USE_PATH_STYLE_ENDPOINT=true`. See the [Cloudflare R2 S3 setup](https://developers.cloudflare.com/r2/get-started/s3/).

Book downloads use the private S3 disk. To upload, authenticate as an administrator and send the bytes directly to the returned URL using its method and headers. Audio uploads use `chapter_id` to select the target MP3.

## Account email and Flutter

Set `AUTH_LINKS_WEB_URL` to the client that handles verification and password-reset links. Set `AUTH_LINKS_MOBILE_SCHEME` to the app scheme with its `://` suffix for mobile reset links. Set `MAIL_MAILER=resend`, `MAIL_FROM_ADDRESS`, and `RESEND_API_KEY` to send real email.

API responses use `snake_case`. Update Flutter readers that still expect camelCase before switching the app to this backend. Keep refresh handling for HTTP 200 with `status.code` set to `UNAUTHORIZED`.
