use laravel::config::database::{ConnectionConfig, Database, Source};
use laravel::config::{self, Env};

#[config::section]
fn database(env: &Env) -> Database {
    let mut database = Database::from_env(env);

    database
        .add_connection(
            "postgres",
            ConnectionConfig::new("postgres://postgres@127.0.0.1/laravel"),
        )
        .apply_env(env);

    if let Some(host) = env.get::<String>("EBOOK_DATABASE_HOST")
        && let Some(connection) = database.connections.get_mut(&database.default)
        && let Source::Url(url) = &mut connection.source
    {
        let query_end = url.find('#').unwrap_or(url.len());
        let separator = if url[..query_end].contains('?') { '&' } else { '?' };
        url.insert_str(query_end, &format!("{separator}host={host}"));
    }

    database
}
