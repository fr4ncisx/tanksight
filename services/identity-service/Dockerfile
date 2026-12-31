FROM eclipse-temurin:25-jdk@sha256:a3004be8af9de358fb952d3535a3c3475d16d32430b9dff29f91a6fb8f9c8677 AS jvm-builder
WORKDIR /workspace
COPY mvnw pom.xml ./
COPY .mvn ./.mvn
RUN --mount=type=cache,id=m2-cache,sharing=locked,target=/root/.m2 chmod +x mvnw && ./mvnw -B dependency:go-offline
COPY src ./src
RUN --mount=type=cache,id=m2-cache,sharing=locked,target=/root/.m2 ./mvnw -B package -DskipTests && mv target/identity-service-*.jar target/app.jar

FROM eclipse-temurin:25-jre@sha256:daac5882d913911e9e6a8636545b89fa774963a97a2f18f57825d288246ff15a AS jvm
WORKDIR /app
COPY --from=jvm-builder /workspace/target/app.jar /app/app.jar
RUN printf '#!/bin/sh\nif [ "${1:-}" = "--healthcheck" ]; then exec java -Xmx32m -XX:TieredStopAtLevel=1 -jar /app/app.jar --healthcheck; fi\nexec java -XX:MaxRAMPercentage=65.0 -jar /app/app.jar "$@"\n' > /app/application \
    && chmod 0444 /app/app.jar \
    && chmod 0555 /app/application
USER 1000:1000
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --retries=10 --start-period=30s CMD ["/app/application", "--healthcheck"]
ENTRYPOINT ["/app/application"]

FROM ghcr.io/graalvm/native-image-community:25@sha256:0d936f32bb8acb5bc60c41b33e05f064d7a6aaf36b726538296c54949bd4a3c0 AS native-builder
WORKDIR /workspace
COPY mvnw pom.xml ./
COPY .mvn ./.mvn
RUN --mount=type=cache,id=m2-cache,sharing=locked,target=/root/.m2 chmod +x mvnw && ./mvnw -B dependency:go-offline
COPY src ./src
RUN --mount=type=cache,id=m2-cache,sharing=locked,target=/root/.m2 CONSUL_HOST=127.0.0.1 CONSUL_PORT=8500 REDIS_HOST=127.0.0.1 REDIS_PORT=6379 COOKIE_SECURE=true JWT_ACCESS_TTL_SECONDS=900 JWT_REFRESH_TTL_SECONDS=604800 VERIFICATION_TOKEN_TTL_SECONDS=600 MAX_PAGE_SIZE=100 IDENTITY_MOCK_ADAPTERS_ENABLED=true IDENTITY_DEMO_SEED_ENABLED=true ARGON2_SALT_LENGTH=16 ARGON2_HASH_LENGTH=32 ARGON2_PARALLELISM=1 ARGON2_MEMORY_KB=16384 ARGON2_ITERATIONS=2 LOGIN_LOCKOUT_MAX_ATTEMPTS=10 LOGIN_LOCKOUT_WINDOW_SECONDS=300 INTERNAL_SERVICE_TOKEN=build-placeholder-token-32-chars-min ./mvnw -B -Pnative native:compile -DskipTests

FROM gcr.io/distroless/java-base-debian13:nonroot@sha256:9fee44b53353491f3e2cf4ff8197132f9232ecc41f450026d6f1556ca66434e4 AS native
WORKDIR /app
COPY --from=native-builder /workspace/target/application /app/application
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --retries=10 --start-period=30s CMD ["/app/application", "--healthcheck"]
ENTRYPOINT ["/app/application"]
