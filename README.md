# E-Book Backend API

Spring Boot backend for the E-Library mobile app. This service acts as a BFF between the Flutter app and Keycloak.

## Prerequisites

- Java 25
- Docker and Docker Compose
- A local `.env` file based on `.env.example`

## Environment setup

1. Copy `.env.example` to `.env` in the repository root.
2. Fill in the Keycloak, PostgreSQL, and API values you want to use locally.
3. Make sure the values match your local ports and database names before starting the stack.

The application reads its runtime configuration from environment variables such as:

- `SERVER_PORT`
- `SPRING_R2DBC_URL`, `SPRING_R2DBC_USERNAME`, `SPRING_R2DBC_PASSWORD`
- `SPRING_FLYWAY_URL`, `SPRING_FLYWAY_USER`, `SPRING_FLYWAY_PASSWORD`
- `SPRING_CORS_ALLOWED_ORIGINS`
- `KEYCLOAK_AUTH_SERVER_URL`, `KEYCLOAK_USERNAME`, `KEYCLOAK_PASSWORD`
- `KEYCLOAK_REALM`, `KEYCLOAK_RESOURCE`, `KEYCLOAK_CREDENTIALS_SECRET`

## Run with Docker Compose

Start the full stack:

```bash
docker compose up --build
```

This starts:

- PostgreSQL on `5432`
- Keycloak on the port defined by `KC_HOSTNAME_PORT` in `.env`
- The API on `SERVER_PORT`

## Run locally

If you only want to run the API locally, make sure PostgreSQL and Keycloak are already available, then start the app with:

```bash
./gradlew bootRun
```

## Useful commands

```bash
./gradlew build
./gradlew test
```

## Useful URLs

- API: `http://localhost:8000` by default
- Keycloak: `http://localhost:8080` by default
- API docs: `/swagger-ui/index.html`
- Health check: `/api/ping`
