use laravel::auth::{Authenticate, Authenticated, RequestGuard};
use laravel::container::singleton;
use laravel::db;
use laravel::hash::{self, Password};
use laravel::prelude::*;
use laravel::validation::{Valid, Validate};
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};
use sha2::{Digest, Sha256};

use super::envelope::ApiResponse;
use crate::models::User;

const ACCESS_SECONDS: i64 = 900;
const REFRESH_SECONDS: i64 = 2_592_000;

pub(super) fn routes(route: &mut Router) {
    route.prefix("/auth").group(|route| {
        route.post("/register", register);
        route
            .post("/login", login)
            .middleware(laravel::http::middleware::Throttle::per_minute(10).bucket("login"));
        route.post("/refresh", refresh);
        route.post("/logout", logout);
        route.get("/me", me).middleware(Authenticate::via::<BearerSessions>());
        recovery::routes(route);
    });
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct Registration {
    #[serde(alias = "firstName")]
    #[validate(required, max_length(100))]
    first_name: String,
    #[serde(alias = "lastName")]
    #[validate(required, max_length(100))]
    last_name: String,
    #[validate(required, email, max_length(254))]
    email: String,
    #[validate(required, min_length(8))]
    password: Password,
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct Login {
    #[validate(required, email, max_length(254))]
    email: String,
    #[validate(required)]
    password: Password,
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct Refresh {
    #[validate(required, max_length(256))]
    refresh_token: String,
}

#[derive(Serialize)]
struct Account {
    id: String,
    first_name: String,
    last_name: String,
    email: String,
    avatar_url: Option<String>,
    tier: String,
    email_verified: bool,
}

impl From<User> for Account {
    fn from(user: User) -> Self {
        Self {
            id: user.public_id,
            first_name: user.first_name,
            last_name: user.last_name,
            email: user.email,
            avatar_url: user.avatar_url,
            tier: user.tier,
            email_verified: user.email_verified_at.is_some(),
        }
    }
}

#[derive(Serialize)]
struct Tokens {
    access_token: String,
    refresh_token: String,
    expires_in: i64,
    refresh_expires_in: i64,
    token_type: &'static str,
}

impl Tokens {
    fn generate() -> Self {
        Self {
            access_token: laravel::str::random(48),
            refresh_token: laravel::str::random(48),
            expires_in: ACCESS_SECONDS,
            refresh_expires_in: REFRESH_SECONDS,
            token_type: "Bearer",
        }
    }

    async fn store(&self, tx: &mut db::Transaction<'_>, user_id: i64) -> laravel::Result<()> {
        tx.query(
            "INSERT INTO api_sessions (user_id, access_hash, refresh_hash, access_expires_at, refresh_expires_at)
             VALUES ($1, $2, $3, now() + make_interval(secs => $4), now() + make_interval(secs => $5))",
        )
        .bind(user_id)
        .bind(token_hash(&self.access_token))
        .bind(token_hash(&self.refresh_token))
        .bind(ACCESS_SECONDS as f64)
        .bind(REFRESH_SECONDS as f64)
        .statement()
        .await?;
        Ok(())
    }
}

fn token_hash(token: &str) -> String {
    hex::encode(Sha256::digest(token))
}

#[singleton]
pub(super) struct BearerSessions;

impl RequestGuard for BearerSessions {
    type User = User;

    async fn user(&self, request: &Request) -> laravel::Result<Option<User>> {
        let Some(token) = request.bearer_token().filter(|token| token.len() == 48) else {
            return Ok(None);
        };
        let session = db::default_connection()?
            .query("SELECT user_id FROM api_sessions WHERE access_hash = $1 AND access_expires_at > now()")
            .bind(token_hash(token))
            .select_one()
            .await?;

        match session {
            Some(row) => User::find(row.try_get::<u64>("user_id")?).await,
            None => Ok(None),
        }
    }
}

async fn register(Valid(input): Valid<Registration>) -> laravel::Result<ApiResponse> {
    let password = hash::make(&input.password).await?;
    let email = input.email.to_ascii_lowercase();
    let name = format!("{} {}", input.first_name.trim(), input.last_name.trim());
    db::transaction(async move |tx| {
        let account = tx
            .query(
                "INSERT INTO users (name, first_name, last_name, email, password, created_at, updated_at)
                 VALUES ($1, $2, $3, $4, $5, now(), now()) ON CONFLICT DO NOTHING
                 RETURNING id, public_id, first_name, last_name, email",
            )
            .bind(name)
            .bind(input.first_name.trim())
            .bind(input.last_name.trim())
            .bind(email)
            .bind(password.as_ref())
            .select_one()
            .await?;
        let Some(row) = account else {
            return Ok(ApiResponse::error("ERROR", "Email is already registered"));
        };
        let tokens = Tokens::generate();
        tokens.store(tx, row.try_get("id")?).await?;
        let user = Account {
            id: row.try_get("public_id")?,
            first_name: row.try_get("first_name")?,
            last_name: row.try_get("last_name")?,
            email: row.try_get("email")?,
            avatar_url: None,
            tier: "FREE".into(),
            email_verified: false,
        };
        Ok(ApiResponse::success(json!({ "tokens": tokens, "user": user })))
    })
    .await
}

async fn login(Valid(input): Valid<Login>) -> laravel::Result<ApiResponse> {
    let user = db::default_connection()?
        .query("SELECT * FROM users WHERE lower(email) = lower($1)")
        .bind(input.email)
        .select_one_as::<User>()
        .await?;
    let Some(user) = user else {
        hash::make(&input.password).await?;
        return Ok(ApiResponse::error("UNAUTHORIZED", "Invalid email or password"));
    };
    if !hash::check(&input.password, &user.password).await {
        return Ok(ApiResponse::error("UNAUTHORIZED", "Invalid email or password"));
    }
    let tokens = db::transaction(async |tx| {
        let current = tx
            .query("SELECT id FROM users WHERE id = $1 AND password = $2 FOR UPDATE")
            .bind(user.id as i64)
            .bind(user.password.as_ref())
            .select_one()
            .await?;
        let Some(row) = current else {
            return Ok(None);
        };
        let tokens = Tokens::generate();
        tokens.store(tx, row.try_get("id")?).await?;
        Ok(Some(tokens))
    })
    .await?;
    let Some(tokens) = tokens else {
        return Ok(ApiResponse::error("UNAUTHORIZED", "Invalid email or password"));
    };
    Ok(ApiResponse::success(
        json!({ "tokens": tokens, "user": Account::from(user) }),
    ))
}

async fn refresh(Valid(input): Valid<Refresh>) -> laravel::Result<ApiResponse> {
    let tokens = Tokens::generate();
    let updated = db::default_connection()?
        .query(
            "UPDATE api_sessions SET access_hash = $1, refresh_hash = $2,
             access_expires_at = now() + make_interval(secs => $3),
             refresh_expires_at = now() + make_interval(secs => $4)
             WHERE refresh_hash = $5 AND refresh_expires_at > now()",
        )
        .bind(token_hash(&tokens.access_token))
        .bind(token_hash(&tokens.refresh_token))
        .bind(ACCESS_SECONDS as f64)
        .bind(REFRESH_SECONDS as f64)
        .bind(token_hash(&input.refresh_token))
        .statement()
        .await?;
    if updated.rows_affected() == 0 {
        return Ok(ApiResponse::error("UNAUTHORIZED", "Invalid or expired refresh token"));
    }
    Ok(ApiResponse::success(json!(tokens)))
}

async fn logout(Valid(input): Valid<Refresh>) -> laravel::Result<ApiResponse> {
    db::default_connection()?
        .query("DELETE FROM api_sessions WHERE refresh_hash = $1")
        .bind(token_hash(&input.refresh_token))
        .statement()
        .await?;
    Ok(ApiResponse::success(Value::Null))
}

async fn me(Authenticated(user): Authenticated<User>) -> ApiResponse {
    ApiResponse::success(json!(Account::from(user)))
}
mod recovery;
