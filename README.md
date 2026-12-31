![TankSight Logo](assets/logo.svg)

# TankSight

**Potable water monitoring and citizen service portal for local communities**

Independent demo platform designed to help cities keep residents informed about their water network and speed up daily service response. One place connects the public status map, flow trends, scheduled cuts, resident complaints, operator dispatch, and field crew updates.

[![License](https://img.shields.io/badge/License-Apache%202.0-blue?style=flat-square)](LICENSE)
[![Java 25](https://img.shields.io/badge/Java-25%20LTS%20%7C%20GraalVM%20Native-0f3b66?style=flat-square)](services/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.1-6db33f?style=flat-square)](services/)
[![React 19](https://img.shields.io/badge/React-19.3%20%2B%20TypeScript%205.9-0f766e?style=flat-square)](frontend/)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind%20CSS-4.3-06b6d4?style=flat-square)](frontend/)
[![Bun](https://img.shields.io/badge/Bun-1.5-fbf0df?style=flat-square)](package.json)

**[Preview](#preview)** · **[Why TankSight](#why-tanksight)** · **[Quickstart](#quickstart)** · **[Features](#features)** · **[Tech Stack](#tech-stack)** · **[Native Builds](#native-builds)** · **[Project Layout](#project-layout)** · **[Configuration](#configuration)** · **[Troubleshooting](#troubleshooting)** · **[License](#license)**

---

## Preview

### Public Portal & Map (`/`)

![TankSight Public Portal and Map](assets/preview/public-portal.webp)

### Flow Charts (`/flows`)

![TankSight Network Flow Charts](assets/preview/flows.webp)

### Cuts & Active Alerts (`/cuts`)

![TankSight Cuts and Active Alerts](assets/preview/cuts.webp)

### Two-Stage Account Signup (`/accounts`)

![TankSight Two-Stage Account Signup](assets/preview/accounts.webp)

### Operations Console (`/operator`)

![TankSight Operations Console](assets/preview/operator.webp)

### Resident Portal (`/citizen`)

![TankSight Resident Portal](assets/preview/citizen.webp)

### Mobile Layout (`390 px`)

![TankSight Mobile Public and Resident Views](assets/preview/mobile-pair.webp)

> **Note:** Light-mode screenshots at full width so text stays readable directly in the README. The app interface is in Spanish (`es-AR`). Additional views cover sign-in (`/access`), field crew work orders (`/crew`), admin tools (`/admin`), and legal/transparency pages (`/privacy`, `/terms`, `/transparency`).

---

## Table of Contents

- [Preview](#preview)
- [Why TankSight](#why-tanksight)
- [Quickstart](#quickstart)
- [Features](#features)
- [Tech Stack](#tech-stack)
- [Native Builds](#native-builds)
- [Project Layout](#project-layout)
- [Configuration](#configuration)
- [Troubleshooting](#troubleshooting)
- [License](#license)

---

## Why TankSight

In many mid-sized cities, residents learn about low water pressure, tank faults, or maintenance cuts only after their taps run dry. Utility teams often rely on scattered phone calls, social posts, and spreadsheets to track incidents and coordinate field crews.

TankSight models how a modern civic platform can close that gap for everyone across the service area:

| Who benefits | How TankSight helps |
| :--- | :--- |
| Residents | See at a glance if their neighborhood is operating normally, spot scheduled maintenance cuts early, inspect network flow trends, and submit complaints with clear status tracking. |
| Operations teams | Catch abnormal conditions sooner, monitor private tank levels behind staff sign-in, organize incoming complaints by sector, publish scheduled cuts, and dispatch crews in seconds. |
| Field crews | Receive focused, mobile-ready work orders with exact street address, sector, resident description, and quick resolution notes instead of verbal handoffs. |
| Civic trust & privacy | Publish useful public status without exposing sensitive tank volumes, recovery estimates, or personal resident records. Legal and transparency pages explain every data boundary in plain language. |

---

## Quickstart

Install Docker Engine (or Docker Desktop) and Bun, then run from the repo root.

**1. Start the local stack**

```powershell
bun run dev
```

The launcher creates `.env` from `.env.example` if needed, checks local certificates and ports `80`/`443`, starts any missing containers, and waits until every service is healthy.

**2. Open the portal**

Go to `https://tanksight.localhost` and accept the local self-signed certificate.

**3. Sign in with sample accounts**

| Role | Email | Default Password | `.env` Variable | Route |
| :--- | :--- | :--- | :--- | :--- |
| Resident | `citizen@tanksight.localhost` | `change_me_demo_citizen` | `DEMO_CITIZEN_PASSWORD` | `/citizen` |
| Operator | `operator@tanksight.localhost` | `change_me_demo_operator` | `DEMO_OPERATOR_PASSWORD` | `/operator` |
| Field Crew | `crew@tanksight.localhost` | `change_me_demo_crew` | `DEMO_CREW_PASSWORD` | `/crew` |
| Admin | `admin@tanksight.localhost` | `change_me_demo_admin` | `DEMO_ADMIN_PASSWORD` | `/admin` |

> **Note:** Sample accounts are created only on the first startup. If you change those passwords in `.env`, run `bun run reset` and then `bun run dev`.

**4. Try account signup**

Open `/accounts` and test lookup with any sample record from the mock registry in `seeds/`:

| DNI | Full Name | Birth Date | Customer Number |
| :--- | :--- | :--- | :--- |
| `32444555` | `Martin Gomez` | `1991-09-25` | `10000102` |
| `35777888` | `Carla Benitez` | `1995-01-18` | `10000103` |
| `28999000` | `Roberto Diaz` | `1982-11-03` | `10000104` |
| `40123456` | `Sofia Morales` | `1999-06-30` | `10000105` |

Customer number `10000101` (DNI `30111222`) already belongs to `citizen@tanksight.localhost` and shows the account recovery prompt.

**5. Day-to-day commands**

```powershell
bun run build
bun run logs -- realtime-service api-gateway
bun run check
bun run down
bun run reset
```

> **Warning:** `bun run reset` wipes local Docker volumes, including saved complaints, accounts, and database data.

---

## Features

| Area | What it does |
| :--- | :--- |
| Public overview (`/`) | Displays main aqueduct inflow, citywide outflow, an interactive map of tanks and cisterns, and sector status. |
| Navigation & themes | Sticky frosted-glass top bar with smooth view transitions and a light/dark (OLED) toggle. |
| Cuts & alerts (`/cuts`) | Separates active alerts from scheduled maintenance cuts with direct links to each sector on the map. |
| Flow charts (`/flows`) | Shows citywide inflow and outflow (`24h`, `7d`, `30d`) with hover/touch time lookup and a per-tank summary table. |
| Sector coverage | Highlights reference service areas on the map while keeping internal tank levels, volumes, and ETA private to staff. |
| Resident signup (`/accounts`) | Two-step flow with customer-number lookup, invoice guide, masked pre-fill, duplicate recovery, and optional neighborhood picker. |
| Resident portal (`/citizen`) | Shows home address status, sector notices, a complaint form, and paginated complaint history. |
| Operations console (`/operator`) | Gives staff tank levels, alert handling, scheduled cuts management, complaint review, and crew dispatch. |
| Field crew view (`/crew`) | Lists assigned work orders with sector, address, description, and optional notes when closing a task. |
| Admin console (`/admin`) | Lets admins switch simulated scenarios, edit alert rules, manage users, and configure complaint categories. |
| Legal & transparency (`/privacy`, `/terms`, `/transparency`) | Plain-language summary of what data is public vs private, terms of use, and map data sources. |
| Built-in protection | Protected cookie sessions, request verification on changes, login lockout, per-route rate limits, revoked-session checks, and automatic upstream circuit breakers. |

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| Backend | Java `25 LTS`, Spring Boot `4.2.1`, Spring Cloud `2026.0.1`, Spring Data JDBC, Flyway, Jedis |
| Build & runtime | GraalVM CE `25.0.2` (supports both `jvm` on Eclipse Temurin `25` and `native` distroless images), Maven Wrapper `3.9.11` |
| Frontend | React `19.3`, TypeScript `5.9`, Vite `6.4`, Tailwind CSS `4.3`, TanStack Query `5`, React Router `7`, Leaflet `1.9`, Recharts `3`, `Public Sans`, `JetBrains Mono` |
| Testing | JUnit 5, ArchUnit `1.5.1`, Testcontainers (real PostgreSQL, TimescaleDB, Redis, and Kafka — no H2 or in-memory DBs), JaCoCo `0.8.15`, Spotless `3.12.0`, Bun test, Playwright `1.66`, `@axe-core/playwright` |
| Tooling & web server | Bun `1.5`, Nginx `1.30.9-alpine` |
| Proxy & messaging | Traefik `v3.8.3`, Consul `2.1.1`, Apache Kafka `4.4.0` |
| Databases & cache | PostgreSQL `18.7` + PostGIS `3.7.0` + TimescaleDB `2.32.3`, Redis `8.12.2` |

---

## Native Builds

Local development defaults to standard JVM images for faster rebuilds. All 8 backend services also compile cleanly to GraalVM native binaries and run healthy inside Docker Compose.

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

Combined RAM across the 8 native services measured `~964 MiB` at idle and `1,283.4 MiB` after running the browser test suite. Plan for at least `12 GB` RAM on the Docker host when compiling sequentially:

```bash
BUILD_TARGET=native docker compose --env-file .env.example up -d --build --wait
```

```powershell
$env:BUILD_TARGET = 'native'; docker compose --env-file .env.example up -d --build --wait
```

---

## Project Layout

| Path | Role |
| :--- | :--- |
| `compose.yaml` | Runs all 14 containers on isolated private networks. Only Traefik exposes local ports `80` and `443`. |
| `compose.prod.yaml` | Optional single-server setup with automatic HTTPS certificates and stricter access logging. |
| `package.json` / `dev.ts` | Root launcher scripts, healthchecks, and container diagnostics. |
| `frontend/` | Web application, unit tests (`frontend/tests/`), and end-to-end browser tests (`frontend/e2e/`). |
| `services/api-gateway/` | Entry point that handles routing, session checks, rate limits, and circuit breakers. |
| `services/identity-service/` | Accounts, sign-in, lockout protection, customer lookup, and role management. |
| `services/network-service/` | Map data for the 6 tanks/cisterns, 6 service sectors, water sources, and scheduled cuts. |
| `services/telemetry-service/` | Stores flow readings, handles retention cleanup, and serves chart data. |
| `services/simulator-service/` | Demo-only generator for simulated water readings and incident presets. |
| `services/alerting-service/` | Watches incoming readings, prevents duplicate alerts, and publishes alert updates. |
| `services/realtime-service/` | Streams live status updates to open browser sessions. |
| `services/complaints-service/` | Manages resident complaints, crew assignments, and resolution notes. |
| `infra/` | Reverse proxy configs, local certificate folder, database init script, and helper scripts. |
| `seeds/` | Sample network topology, mock customer registry, and complaint categories. |
| `contracts/` | OpenAPI specifications and event schemas. |

---

## Configuration

Settings load from `.env` (auto-created from `.env.example` on the first `bun run dev`). See `.env.example` for the full list of per-service variables.

### Key Settings

| Variable | Default | Purpose |
| :--- | :--- | :--- |
| `BUILD_TARGET` | `jvm` | Choose `jvm` for fast local rebuilds or `native` for GraalVM binaries. |
| `DEFAULT_CPU_LIMIT` | `6.0` | Maximum vCPUs per container. |
| `<SERVICE>_MEM_LIMIT` | `64M` to `896M` | Memory limit per service (higher for Postgres, Kafka, and Identity). |
| `ACME_EMAIL` | `ops@example.invalid` | Contact email used for HTTPS certificates in `compose.prod.yaml`. |
| `AUTH_RATE_LIMIT_MAX_REQUESTS` | `30` | Login and signup requests allowed per IP every `60 s`. |
| `LOGIN_LOCKOUT_MAX_ATTEMPTS` | `10` | Failed logins before a `300 s` temporary lockout. |
| `PUBLIC_RATE_LIMIT_MAX_REQUESTS` | `300` | Public read requests allowed per IP every `60 s`. |
| `CIRCUIT_BREAKER_FAILURE_THRESHOLD` | `5` | Consecutive upstream failures before pausing traffic to a route. |
| `OUTBOX_RETENTION_DAYS` | `7` | Days to keep published event records before cleanup. |

> **Note:** Raw telemetry readings expire automatically after `30 days`, and 1-minute summaries expire after `90 days`.

### Single-Server Deployment

Minimum recommended host: `4 vCPU`, `8 GB RAM` (`jvm`) or `4 GB RAM` runtime with prebuilt `native` images, `40 GB SSD`, Docker Engine, a domain pointing to the server, and ports `80`/`443` open.

**1. Generate signing keys and certificate storage**

```sh
./infra/scripts/generate-prod-secrets.sh
```

**2. Update `.env` for production**

Copy `.env.example` to `.env`, replace every `change_me_*` value, and set `APP_ENV=prod`, `APP_DOMAIN`, `ACME_EMAIL`, `CORS_ALLOWED_ORIGINS`, `VITE_SITE_URL`, and `JWT_ISSUER`. Services refuse to start in `prod` if placeholders or `localhost` remain.

**3. Start the stack**

```sh
docker compose -f compose.yaml -f compose.prod.yaml --env-file .env up -d --build --wait
```

**4. Back up databases daily (keeps 7 days)**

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
| Docker is not running | Start Docker Desktop and wait until it is ready, then run `bun run dev`. |
| Ports `80` or `443` are busy | Stop the program using those ports and re-run `bun run dev`. |
| Missing local certificates | Check that `tanksight.crt`, `tanksight.key`, `jwt-private.pem`, and `jwt-public.pem` exist in `infra/certs/`, or run `infra/scripts/generate-local-certs.ps1`. |
| Browser warns about HTTPS on localhost | Accept the self-signed local certificate in your browser. |
| Only Traefik shows open ports | Expected — internal services and databases stay private behind the proxy. |
| Changes do not show up | Rebuild the affected service images with `bun run build`. |
| Want fresh sample data | Run `bun run reset`, then `bun run dev`. |

---

## License

Released under the [Apache License 2.0](LICENSE).
