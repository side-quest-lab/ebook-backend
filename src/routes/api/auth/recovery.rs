use laravel::auth::{Authenticate, Authenticated, RequestGuard};
use laravel::config::config;
use laravel::db;
use laravel::hash::{self, Password};
use laravel::http::middleware::Throttle;
use laravel::mail::{self, Mailable, Message};
use laravel::prelude::*;
use laravel::validation::{Valid, Validate};
use serde::Deserialize;
use serde_json::Value;

use super::{BearerSessions, token_hash};
use crate::config::services::AuthLinks;
use crate::models::User;
use crate::routes::api::envelope::ApiResponse;

pub(super) fn routes(route: &mut Router) {
    route
        .post("/forgot-password", forgot)
        .middleware(Throttle::per_minute(4).bucket("forgot-password"));
    route
        .post("/resend-verification", resend)
        .middleware(Throttle::per_minute(4).bucket("resend-verification"));
    route
        .post("/reset-password", reset)
        .middleware(Throttle::per_minute(10).bucket("reset-password"));
    route.post("/verify-email", verify);
    route
        .post("/change-password", change)
        .middleware(Authenticate::via::<BearerSessions>());
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct EmailInput {
    #[validate(required, email, max_length(254))]
    email: String,
}

#[laravel::query]
struct Platform {
    platform: Option<String>,
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct ResetInput {
    #[validate(required, max_length(256))]
    token: String,
    #[serde(alias = "newPassword")]
    #[validate(required, min_length(8))]
    new_password: Password,
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct VerifyInput {
    #[validate(required, max_length(256))]
    token: String,
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct ChangeInput {
    #[serde(alias = "oldPassword")]
    #[validate(required)]
    old_password: Password,
    #[serde(alias = "newPassword")]
    #[validate(required, min_length(8))]
    new_password: Password,
}

#[derive(Clone, Copy)]
enum Action {
    Reset,
    Verify,
}

impl Action {
    fn path(self) -> &'static str {
        match self {
            Self::Reset => "reset-password",
            Self::Verify => "verify-email",
        }
    }

    fn link(self, base: &str, mobile: bool, token: &str) -> String {
        if mobile {
            format!("{base}{}?token={token}", self.path())
        } else {
            format!("{}/{}?token={token}", base.trim_end_matches('/'), self.path())
        }
    }
}

struct ActionEmail {
    action: Action,
    link: String,
}

impl Mailable for ActionEmail {
    fn build(&self) -> laravel::Result<Message> {
        let (subject, template, placeholder) = match self.action {
            Action::Reset => (
                "Reset your E-Library password",
                include_str!("../../../../resources/mail/password-reset-email.html"),
                "{{resetLink}}",
            ),
            Action::Verify => (
                "Verify your E-Library email",
                include_str!("../../../../resources/mail/verify-email.html"),
                "{{verifyLink}}",
            ),
        };
        let link = self
            .link
            .replace('&', "&amp;")
            .replace('"', "&quot;")
            .replace('<', "&lt;")
            .replace('>', "&gt;");
        Ok(Message::new()
            .subject(subject)
            .html(template.replace(placeholder, &link)))
    }
}

async fn issue(email: String, action: Action, mobile: bool) -> laravel::Result<ApiResponse> {
    let settings = config();
    let links = settings.get::<AuthLinks>();
    let base = links.and_then(|links| {
        if mobile {
            links.mobile_scheme.as_deref()
        } else {
            links.web_url.as_deref()
        }
    });
    let base = base
        .filter(|base| !base.is_empty())
        .ok_or_else(|| std::io::Error::other("Auth link URL is missing from configuration"))?;
    let token = laravel::str::random(48);
    let hours = match action {
        Action::Reset => 1,
        Action::Verify => 24,
    };
    let email = email.to_ascii_lowercase();
    let inserted = db::default_connection()?
        .query(
            "INSERT INTO account_action_tokens (user_id, purpose, token_hash, expires_at)
             SELECT id, $1, $2, now() + make_interval(hours => $3) FROM users
             WHERE lower(email) = lower($4) AND ($1 <> 'verify-email' OR email_verified_at IS NULL)
             ON CONFLICT (user_id, purpose) DO UPDATE SET
             token_hash = EXCLUDED.token_hash, expires_at = EXCLUDED.expires_at",
        )
        .bind(action.path())
        .bind(token_hash(&token))
        .bind(hours)
        .bind(&email)
        .statement()
        .await?;
    if inserted.rows_affected() > 0 {
        let link = action.link(base, mobile, &token);
        if mail::to(email).send(ActionEmail { action, link }).await.is_err() {
            tracing::warn!(action = action.path(), "Account action email could not be delivered");
        }
    }
    Ok(ApiResponse::success(Value::Null))
}

async fn forgot(Query(platform): Query<Platform>, Valid(input): Valid<EmailInput>) -> laravel::Result<ApiResponse> {
    let mobile = platform
        .platform
        .is_some_and(|platform| platform.eq_ignore_ascii_case("mobile"));
    issue(input.email, Action::Reset, mobile).await
}

async fn resend(mut request: Request) -> laravel::Result<ApiResponse> {
    let email = if request.bearer_token().is_some() {
        let Some(user) = BearerSessions.user(&request).await? else {
            return Ok(ApiResponse::error("UNAUTHORIZED", "Unauthorized"));
        };
        user.email
    } else {
        request.load_input().await?;
        request.validate::<EmailInput>().await?.email
    };
    issue(email, Action::Verify, false).await
}

async fn verify(Valid(input): Valid<VerifyInput>) -> laravel::Result<ApiResponse> {
    let updated = db::default_connection()?
        .query(
            "WITH consumed AS (
                DELETE FROM account_action_tokens
                WHERE purpose = 'verify-email' AND token_hash = $1 AND expires_at > now()
                RETURNING user_id
            )
            UPDATE users SET email_verified_at = now(), updated_at = now() FROM consumed
            WHERE users.id = consumed.user_id",
        )
        .bind(token_hash(&input.token))
        .statement()
        .await?;
    Ok(action_result(updated.rows_affected()))
}

async fn reset(Valid(input): Valid<ResetInput>) -> laravel::Result<ApiResponse> {
    let password = hash::make(&input.new_password).await?;
    db::transaction(async move |tx| {
        let updated = tx
            .query(
                "WITH consumed AS (
                    DELETE FROM account_action_tokens
                    WHERE purpose = 'reset-password' AND token_hash = $1 AND expires_at > now()
                    RETURNING user_id
                )
                UPDATE users SET password = $2, updated_at = now() FROM consumed
                WHERE users.id = consumed.user_id RETURNING users.id",
            )
            .bind(token_hash(&input.token))
            .bind(password.as_ref())
            .select_one()
            .await?;
        if let Some(row) = updated {
            revoke_sessions(tx, row.try_get("id")?).await?;
            Ok(action_result(1))
        } else {
            Ok(action_result(0))
        }
    })
    .await
}

async fn change(
    Authenticated(user): Authenticated<User>,
    Valid(input): Valid<ChangeInput>,
) -> laravel::Result<ApiResponse> {
    if user.email_verified_at.is_none() {
        return Ok(ApiResponse::error(
            "EMAIL_NOT_VERIFIED",
            "Email address is not verified",
        ));
    }
    if !hash::check(&input.old_password, &user.password).await {
        return Ok(ApiResponse::error("UNAUTHORIZED", "Incorrect password"));
    }
    let password = hash::make(&input.new_password).await?;
    db::transaction(async move |tx| {
        let id = user.id as i64;
        let updated = tx
            .query("UPDATE users SET password = $1, updated_at = now() WHERE id = $2 AND password = $3")
            .bind(password.as_ref())
            .bind(id)
            .bind(user.password.as_ref())
            .statement()
            .await?;
        if updated.rows_affected() == 0 {
            return Ok(ApiResponse::error("UNAUTHORIZED", "Incorrect password"));
        }
        revoke_sessions(tx, id).await?;
        Ok(ApiResponse::success(Value::Null))
    })
    .await
}

async fn revoke_sessions(tx: &mut db::Transaction<'_>, user_id: i64) -> laravel::Result<()> {
    tx.query("DELETE FROM api_sessions WHERE user_id = $1")
        .bind(user_id)
        .statement()
        .await?;
    Ok(())
}

fn action_result(updated: u64) -> ApiResponse {
    if updated == 0 {
        ApiResponse::error("UNAUTHORIZED", "Invalid or expired token")
    } else {
        ApiResponse::success(Value::Null)
    }
}

#[cfg(test)]
mod tests {
    use super::Action;

    #[test]
    fn account_links_use_the_configured_client_and_route() {
        assert_eq!(
            Action::Reset.link("elibrary://", true, "token"),
            "elibrary://reset-password?token=token"
        );
        assert_eq!(
            Action::Verify.link("https://example.test/account/", false, "token"),
            "https://example.test/account/verify-email?token=token"
        );
    }
}
