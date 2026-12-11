FROM rust:1.100.1-bookworm AS build
WORKDIR /app
COPY . .
RUN --mount=type=cache,target=/usr/local/cargo/registry \
    --mount=type=cache,target=/app/target \
    cargo build --release --locked && install -m 755 target/release/ebook-backend /usr/local/bin/ebook-backend

FROM debian:bookworm-slim
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates curl \
    && rm -rf /var/lib/apt/lists/* \
    && install -d -o 65532 -g 65532 /app/storage/app /app/storage/logs
WORKDIR /app
COPY --from=build /usr/local/bin/ebook-backend /usr/local/bin/ebook-backend
USER 65532:65532
CMD ["ebook-backend"]
