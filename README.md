# P39 Sports League Management

[![CI](https://github.com/Bienvee3/SportsLeagueManagement/actions/workflows/ci.yml/badge.svg)](https://github.com/Bienvee3/SportsLeagueManagement/actions/workflows/ci.yml)

**Rapid Development of Java Applications Using Programming Frameworks**  
Algebra Bernays University — Academic Year 2026/2027  
**Student:** Doalto Cavada Bienvenido  

---

## 🌐 Live deployment

**https://sportsleaguemanagement.onrender.com** — hosted on Render (Docker, free plan) with a managed PostgreSQL database on Neon.

* **Cold start:** the free Render instance sleeps after about 15 minutes without traffic; the first request afterwards can take a minute or more while the JVM starts. The Neon database also suspends when idle, so the first query after a pause is slower.
* **Health check:** `GET /actuator/health` (public, status only). REST API docs: `/swagger-ui`.
* **Deploying:** `render.yaml` describes the service (a Render Blueprint); every commit to `main` redeploys. Secrets (database credentials, user passwords, `GEMINI_API_KEY`) live only in the Render dashboard.
* **AI cost guard:** at most `app.ai.max-calls-per-hour` (30) paid AI calls per hour for the whole application; beyond that the chronicle endpoints answer `429`.
* **Demo accounts:** one per role (`ADMIN`, `OFFICIAL`, `VIEWER`); credentials are handed to the examiner with the submission and are not stored in the repository.

## 📌 Project Overview

A robust multi-tier web application designed to manage sports leagues, schedules, match events, dynamic standings, and historical result corrections with full audit logging and AI-assisted match report generation.

### Aggregate Structure

$$\text{League} \longrightarrow \text{Season} \longrightarrow \text{Round} \longrightarrow \text{Fixture} \longrightarrow \text{Team} \quad \text{and} \quad \text{Fixture} \longrightarrow \text{MatchEvent}$$

### Advanced Requirements

1. **Round-Robin Fixture Generation**: Home/away balance algorithm with no team playing twice in the same round.
2. **Dynamic Standings with Configurable Tie-Breaks**: the table is always derived from the finished fixtures (never stored). Points come first; teams level on points are separated by the league's own ordered list of criteria (`TieBreak`, stored per league, V12): goal difference, goals scored, wins, head-to-head points, head-to-head goal difference. The default order is goal difference, goals scored, head-to-head points, head-to-head goal difference. An administrator changes it on the league page (`PUT /api/leagues/{id}/tie-breaks`); because nothing is stored, a result corrected weeks later is recomputed with the same order.
3. **Audited Result Corrections**: Retroactive score correction recalculating affected standings with an immutable audit trail (`ResultAudit`).
4. **AI Match Reports**: Bilingual (English & Croatian) fact-strict match chronicles generated via Ports & Adapters architecture.

---

## 🛠️ Technology Stack

* **Language & Runtime**: Java 25 LTS
* **Framework**: Spring Boot 4.1
* **Persistence & ORM**: Spring Data JPA over Hibernate 7
* **Database**: PostgreSQL 17 (managed locally with Docker Compose)
* **Migrations**: Flyway (`validate` mode in production)
* **Connection Pool**: HikariCP, sized per environment: 5 connections in production (a free managed PostgreSQL allows few connections; 5 serve the web threads and the 2 Quartz workers without exhausting it), `connection-timeout` 20 s so a saturated pool fails fast instead of hanging requests, `max-lifetime` 20 min so connections are recycled before an idle cut-off by the platform, `open-in-view: false` so a connection is held only inside a service transaction (the AI call runs between two short transactions for the same reason)
* **Security**: Spring Security 7 (Form Login, CSRF, BCrypt, 3 distinct roles: `ADMIN`, `OFFICIAL`, `VIEWER`)
* **Frontend**: Thymeleaf with layout dialect, Bean Validation, POST-Redirect-GET, and i18n
* **API Documentation**: OpenAPI 3.x with SpringDoc
* **Testing**: JUnit 6, Mockito, Testcontainers, JaCoCo ($\ge 80\%$ service line coverage)

---

## 🚀 Getting Started

### Prerequisites

* JDK 25 installed and on `PATH` — [Microsoft Build of OpenJDK 25](https://learn.microsoft.com/en-us/java/openjdk/download)
* [Docker Desktop](https://www.docker.com/products/docker-desktop/) installed and running

---

### 1 — First-time setup: create your `.env` file

Copy the example and fill in your values:

```bash
copy .env.example .env
```

Edit `.env` — the minimum required (use strong, unique values; the database password is shared by
`docker compose` and the application):

```env
ADMIN_USERNAME=admin
ADMIN_PASSWORD=choose-a-strong-password
SPRING_DATASOURCE_PASSWORD=choose-a-strong-db-password
```

Optional: `OFFICIAL_USERNAME`/`OFFICIAL_PASSWORD`, `VIEWER_USERNAME`/`VIEWER_PASSWORD` (accounts created at
startup when absent) and `GEMINI_API_KEY` (real AI chronicles).

> `.env` is in `.gitignore` and is **never committed**. Keep your credentials there.

---

### 2 — Start the database

```powershell
docker compose up -d postgres
```

This starts a PostgreSQL 17 container reachable only from this machine (`127.0.0.1:5432`).
Compose creates the database user with the `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD`
from your `.env`; it refuses to start if the password is not set.
Flyway runs all migrations automatically on first app start.

> **Changing the DB password later:** Postgres only reads `POSTGRES_PASSWORD` when it first initialises
> the data volume. If the `postgres_data` volume already exists it keeps the **old** password, so either
> reset the data with `docker compose down -v` (deletes all data), or change it in place:
> `docker exec -it sports_league_postgres psql -U league_admin -d sports_league_db`, then `\password league_admin`,
> and put the same value in `.env`.

---

### 3 — Start the application

**Windows (PowerShell) — recommended:**

```powershell
.\run.ps1
```

This script loads your `.env` automatically and starts the app.  
If PowerShell blocks scripts, run this once first:

```powershell
Set-ExecutionPolicy -Scope CurrentUser -ExecutionPolicy RemoteSigned
```

**Alternative (CMD):**

```cmd
set ADMIN_USERNAME=admin
set ADMIN_PASSWORD=choose-a-strong-password
set SPRING_DATASOURCE_PASSWORD=choose-a-strong-db-password
mvnw.cmd spring-boot:run
```

---

### 4 — Open in browser

| URL | Description |
|---|---|
| `http://localhost:8080/login` | Login page |
| `http://localhost:8080/` | Dashboard |
| `http://localhost:8080/leagues` | League management |
| `http://localhost:8080/teams` | Team management |
| `http://localhost:8080/swagger-ui` | REST API (Swagger UI) |
| `http://localhost:8080/api-docs` | OpenAPI JSON |

Log in with the `ADMIN_USERNAME` / `ADMIN_PASSWORD` you set in `.env`.

---

### 5 — Stop the application

Press `Ctrl+C` in the terminal where the app is running.

---

### 6 — Stop the containers

```powershell
docker compose down
```

> To also **delete all data** (full reset): `docker compose down -v`

---

### Alternative — run everything in Docker

`docker compose up --build` builds the image from the `Dockerfile` (multi-stage, JRE-only, non-root) and starts
the application together with PostgreSQL, using the `prod` profile and the variables of your `.env`
(`ADMIN_USERNAME`, `ADMIN_PASSWORD`, `SPRING_DATASOURCE_PASSWORD` are required). The app is then on
`http://localhost:8080`. Set `SPRING_AI_MODEL_CHAT=none` in `.env` to run without the AI provider.

---

### Running Tests

```powershell
# Whole test suite, on a real PostgreSQL 17 container started by Testcontainers (Docker must be running)
.\mvnw.cmd test
```

Continuous integration (`.github/workflows/ci.yml`) runs `mvnw verify` (with the JaCoCo gate) and a Docker build on
every push; the tests start their own PostgreSQL container, and GitHub's runners include Docker.

---

### Scheduled jobs

Two Quartz jobs run on a JDBC job store (tables created by Flyway V11, cluster mode, so two instances
never fire the same job twice). Cron expressions and the grace period are in `application.yml` under `app.jobs`.

| Job | Default | What it does |
|---|---|---|
| `roundLifecycle` (domain) | every 5 minutes | Starts a round when one of its matches kicks off and completes it once every match is finished or cancelled |
| `overdueFixtures` | every hour | Logs a warning for matches still SCHEDULED more than 3 hours after their kick-off time |

### Health check

`GET /actuator/health` is public and returns only the status and the names of its health groups
(`{"groups":["liveness","readiness"],"status":"UP"}`), no component details; no other actuator endpoint is exposed.

---

## ✅ Requirements map

| Area | Where it is | Evidence |
|---|---|---|
| Layered web app, constructor injection, Thymeleaf screens with validation and PRG | `web/view`, `application/service`, `templates/` | `docs/ARCHITECTURE.md`; full CRUD for leagues, teams, seasons, rounds and matches (edit forms included) |
| Spring Security, three roles, BCrypt, CSRF, method security | `infrastructure/security`, `@PreAuthorize` on controllers **and** services | `SecurityAccessTest`, `ServiceAuthorizationTest` |
| PostgreSQL + Flyway, pool justified | `db/migration` V1–V12, `application.yml` | pool paragraph above; every database test runs on PostgreSQL 17 via Testcontainers |
| Hibernate relations, lazy loading, N+1 fixed and measured | `domain/model`, `JpaFixtureRepository` | `docs/performance.md` (19 statements to 1) |
| REST with DTOs, ProblemDetail, paging and sorting | `web/api`, `PageQuery` | `/swagger-ui`; 200/201/204/400/403/404/409/422/429/503 |
| Tests and coverage | `src/test` | `docs/jacoco/README.md` (service layer above 95 %) |
| i18n EN/HR including validation messages, dates and numbers | `i18n/*.properties`, `DisplayFormats` | `ValidationMessagesTest`, language switch persists in a cookie |
| AI match report, EN/HR, verified against the data | `domain/ai`, `infrastructure/ai` | `docs/adr/003-ai-integration.md`, `docs/ai-evaluation.md` (12 live cases), `docs/ai-usage.md` |
| Scheduled jobs | `infrastructure/scheduling` | Quartz on a JDBC store (V11) |
| Docker, CI, public deployment | `Dockerfile`, `docker-compose.yml`, `.github/workflows/ci.yml`, `render.yaml` | live URL above |

## Known limitations

* **AI quota:** the free Gemini tier allows 20 requests per day per model; when it is used up, generating or translating a chronicle answers 503, and a missing translation falls back to the original language with a note. The in-memory limiter (`app.ai.max-calls-per-hour`) is per instance and resets on restart.
* **AI facts:** the validator checks scorelines, leaked notes and length, not adjectives or motives; see `docs/ai-evaluation.md`.
* **Head-to-head with three or more tied teams** is applied pairwise, which is not always transitive; it matches the usual two-team case.
* **Paging** covers the lists that can grow (teams, leagues, seasons of a league, finished matches of a season); rounds, squads and the matches of one round are bounded by the model and returned whole.
* **Free hosting:** cold starts of a minute or more; the database suspends when idle.
* **Not covered by tests:** the real HTTP call to Gemini, and most of the Thymeleaf controllers line by line (slice tests plus manual browser checks).

## Next steps

* Re-run the AI evaluation after any change of model or prompt and keep the table in `docs/ai-evaluation.md` current.
* A distributed rate limiter for the AI calls if the application runs on more than one instance.
* Transitive head-to-head mini-league for groups of three or more tied teams.

## 📖 Architecture Decision Records (ADRs)

* [ADR 001: Relational Persistence Model with PostgreSQL, Spring Data JPA, and Flyway](docs/adr/001-persistence-model.md)
* [ADR 002: Value objects as Java records with JPA attribute converters](docs/adr/002-value-objects.md)
* [ADR 003: AI match chronicles behind a port, verified before they are shown](docs/adr/003-ai-integration.md)
* [AI evaluation: 12 live cases](docs/ai-evaluation.md) · [AI usage while building the project](docs/ai-usage.md)
* [Architecture overview](docs/ARCHITECTURE.md) · [Performance: N+1 before and after](docs/performance.md) · [Test coverage](docs/jacoco/README.md)
* [Development Guidelines & Clean Code Standards](docs/development-guidelines.md)