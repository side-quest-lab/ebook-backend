use laravel::config::Section;

#[derive(Debug, Clone, Section)]
pub struct Sentry {
    #[env("SENTRY_DSN")]
    pub dsn: Option<String>,
}

#[derive(Debug, Clone, Section)]
pub struct AuthLinks {
    #[env("AUTH_LINKS_WEB_URL")]
    pub web_url: Option<String>,
    #[env("AUTH_LINKS_MOBILE_SCHEME")]
    pub mobile_scheme: Option<String>,
}
