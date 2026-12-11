# Handoff: Port `ebook-backend` from Spring Boot + Keycloak to Laravel Rust

Port the E-Library mobile app backend from Spring Boot (Java 25 + Keycloak) to **Laravel Rust** (`laravel.com/rust`), replacing Keycloak with native authentication while preserving full API compatibility with the Flutter mobile client.

## Workspace & Environment

- **Target worktree:** `/home/sethyrung/Projects/personal/worktrees/ebook-backend` (branch `laravel-rust-port`)
- **Reference repo (read-only):** `/home/sethyrung/Projects/personal/ebook-backend` (`main` at `84c1b26`, with Java source and the `V1`–`V12` Flyway migrations)
- **Installed toolchain:**
  - Rust `1.100.1` (`cargo` / `rustc` via `mise`)
  - Laravel CLI `0.5.1` at `~/.laravel/bin/laravel` (run `source ~/.config/laravel-cli/env.sh` if not in `PATH`)
- **Laravel Rust docs:** `https://laravel.com/rust/docs` — you can also query Markdown docs directly via `https://laravel.com/.well-known/search?q=<query>` (e.g. `authentication`, `request-guards`, `models`, `migrations`, `validation`, `mail`).

Start with a fresh PostgreSQL database and new native-auth accounts. The Laravel Rust scaffold runs locally with PostgreSQL 19 in Compose and uses Cloudflare R2 for object storage. Add the API container as part of the port.

## Incremental commit plan

Build on the existing backend scaffold, PostgreSQL 19 Compose service, R2 configuration, and Swagger UI. Use the framework version locked in `Cargo.lock` (0.3.0) and check API examples against it because the 0.x guides track a moving beta. Use Spring controllers, DTOs, and Flyway migrations as behavior references and the Flutter client as the wire contract. [Installation guide](https://laravel.com/rust/docs/installation), [Laravel Rust 0.x docs](https://github.com/laravel/rust-framework/tree/0.x/docs)

| Commit                                | What it ships                                                                                                                                                                                                                                                           |
| ------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1. API contract and ping              | Shared `snake_case` JSON envelope, request metadata, validation and error mapping, and `GET /api/ping`. Capture representative Flutter response fixtures, including pagination and validation errors.                                                                   |
| 2. Accounts and bearer sessions       | User and token schema, register, login, me, refresh, and logout. Use Laravel hashing and a stateless request guard with hashed opaque access and refresh tokens. Rotate refresh tokens atomically and test expiry, replay, revocation, and the Flutter refresh trigger. |
| 3. Account verification and recovery  | Verify and resend email, forgot and reset password, and change password. Reuse the mail templates, preserve mobile deep links, and test throttling, token expiry, and single use.                                                                                       |
| 4. Catalog browsing                   | Catalog schema and seed data, book listings, featured and trending books, details, similar books, summary, categories, and banners.                                                                                                                                     |
| 5. Catalog discovery and reviews      | Search, public suggestions, scan, and review reads and writes. Apply title, author, and ISBN matching plus category and format filters before pagination. Test totals and review permissions.                                                                           |
| 6. Profile, library, and devices      | Profile reads and edits, library CRUD, and device registration and removal. Test cross-user access.                                                                                                                                                                     |
| 7. Reading progress, stats, and goals | Progress writes, continue-reading, stats, achievements, and goals. Cover completed and abandoned items, duration rollups, and computed goal values.                                                                                                                     |
| 8. Borrow lifecycle                   | Borrow schema and tier seeds, list and detail, limits, checkout, return, and renewal. Use transactions for copy availability and limits. Test concurrent checkout, verification, and total and format caps.                                                             |
| 9. R2 book delivery and admin uploads | PDF, chapters, and audio routes with access checks. Issue private R2 download URLs and admin-only upload URLs with required headers. Test role checks and signing, then smoke-test against a real bucket when credentials are available.                                |
| 10. Notifications                     | Inbox, unread counts, mark read, deletion, and preferences. Respect opt-outs in notification producers and test ownership and unread totals.                                                                                                                            |
| 11. Compose and release smoke test    | Run the API with PostgreSQL 19 in Compose. Verify fresh migrations and seed data, Swagger, and Flutter flows for sign-in, token refresh, catalog, borrowing, and media. Document startup and required environment variables.                                            |

Each endpoint commit includes its migrations where applicable, PostgreSQL-backed feature tests, and the matching `openapi.json` changes. The existing Flutter interceptor refreshes on an HTTP 200 response carrying `status.code = UNAUTHORIZED`. Preserve that behavior when mapping Laravel guard failures. [Request guards](https://laravel.com/rust/docs/authentication#request-guards), [Migrations](https://laravel.com/rust/docs/migrations), [API testing](https://laravel.com/rust/docs/testing), [Temporary storage URLs](https://github.com/laravel/rust-framework/blob/0.x/docs/filesystem.md#temporary-urls)

---

## Core Architectural Decisions

1. **Replace Keycloak with Native Auth**
   - Use Laravel Rust's built-in auth, password hashing, mail/queues, and a **Stateless Request Guard** (`laravel.com/rust/docs/authentication#request-guards`) for Bearer token auth from the Flutter mobile app.
   - Preserve the `TokenResponse` wire shape (`access_token`, `expires_in`, `refresh_token`, `refresh_expires_in`, `token_type`) with revocable refresh tokens (DB-backed `refresh_tokens` table + signed JWT or opaque DB-backed access tokens).
   - Add `password_hash`, `email_verified_at` (or `email_verified`), and `role` (`'USER'` / `'ADMIN'`) to `users`.
   - Preserve the `email_verified` gate on `POST /api/auth/change-password` and `POST /api/borrows` (returning `ApiResponseCode::EMAIL_NOT_VERIFIED`).
   - Reuse the email HTML templates in `resources/mail/` (`password-reset-email.html`, `verify-email.html`) via Resend (or Laravel Rust Mailer), keeping `AUTH_LINKS_WEB_URL` and `AUTH_LINKS_MOBILE_SCHEME` (`?platform=mobile` deep link support on `forgot-password`).
2. **Preserve the Flutter Wire Contract**
   - **JSON casing:** Use `snake_case` for request and response fields. Update Flutter call sites that use other casing.
   - **Response envelope:** Every response uses:
     ```json
     {
       "status": {
         "code": "SUCCESS | ERROR | NOT_FOUND | VALIDATION_ERROR | UNAUTHORIZED | FORBIDDEN | EMAIL_NOT_VERIFIED | INVALID_REQUEST | INTERNAL_ERROR",
         "message": "...",
         "request_id": "<uuid>",
         "request_time": 1700000000000
       },
       "data": {},
       "meta": { "total": 100, "limit": 20, "offset": 0 }
     }
     ```
     - Omit `data` / `meta` when `null`.
     - `GET /api/notifications` includes `unread_count` inside `meta`.
   - **Error HTTP status convention:** The existing Spring Boot app (`GlobalExceptionHandler` & `SecurityConfig`) intentionally returns **HTTP 200** with the error code inside `status.code` (only `AccessDeniedHandler` returns HTTP 403). Keep this envelope contract consistent so the Flutter client's `ApiEnvelope` parser doesn't break.
3. **Cloudflare R2 File Delivery**
   - Use Laravel Rust's S3 disk for presigned GET (`pdf`, `audio/{chapterId}`) and presigned PUT (`admin/books/{id}/{cover,pdf,audio}`) against the Cloudflare R2 S3 API.

---

## Database Schema (20 reference tables + native auth additions)

Reference SQL: `/home/sethyrung/Projects/personal/ebook-backend/src/main/resources/db/migration/V1`–`V12`.

- **Users & Auth:** `users` (UUID `VARCHAR(255)` PK, `favorite_genres` JSONB default `'[]'`, `tier` default `'FREE'`, stats columns, plus new `password_hash`, `email_verified_at`, `role`), `refresh_tokens` (new), `password_reset_tokens`, `email_verification_tokens`, `devices`
- **Catalog:** `categories`, `books`, `book_categories`, `reviews`, `banners`
- **Library & Progress:** `user_library`, `reading_progress` (including `status`, excluding `'finished'`/`'abandoned'` from continue-reading)
- **Borrowing:** `book_copies`, `borrows`, `membership_limits` (seeded with `FREE`, `PREMIUM`, `VIP` from `V4`)
- **Notifications & Stats:** `notifications`, `notification_preferences`, `reading_stats`, `achievements`, `user_achievements`, `reading_goals` (`UNIQUE(user_id, type, period_start, period_end)`)

Keep UUID string IDs. Build fresh local seed data with a verified test user.

---

## Endpoints to Port (61 Routes)

Check exact DTOs and business logic in `/home/sethyrung/Projects/personal/ebook-backend/src/main/java/com/ebook/backend/`.

- **Health (1, public):** `GET /api/ping` returns `"Pong"` in the response envelope's `data` field.
- **Auth (10):**
  - Public: `POST /api/auth/login`, `POST /api/auth/register`, `POST /api/auth/refresh`, `POST /api/auth/logout`, `POST /api/auth/forgot-password` (`?platform=mobile`), `POST /api/auth/reset-password`, `POST /api/auth/verify-email`, `POST /api/auth/resend-verification`
  - Auth: `GET /api/auth/me`, `POST /api/auth/change-password`
- **Catalog (16):**
  - Public: `GET /api/books`, `/featured`, `/trending`, `/search`, `/search/suggestions`, `/{id}`, `/{id}/similar`, `/{id}/reviews`, `/{id}/summary`, `GET /api/categories`, `GET /api/banners`
  - Auth: `POST /api/books/scan`, `POST /api/books/{id}/reviews`, `GET /api/books/{id}/pdf`, `GET /api/books/{id}/chapters`, `GET /api/books/{id}/audio/{chapterId}`
- **Users, Library, Stats & Goals (15, auth):**
  - `GET/PATCH /api/users/profile`
  - `GET /api/users/library`, `POST/PUT/DELETE /api/users/library/{bookId}`
  - `GET /api/users/continue-reading`, `POST /api/users/reading-progress` (also rolls `duration_seconds` up into `reading_stats.reading_time_minutes`)
  - `GET/POST /api/users/stats`, `GET /api/users/achievements`, `GET/POST /api/users/goals` (returns computed `current_value` from `reading_stats`), `PATCH/DELETE /api/users/goals/{id}`
- **Devices (2, auth):** `POST /api/users/devices`, `DELETE /api/users/devices/{id}`
- **Borrows (7, auth):** `GET /api/borrows/limits`, `GET /api/borrows/active`, `GET/POST /api/borrows`, `GET /api/borrows/{id}`, `POST /api/borrows/{id}/return`, `POST /api/borrows/{id}/renew`
- **Notifications (7, auth):** `GET /api/notifications`, `GET /api/notifications/unread-count`, `PATCH /api/notifications/{id}/read`, `POST /api/notifications/read-all`, `DELETE /api/notifications/{id}`, `GET/PATCH /api/notifications/preferences`
- **Admin Storage (3, auth + admin):** `POST /api/admin/books/{id}/{cover,pdf,audio}`

---

## Known Spring Boot Bugs to Fix During the Port

1. **Admin authorization:** Enforce `ADMIN` role on `/api/admin/books/{id}/{cover,pdf,audio}` (currently only checks authenticated).
2. **Public suggestions route:** Make `GET /api/books/search/suggestions` public (was accidentally omitted from `permitAll()`).
3. **Return copy count:** Increment `books.available_copies` when returning a physical borrow (currently only updates `book_copies.status = 'available'`).
4. **Borrow limits:** Enforce `max_total_borrows` in addition to physical/digital caps, and treat all non-physical formats (`digital`, `pdf`, `audio`, etc.) as digital when counting active digital borrows.
5. **Book search & filtering:** Fix `GET /api/books/search` to match `title OR author OR isbn` (currently `title AND author`), and apply `format` filtering in SQL before `LIMIT/OFFSET` so pagination and `meta.total` are accurate.
6. **Rate limiting:** Throttle `POST /api/auth/forgot-password` and `POST /api/auth/resend-verification`.
7. **Notification preferences:** Check `notification_preferences` before creating notifications when a user has opted out of a notification type.

---

## Definition of Done

- Clean Laravel Rust project compiling and running in `/home/sethyrung/Projects/personal/worktrees/ebook-backend` on `laravel-rust-port`.
- All migrations and new local seed data run cleanly against PostgreSQL 19.
- All 61 endpoints implemented with the `ApiResponse` envelope and native auth replacing Keycloak.
- Integration/feature tests covering auth flows (register, login, refresh, logout, verify email, forgot/reset/change password), borrow lifecycle + limits, book catalog/search, library/progress/stats/goals, notifications, and admin guards.
- Run PostgreSQL and the API in Compose, with Cloudflare R2 configured through `.env.example`.
