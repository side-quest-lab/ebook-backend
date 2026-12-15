use laravel::auth::{Authenticatable, RememberToken};
use laravel::db::Transaction;
use laravel::hash::PasswordHash;
use laravel::model::{Faker, IntoCreate, create, factory, model};
use laravel::time::Timestamp;

#[model]
#[derive(Authenticatable)]
pub struct User {
    pub id: u64,
    pub public_id: String,
    pub name: String,
    pub first_name: String,
    pub last_name: String,
    pub email: String,
    pub avatar_url: Option<String>,
    pub tier: String,
    pub role: String,
    pub email_verified_at: Option<Timestamp>,
    #[serde(skip)]
    pub password: PasswordHash,
    #[serde(skip)]
    pub remember_token: Option<RememberToken>,
    pub created_at: Timestamp,
    pub updated_at: Timestamp,
}

impl User {
    pub(crate) async fn lock_for_update(&self, tx: &mut Transaction<'_>) -> laravel::Result<()> {
        tx.query("SELECT id FROM users WHERE id = $1 FOR UPDATE")
            .bind(self.id as i64)
            .select_one()
            .await?;
        Ok(())
    }
}

#[factory(User)]
pub struct UserFactory;

impl UserFactory {
    fn definition(fake: &mut Faker) -> impl IntoCreate<User> {
        create!(User {
            public_id: fake.uuid().to_string(),
            name: fake.name(),
            first_name: fake.first_name(),
            last_name: fake.last_name(),
            email: fake.unique().email(),
            tier: "FREE",
            role: "USER",
            email_verified_at: laravel::now(),
            password: "password",
        })
    }

    pub fn unverified(self) -> Self {
        self.state(|user, _| user.email_verified_at(None::<Timestamp>))
    }
}
