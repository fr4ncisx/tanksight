FROM eclipse-temurin:25-jdk@sha256:a3004be8af9de358fb952d3535a3c3475d16d32430b9dff29f91a6fb8f9c8677 AS jvm-builder
WORKDIR /workspace
COPY mvnw pom.xml ./
COPY .mvn ./.mvn
RUN --mount=type=cache,id=m2-cache,sharing=locked,target=/root/.m2 chmod +x mvnw && ./mvnw -B dependency:go-offline
COPY src ./src
RUN --mount=type=cache,id=m2-cache,sharing=locked,target=/root/.m2 ./mvnw -B package -DskipTests && mv target/api-gateway-*.jar target/app.jar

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
RUN --mount=type=cache,id=m2-cache,sharing=locked,target=/root/.m2 AUTH_RATE_LIMIT_MAX_REQUESTS=30 AUTH_RATE_LIMIT_WINDOW_SECONDS=60 AUTH_SESSION_RATE_LIMIT_MAX_REQUESTS=120 AUTH_SESSION_RATE_LIMIT_WINDOW_SECONDS=60 PUBLIC_RATE_LIMIT_MAX_REQUESTS=300 PUBLIC_RATE_LIMIT_WINDOW_SECONDS=60 CITIZEN_WRITE_RATE_LIMIT_MAX_REQUESTS=20 CITIZEN_WRITE_RATE_LIMIT_WINDOW_SECONDS=60 TRUSTED_PROXY_CIDRS=127.0.0.1/32 ./mvnw -B -Pnative native:compile -DskipTests

FROM gcr.io/distroless/java-base-debian13:nonroot@sha256:9fee44b53353491f3e2cf4ff8197132f9232ecc41f450026d6f1556ca66434e4 AS native
WORKDIR /app
COPY --from=native-builder /workspace/target/application /app/application
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --retries=10 --start-period=30s CMD ["/app/application", "--healthcheck"]
ENTRYPOINT ["/app/application"]
