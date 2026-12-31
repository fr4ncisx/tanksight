![TankSight Logo](assets/logo.svg)

# TankSight

**Potable water monitoring and citizen service portal for Santo Tomé**

Independent, non-official demo microservices platform for tracking water tanks and cisterns on an interactive map, inspecting aggregate network flow, and managing resident complaints end to end using simulated telemetry and a mock customer registry.

[![License](https://img.shields.io/badge/License-Apache%202.0-blue?style=flat-square)](LICENSE)
[![Java 25](https://img.shields.io/badge/Java-25%20LTS%20%7C%20GraalVM%20Native-0f3b66?style=flat-square)](services/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.1-6db33f?style=flat-square)](services/)
[![React 19](https://img.shields.io/badge/React-19.3%20%2B%20TypeScript%205.9-0f766e?style=flat-square)](frontend/)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind%20CSS-4.3-06b6d4?style=flat-square)](frontend/)
[![Bun](https://img.shields.io/badge/Bun-1.5-fbf0df?style=flat-square)](package.json)

**[Preview](#preview)** · **[Quickstart](#quickstart)** · **[Features](#features)** · **[Tech Stack](#tech-stack)** · **[GraalVM Native](#graalvm-native)** · **[Architecture](#architecture)** · **[Configuration](#configuration)** · **[Troubleshooting](#troubleshooting)**

---

## Preview

![TankSight Asymmetric Bento Overview](assets/bento.png)

> **Note:** Light-mode bento overview capturing the public portal, maps, flow metrics, registration, role consoles, and legal views. Product UI copy is localized in Spanish (`es-AR`).

---

## Table of Contents

- [Preview](#preview)
- [Quickstart](#quickstart)
- [Features](#features)
- [Tech Stack](#tech-stack)
- [GraalVM Native](#graalvm-native)
- [Architecture](#architecture)
- [Configuration](#configuration)
- [Troubleshooting](#troubleshooting)

---

## Quickstart

Prerequisites: Docker Desktop or Docker Engine running, and Bun installed on `PATH`.

**1. Start or verify the local stack from the repo root**

```powershell
bun run dev
```

`dev.ts` checks running containers, recovers missing or unhealthy services, validates `.env`, local TLS certificates in `infra/certs/`, `compose.yaml`, and ports `80`/`443`, then runs HTTPS healthchecks. `BUILD_TARGET=jvm` is the default for fast local iteration; see [GraalVM Native](#graalvm-native) to build native images.

**2. Open the portal**

Browse to `https://tanksight.localhost` and accept the local self-signed HTTPS certificate.

**3. Sign in with local sample accounts**

| Role | Email | Default Password | `.env` Variable | Route |
| :--- | :--- | :--- | :--- | :--- |
| Resident (`CITIZEN`) | `citizen@tanksight.localhost` | `change_me_demo_citizen` | `DEMO_CITIZEN_PASSWORD` | `/citizen` |
| Operator (`OPERATOR`) | `operator@tanksight.localhost` | `change_me_demo_operator` | `DEMO_OPERATOR_PASSWORD` | `/operator` |
| Field Crew (`CREW`) | `crew@tanksight.localhost` | `change_me_demo_crew` | `DEMO_CREW_PASSWORD` | `/crew` |
| Admin (`ADMIN`) | `admin@tanksight.localhost` | `change_me_demo_admin` | `DEMO_ADMIN_PASSWORD` | `/admin` |

> **Note:** Sample accounts are seeded only on the first startup of `identity-service`. After changing passwords in `.env`, run `bun run reset` and `bun run dev`.

**4. Test self-service registration (`/accounts`)**

Two-stage lookup reads `seeds/identity-mock.seed.json`. Available sample records:

| DNI | Full Name | Birth Date | Customer Number |
| :--- | :--- | :--- | :--- |
| `32444555` | `Martin Gomez` | `1991-09-25` | `10000102` |
| `35777888` | `Carla Benitez` | `1995-01-18` | `10000103` |
| `28999000` | `Roberto Diaz` | `1982-11-03` | `10000104` |
| `40123456` | `Sofia Morales` | `1999-06-30` | `10000105` |

Customer number `10000101` (DNI `30111222`) is already linked to `citizen@tanksight.localhost` and triggers the duplicate-account recovery prompt.

**5. Common commands**

```powershell
bun run build
bun run logs -- realtime-service api-gateway
bun run check
bun run down
bun run reset
```

> **Warning:** `bun run reset` deletes local Docker volumes, including created complaints, registered users, and database state.

---

## Features

| Feature | Description |
| :--- | :--- |
| Public portal (`/`) | Overview with Aqueduct Desvío Arijón inflow, city outflow KPI, interactive Leaflet map with distinct tower and cistern pins, and sector status list. |
| Frosted-glass navigation | Sticky navbar with translucent blur styling, sliding active indicator, horizontal view transitions, and light/OLED dark mode toggle. |
| Cuts and alerts (`/cuts`) | Active alerts separated from scheduled maintenance cuts with direct links to each sector on the map. |
| Flow metrics (`/flows`) | Citywide inflow and outflow charts (`24h`, `7d`, `30d`), hover/touch time chips, and per-tank flow table. |
| Sector coverage | Reference coverage polygons (`Ord. 2662/08`, excluding `Ejército Argentino`). Tank levels, volumes, and ETA stay private to operations. |
| Two-stage registration (`/accounts`) | Customer number lookup with invoice guide, masked pre-fill, duplicate recovery prompt, and optional neighborhood picker. |
| Resident portal (`/citizen`) | Home address status, sector notice bell, complaint submission form, and paginated history. |
| Operations console (`/operator`) | Internal tank levels, alert triage, scheduled cuts management, complaint review, and crew dispatch. |
| Field crew (`/crew`) | Work-order inbox with sector, address, description, and intervention notes on resolution. |
| Administration (`/admin`) | Telemetry scenario presets, alert rules, user directory, and complaint category settings. |
| Legal and transparency (`/privacy`, `/terms`, `/transparency`) | Plain-language data disclosure, terms of use, and geographic source transparency with sliding tabs. |
| Edge security and resilience | `HttpOnly; Secure; SameSite=Strict` JWT cookies, CSRF double-submit (including `/api/v1/auth/refresh`), fail-closed Redis denylist, atomic Redis Lua rate limiting (`8` route buckets, RFC 9457 `429`/`503`), and per-route reactive circuit breakers. |

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| Backend | Java `25 LTS`, Spring Boot `4.2.1`, Spring Cloud `2026.0.1` (`gateway-server-webflux`, `consul-discovery`), Spring Data JDBC (`JdbcClient`), Flyway, Jedis |
| Build and runtime | GraalVM CE `25.0.2` (multi-target Dockerfiles: `jvm` on `eclipse-temurin:25-jre`, `native` on `gcr.io/distroless/java-base-debian13:nonroot`), Maven Wrapper `3.9.11` |
| Frontend | React `19.3`, TypeScript `5.9`, Vite `6.4`, Tailwind CSS `4.3`, TanStack Query `5`, React Router `7`, Leaflet `1.9`, Recharts `3`, `Public Sans`, `JetBrains Mono` |
| Testing and QA | JUnit 5, ArchUnit `1.5.1`, Testcontainers, JaCoCo `0.8.15`, Spotless `3.12.0`, Bun test with coverage gate, Playwright `1.66`, `@axe-core/playwright` |
| Tooling and web server | Bun `1.5` (independent `bun.lock` in root and `frontend/`), Nginx `1.30.9-alpine` |
| Edge and messaging | Traefik `v3.8.3`, Consul `2.1.1`, Apache Kafka KRaft `4.4.0` |
| Data stores | PostgreSQL `18.7` + PostGIS `3.7.0` + TimescaleDB `2.32.3`, Redis `8.12.2` |

---

## GraalVM Native

All 8 microservices compile to distroless native binaries with `--no-fallback` and boot healthy under Docker Compose.

| Service | Compile Time | Binary Size | Active RAM |
| :--- | :--- | :--- | :--- |
| `api-gateway` | `192.3 s` | `227.7 MiB` | `197.2 MiB` |
| `identity-service` | `183.4 s` | `191.0 MiB` | `206.5 MiB` |
| `network-service` | `196.8 s` | `221.1 MiB` | `148.1 MiB` |
| `telemetry-service` | `195.6 s` | `221.1 MiB` | `160.1 MiB` |
| `simulator-service` | `129.0 s` | `143.2 MiB` | `141.0 MiB` |
| `alerting-service` | `197.0 s` | `221.1 MiB` | `165.9 MiB` |
| `realtime-service` | `235.8 s` | `283.0 MiB` | `112.8 MiB` |
| `complaints-service` | `193.7 s` | `221.1 MiB` | `151.8 MiB` |

Combined RAM across the 8 native services was `~964 MiB` at idle and `1,283.4 MiB` after the Playwright E2E suite. Allocate at least `12 GB` RAM on the Docker host when building sequentially:

```bash
BUILD_TARGET=native docker compose --env-file .env.example up -d --build --wait
```

```powershell
$env:BUILD_TARGET = 'native'; docker compose --env-file .env.example up -d --build --wait
```

---

## Architecture

| Path | Responsibility |
| :--- | :--- |
| `compose.yaml` | 14 containers across segmented bridge networks (`edge_net`, `app_net`, `data_net`) with read-only root filesystems, non-root execution, capability drops, and healthchecks. Only Traefik binds `127.0.0.1:80` and `127.0.0.1:443`. |
| `compose.prod.yaml` | Single-node VPS overlay with Traefik v3, Let's Encrypt HTTP-01 TLS, filtered JSON access logs, and internal-path blocking. |
| `package.json` / `dev.ts` | Root Bun scripts and launcher with container state detection, HTTPS healthchecks, and diagnostics. |
| `frontend/` | React `19.3` + TypeScript `5.9` + Tailwind CSS `4.3` SPA, unit tests (`frontend/tests/`), and Playwright E2E specs (`frontend/e2e/`). |
| `services/api-gateway/` | WebFlux edge router, RS256 cookie JWT validation, CSRF double-submit, Redis denylist, Lua rate limiting, and circuit breakers. |
| `services/identity-service/` | Auth sessions, Argon2id hashing, login lockout, customer lookup, RBAC users, and mock registry adapter. |
| `services/network-service/` | PostGIS topology (6 tanks/cisterns, 6 sectors, supply sources, scheduled cuts) and outbox publisher. |
| `services/telemetry-service/` | TimescaleDB ingestion (`telemetry_readings`, `telemetry_flow_1m`), retention policies, flow queries, and outbox publisher. |
| `services/simulator-service/` | Demo-only scheduled hydraulic simulator and incident presets (`SIMULATOR_SCHEDULER_ENABLED=false` outside demo mode). |
| `services/alerting-service/` | Rule engine, hysteresis, deduplication by `(scopeType, scopeId, ruleType)`, DLT handling, and outbox publisher. |
| `services/realtime-service/` | Kafka consumer hub, Redis snapshot cache, and bounded SSE streams. |
| `services/complaints-service/` | Complaints lifecycle, crew assignments, intervention notes, bounded pagination, and outbox publisher. |
| `infra/` | Traefik configs, local certificate mount, multi-DB Postgres init script, and helper scripts. |
| `seeds/` | Reference Santo Tomé topology (`Ord. 2662/08`), mock registry, and complaint categories. |
| `contracts/` | OpenAPI v1 specifications and event contract definitions. |

---

## Configuration

Settings load from `.env` (auto-copied from `.env.example` on first `bun run dev`).

### Runtime and Resource Limits

| Variable | Default | Description |
| :--- | :--- | :--- |
| `BUILD_TARGET` | `jvm` | Dockerfile target: `jvm` or `native`. |
| `DEFAULT_CPU_LIMIT` | `6.0` | Per-service vCPU cap. |
| `IDENTITY_MEM_LIMIT` | `768M` | Memory cap for `identity-service`. |
| `POSTGRES_MEM_LIMIT` | `768M` | Memory cap for PostgreSQL/PostGIS/TimescaleDB. |
| `KAFKA_MEM_LIMIT` | `896M` | Memory cap for Kafka KRaft. |
| `<SERVICE>_MEM_LIMIT` | `64M` to `896M` | Per-service memory cap; see `.env.example`. |

### Rate Limiting, Circuit Breaker, and Retention

| Variable | Default | Description |
| :--- | :--- | :--- |
| `ACME_EMAIL` | `ops@example.invalid` | Let's Encrypt contact email for `compose.prod.yaml`. |
| `AUTH_RATE_LIMIT_MAX_REQUESTS` | `30` | `/api/v1/auth/*` requests per IP per `60 s`. |
| `AUTH_SESSION_RATE_LIMIT_MAX_REQUESTS` | `120` | `/me`, `/refresh`, and `/logout` requests per IP per `60 s`. |
| `LOGIN_LOCKOUT_MAX_ATTEMPTS` | `10` | Failed logins before `300 s` Redis lockout. |
| `PUBLIC_RATE_LIMIT_MAX_REQUESTS` | `300` | `GET /api/v1/public/*` limit per IP per `60 s` (fail-open if Redis is down). |
| `CITIZEN_WRITE_RATE_LIMIT_MAX_REQUESTS` | `20` | Complaint write limit per IP per `60 s`. |
| `CITIZEN_READ_RATE_LIMIT_MAX_REQUESTS` | `180` | Resident read limit per IP per `60 s`. |
| `OPERATOR_RATE_LIMIT_MAX_REQUESTS` | `300` | Operator route limit per IP per `60 s`. |
| `CREW_RATE_LIMIT_MAX_REQUESTS` | `180` | Field crew route limit per IP per `60 s`. |
| `ADMIN_RATE_LIMIT_MAX_REQUESTS` | `180` | Admin route limit per IP per `60 s`. |
| `CIRCUIT_BREAKER_FAILURE_THRESHOLD` | `5` | Consecutive upstream errors before opening a route circuit. |
| `CIRCUIT_BREAKER_OPEN_DURATION_SECONDS` | `30` | Open cooldown before a half-open probe. |
| `CIRCUIT_BREAKER_HALF_OPEN_SUCCESS_THRESHOLD` | `2` | Healthy probes required to close the circuit. |
| `OUTBOX_RETENTION_DAYS` | `7` | Hourly cleanup window for published outbox rows. |

> **Note:** TimescaleDB retention policies expire `telemetry_readings` after `30 days` and `telemetry_flow_1m` after `90 days`.

### Single-Node VPS Deployment

Recommended minimum: `4 vCPU`, `8 GB RAM` (`jvm`) or `4 GB RAM` runtime with prebuilt `native` images, `40 GB SSD`, Docker Engine, DNS `A` record, and ports `80`/`443` open.

1. Generate RSA JWT keys and initialize `infra/traefik/acme/acme.json`:

```sh
./infra/scripts/generate-prod-secrets.sh
```

2. Copy `.env.example` to `.env`, replace every `change_me_*` placeholder, and set `APP_ENV=prod`, `APP_DOMAIN`, `ACME_EMAIL`, `CORS_ALLOWED_ORIGINS`, `VITE_SITE_URL`, and `JWT_ISSUER` (services fail fast in `prod` if placeholders or `localhost` remain).
3. Launch with the VPS overlay:

```sh
docker compose -f compose.yaml -f compose.prod.yaml --env-file .env up -d --build --wait
```

4. Schedule daily PostgreSQL backups (7-day rotation):

```sh
./infra/scripts/backup-postgres.sh
```

### Verification Commands

```powershell
docker compose --env-file .env.example config --quiet
docker compose -f compose.yaml -f compose.prod.yaml --env-file .env.example config --quiet
cd frontend && bun run lint && bun run typecheck && bun run test:coverage && bun run build
cd frontend && bun --env-file ../.env.example run test:e2e
```

---

## Troubleshooting

| Problem | Fix |
| :--- | :--- |
| `Docker Engine / Docker Desktop is not running` | Start Docker Desktop and wait until the engine is healthy before running `bun run dev`. |
| Ports `80` or `443` are already in use | Stop the process bound to `80`/`443` and re-run `bun run dev`. |
| Missing local certificates | Confirm `tanksight.crt`, `tanksight.key`, `jwt-private.pem`, and `jwt-public.pem` exist in `infra/certs/` (or run `infra/scripts/generate-local-certs.ps1`). |
| Browser TLS warning on `tanksight.localhost` | Accept the self-signed certificate in your browser for local QA. |
| Only Traefik exposes ports | Expected; internal services and databases stay isolated inside private Docker networks. |
| Code changes are not reflected | Rebuild affected images with `bun run build`. |
| Need a clean seed database | Run `bun run reset` followed by `bun run dev`. |
