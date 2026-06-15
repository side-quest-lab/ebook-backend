# Build stage
FROM gradle:9.4-jdk25-alpine AS build
WORKDIR /app

# Copy Gradle wrapper and build files first for better caching
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle

# Make wrapper executable and download dependencies (cached layer)
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon

# Copy source code
COPY src ./src

# Build jar (skip tests; run them in CI)
RUN ./gradlew bootJar --no-daemon -x test

# Runtime stage
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

# Create non-root user
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# Copy the generated jar with a stable name
COPY --from=build /app/build/libs/backend-0.0.1-SNAPSHOT.jar app.jar

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:${SERVER_PORT}/api/ping >/dev/null 2>&1

ENTRYPOINT ["java", "--enable-native-access=ALL-UNNAMED", "-jar", "app.jar"]
