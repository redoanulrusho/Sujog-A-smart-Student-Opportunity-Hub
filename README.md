# Sujog: Smart Student Opportunity Hub (with Bangla OCR)

Sujog (সুযোগ, means "opportunity") is a web app where students can find scholarships, internships,
fellowships and beginner friendly open-source issues in one place. Every listing is checked by a
moderator before students see it.

For a logged in student, each listing shows a match score and an eligibility checklist based on their
profile. Students can save listings, track where they are with each application, and get reminders
before deadlines. Contributors can add listings by typing them in, by uploading a photo of a notice
(Bangla or English, read with OCR), or by importing "good first issue" issues from GitHub.

This is our project for **CSE 3220 (Software Engineering Lab)**, KUET.

**Team**

| Name | Roll |
| --- | --- |
| Mahabubul Alam | 2207001 |
| Redoanul Karim | 2207014 |
| Abdul Ahad | 2207018 |

**Live links**

- Render: https://sujog.onrender.com
- Railway (second platform): https://sujog-production.up.railway.app

Both are on free plans. The Render one can take about a minute to open if nobody used it for a while.

**Tech used:** Java 21, Spring Boot 3.4, Spring Security (JWT + BCrypt), Spring Data JPA, PostgreSQL 16,
Flyway, React 18 with Vite, Docker, GitHub Actions, Render, Railway, Prometheus and Grafana.

## Contents

1. [Running it](#running-it)
2. [Architecture](#architecture)
3. [Database (ER diagram)](#database)
4. [API endpoints](#api-endpoints)
5. [Security and roles](#security-and-roles)
6. [Design patterns](#design-patterns)
7. [Testing](#testing)
8. [Git workflow](#git-workflow)
9. [CI/CD](#cicd)
10. [Deploying on Render](#deploying-on-render)
11. [Deploying on Railway](#deploying-on-railway)
12. [Docker VM (optional)](#docker-vm-optional)
13. [Monitoring](#monitoring)

## Running it

You need Docker Desktop (or Docker Engine with Compose).

```bash
cp .env.example .env
docker compose up --build
```

Then open http://localhost:8090. The first time it starts it fills the database with some demo
listings and four accounts. They all use the password you put in `SUJOG_SEED_PASSWORD`.

| Role | Email |
| --- | --- |
| Student | student@sujog.dev |
| Contributor | contributor@sujog.dev |
| Moderator | moderator@sujog.dev |
| Admin | admin@sujog.dev |

We don't keep any passwords or keys in the code. Everything comes from environment variables in
`.env` (which is git-ignored), and Compose won't start if a required one is missing.

| Variable | What it's for |
| --- | --- |
| `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Postgres database name and login |
| `SUJOG_JWT_SECRET` | Key for signing login tokens (32+ characters) |
| `SUJOG_CORS_ORIGINS` | Which browser origins can call the API |
| `SUJOG_SEED`, `SUJOG_SEED_PASSWORD` | Demo data. Leave the password empty to skip it |
| `GITHUB_TOKEN` | Optional, only raises GitHub's rate limit for issue import |
| `GRAFANA_ADMIN_PASSWORD` | Grafana login, only needed with the monitoring profile |
| `APP_PORT` | Port for the site on your machine (8090 by default) |

To run without Docker (for development), start a local Postgres first, then:

```bash
cd backend && DB_PASSWORD=... SUJOG_JWT_SECRET=... SUJOG_SEED_PASSWORD=... mvn spring-boot:run
cd frontend && npm install && npm run dev
```

For OCR you also need Tesseract with Bangla and English data
(`apt install tesseract-ocr tesseract-ocr-ben`). The Docker images already have it.

## Architecture

```mermaid
flowchart LR
    U[Browser] -->|HTTPS| N[Nginx<br/>React 18 SPA]
    N -->|/api/*| B[Spring Boot API<br/>Java 21]
    B -->|JPA / Flyway| D[(PostgreSQL 16)]
    B -->|CLI| T[Tesseract OCR<br/>ben + eng]
    B -->|REST| G[GitHub REST API]
    S[Scheduler<br/>daily 06:00 Dhaka] --> B
    P[Prometheus] -->|/actuator/prometheus| B
    GF[Grafana] --> P
```

The backend is split into layers like this:

```mermaid
flowchart TB
    C[Controllers<br/>web/] --> SV[Services<br/>service/]
    SV --> R[Repositories<br/>repository/]
    R --> E[JPA entities<br/>domain/]
    SV --> M[Matching strategies<br/>match/]
    SV --> ST[Moderation states<br/>state/]
    SV --> I[Ingestion pipeline<br/>ingestion/]
    I --> A[Adapters<br/>adapter/ocr, adapter/github]
    SV -. events .-> L[Listeners<br/>event/] --> NT[NotificationService]
    F[JwtAuthFilter + SecurityConfig<br/>security/] --> C
    X[ApiExceptionHandler<br/>web/error/] -. errors .- C
```

When running locally, Nginx serves the React site and forwards `/api` to the backend. On Render and
Railway we use the root `Dockerfile` instead, which puts the React build inside the Spring Boot jar,
so a single container serves both.

## Database

There are 8 tables. Flyway creates them from the scripts in
`backend/src/main/resources/db/migration` (V1 for the base schema, V2 for the skills tables).

```mermaid
erDiagram
    USERS ||--|| STUDENT_PROFILES : "has (1:1)"
    USERS ||--o{ OPPORTUNITIES : "creates (1:M)"
    USERS ||--o{ SAVED_OPPORTUNITIES : "saves (1:M)"
    OPPORTUNITIES ||--o{ SAVED_OPPORTUNITIES : "is saved in (1:M)"
    USERS ||--o{ NOTIFICATIONS : "receives (1:M)"
    OPPORTUNITIES ||--o{ OPPORTUNITY_SKILLS : ""
    SKILLS ||--o{ OPPORTUNITY_SKILLS : "asked for by (M:M)"
    STUDENT_PROFILES ||--o{ PROFILE_SKILLS : ""
    SKILLS ||--o{ PROFILE_SKILLS : "held by (M:M)"

    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash "BCrypt"
        varchar full_name
        varchar role "STUDENT, CONTRIBUTOR, MODERATOR, ADMIN"
        boolean enabled
    }
    STUDENT_PROFILES {
        bigint user_id PK,FK
        varchar university
        varchar department
        varchar level
        numeric cgpa
        text interests
    }
    OPPORTUNITIES {
        bigint id PK
        varchar title
        varchar organization
        varchar type "SCHOLARSHIP, INTERNSHIP, FELLOWSHIP, OPEN_SOURCE"
        date deadline
        numeric min_cgpa
        varchar status "SUBMITTED, VERIFIED, PUBLISHED, EXPIRED"
        varchar source "MANUAL, OCR, GITHUB"
        bigint created_by FK
    }
    SAVED_OPPORTUNITIES {
        bigint id PK
        bigint user_id FK
        bigint opportunity_id FK
        varchar status "SAVED ... ACCEPTED"
        text notes
    }
    NOTIFICATIONS {
        bigint id PK
        bigint user_id FK
        varchar type
        varchar title
        boolean is_read
    }
    SKILLS {
        bigint id PK
        varchar name UK
    }
    OPPORTUNITY_SKILLS {
        bigint opportunity_id PK,FK
        bigint skill_id PK,FK
    }
    PROFILE_SKILLS {
        bigint user_id PK,FK
        bigint skill_id PK,FK
    }
```

| Relationship | Type | How it's mapped in JPA |
| --- | --- | --- |
| User - StudentProfile | 1:1 | same primary key (`user_id`) |
| User - Opportunity (creator) | 1:M | `@ManyToOne createdBy` on Opportunity |
| User / Opportunity - SavedOpportunity | 1:M | `@ManyToOne` on SavedOpportunity |
| User - Notification | 1:M | `user_id` foreign key |
| Opportunity - Skill | M:M | `@ManyToMany` with join table `opportunity_skills` |
| StudentProfile - Skill | M:M | `@ManyToMany` with join table `profile_skills` |

We also keep the skills as plain text on each listing and profile, because Postgres builds the
full-text search columns from that text. `SkillService` keeps the text and the join tables in sync.

About Bangla search: Postgres doesn't have a Bangla text-search config, so for Bangla words we fall
back to substring matching with a `pg_trgm` index. English uses normal ranked full-text search.

## API endpoints

Everything is under `/api` and uses JSON. Errors always come back in the same format from our
`ApiExceptionHandler`: `{timestamp, status, error, message, fields?}`.

| Method | Path | Who can use it | What it does | Success |
| --- | --- | --- | --- | --- |
| POST | `/auth/register` | Anyone | Create an account (student or contributor) | 201 |
| POST | `/auth/login` | Anyone | Log in, returns a JWT | 200 |
| GET | `/auth/me` | Logged in | Current user | 200 |
| GET | `/opportunities?q=&type=&page=&size=` | Anyone | Search published listings | 200 |
| GET | `/opportunities/closing-soon` | Anyone | Listings with deadlines in the next 30 days | 200 |
| GET | `/opportunities/{id}` | Anyone* | One listing, with match score if logged in | 200 |
| GET | `/opportunities/mine` | Contributor+ | Listings I submitted | 200 |
| POST | `/opportunities` | Contributor+ | Submit a listing (starts as SUBMITTED) | 201 |
| PUT | `/opportunities/{id}` | Contributor+ | Edit (own while still SUBMITTED, moderators can edit any) | 200 |
| DELETE | `/opportunities/{id}` | Contributor+ | Delete (same rule as edit) | 204 |
| POST | `/opportunities/ocr` | Contributor+ | Read a notice image into a draft, doesn't save | 200 |
| POST | `/opportunities/github/import` | Contributor+ | Import beginner issues from GitHub | 200 |
| GET | `/skills` | Anyone | All skills with how often they're used | 200 |
| GET | `/skills/{id}` | Anyone | One skill | 200 |
| POST | `/skills` | Moderator+ | Add a skill | 201 |
| PUT | `/skills/{id}` | Moderator+ | Rename a skill | 200 |
| DELETE | `/skills/{id}` | Moderator+ | Delete a skill | 204 |
| GET | `/profile` | Logged in | My profile | 200 |
| PUT | `/profile` | Logged in | Update my profile | 200 |
| GET | `/saved` | Logged in | My saved listings | 200 |
| PUT | `/saved/{opportunityId}` | Logged in | Save a listing | 200 |
| PATCH | `/saved/{opportunityId}` | Logged in | Change status or notes | 200 |
| DELETE | `/saved/{opportunityId}` | Logged in | Unsave | 204 |
| GET | `/notifications` | Logged in | My notifications | 200 |
| POST | `/notifications/{id}/read`, `/notifications/read-all` | Logged in | Mark as read | 204 |
| GET | `/moderation?status=` | Moderator+ | Moderation queue | 200 |
| POST | `/moderation/{id}/transition` | Moderator+ | VERIFY, PUBLISH or EXPIRE a listing | 200 |
| GET | `/admin/stats` | Admin | Site stats | 200 |
| GET | `/admin/users` | Admin | All users | 200 |
| PATCH | `/admin/users/{id}/role`, `/admin/users/{id}/enabled` | Admin | Change role, suspend or unsuspend | 200 |
| POST | `/admin/maintenance/run` | Admin | Run the daily expiry/reminder job now | 200 |
| GET | `/meta/overview` | Anyone | Numbers for the home page | 200 |

\* Listings that aren't published give 404, except for the person who made them and moderators.

Error codes we use: 400 (validation), 401 (not logged in / bad token), 403 (role not allowed),
404, 405, 409 (conflict or a moderation step that isn't allowed) and 422 (publishing something
whose deadline already passed).

CRUD is done for three main entities: Opportunity, Skill and SavedOpportunity. There are 9
controllers in total.

## Security and roles

- We use Spring Security with JWT. `JwtAuthFilter` checks the token on every request.
  Passwords are hashed with BCrypt (strength 11).
- Logout just removes the token on the frontend. Tokens expire after 12 hours anyway.
- Roles: `STUDENT`, `CONTRIBUTOR`, `MODERATOR`, `ADMIN`. When you register you can only pick
  student or contributor. Only an admin can make someone a moderator or admin.
- Access is restricted in two ways: URL rules in `SecurityConfig`, and `@PreAuthorize` on the
  controller methods (for example `hasRole('ADMIN')`). Some services also check that you own the
  thing you're editing.
- No token or a bad token gives 401. Logged in but wrong role gives 403.
- The GitHub token is only ever sent to the GitHub API, never to anything else.

## Design patterns

| Pattern | Where we used it | Why |
| --- | --- | --- |
| Adapter | `OcrEngine` / `TesseractCliAdapter`, `GithubClient` / `GithubRestAdapter` | OCR and GitHub are outside systems. With an interface in front we can swap them or mock them in tests |
| Template Method | `IngestionTemplate.ingest()` with `OcrDocumentIngestion` and `GithubIssueIngestion` | Both imports follow the same steps (validate, extract, parse, finish), only the details differ |
| Strategy | `MatchStrategy` (skills, department, level, CGPA, interests), combined in `MatchingService` | Adding a new matching rule is just one new class |
| Observer | Events like `OpportunityPublished` and their listeners | Notifications are sent without the moderation code knowing about them |
| State | `SubmittedState`, `VerifiedState`, `PublishedState`, `ExpiredState` | Each state decides what can happen next, so a listing can't skip a step |
| Repository / DTO | Spring Data repositories, records in `dto/Dtos.java` | Keeps database entities separate from what the API returns |

## Testing

```bash
cd backend
mvn test      # unit tests
mvn verify    # unit + integration tests
```

| Type | Tools | Test classes | Number of tests |
| --- | --- | --- | --- |
| Unit (services and logic) | JUnit 5, Mockito, AssertJ | `AuthServiceTest`, `OpportunityServiceTest`, `SkillServiceTest`, `ModerationServiceTest`, `SavedServiceTest`, `ProfileServiceTest`, `MatchingServiceTest`, `ModerationStatesTest`, `DatabaseUrlEnvironmentPostProcessorTest` | 50 |
| Integration (controllers) | `@SpringBootTest`, MockMvc, Testcontainers (Postgres 16) | `AuthControllerIT`, `AccessControlIT`, `OpportunityFlowIT`, `SkillControllerIT` | 24 |

The integration tests start the whole app against a real Postgres in a container, with security
turned on. They cover register/login, 401 vs 403 for each role, the full submit, verify, publish,
save and track flow, CRUD, validation errors and the Actuator endpoints. They need Docker. If you
don't have Docker you can point them at any Postgres using `TEST_DB_URL`, `TEST_DB_USER` and
`TEST_DB_PASSWORD`.

Both run in GitHub Actions on every push and PR. We also save the test reports and JaCoCo coverage
as artifacts on each run.

## Git workflow

| Branch | Used for | Rules |
| --- | --- | --- |
| `main` | What's deployed | Protected. No direct push, needs a PR with 1 approval and passing CI |
| `develop` | Where features get merged first | Changes come in through PRs |
| `feature/*`, `fix/*`, `docs/*` | One change each, e.g. `fix/dockerfile-railway` | Made from `develop` |

So the flow is: make a branch from `develop`, open a PR into `develop`, a teammate reviews it, then
we open a PR from `develop` into `main`, which needs another approval. Merging into `main` deploys.

To set up the protection: Settings, Branches, add a rule for `main`, turn on "require a pull request",
"require 1 approval" and "require status checks to pass", and don't allow bypassing.

## CI/CD

The workflow is in `.github/workflows/ci.yml`.

```mermaid
flowchart LR
    PR[Push or PR to develop/main] --> UT[Unit tests]
    PR --> FB[Frontend build]
    UT --> IT[Integration tests]
    UT --> DK[Docker image builds and starts]
    FB --> DK
    IT --> G{Push to main?}
    DK --> G
    G -- no --> X[Just report results on the PR]
    G -- yes --> R[Deploy to Render]
    G -- yes --> IM[Publish images to GHCR] --> VM[Deploy to VM, if configured]
```

- Every push and PR to `develop` or `main` runs unit tests, integration tests, the frontend build,
  and a check that builds the Docker image and makes sure it actually starts and reports healthy.
  If any of these fail, the PR can't be merged.
- Deploying only happens on a push to `main` after all checks pass. The job calls Render's deploy
  hook (stored as the `RENDER_DEPLOY_HOOK_URL` secret). We turned off Render's own auto-deploy in
  `render.yaml` so untested code never goes live.
- Railway is connected to the repo directly and redeploys whenever `main` changes.
- The VM job only runs if the VM secrets are set. We didn't end up using it.

| GitHub secret / variable | What it is |
| --- | --- |
| `RENDER_DEPLOY_HOOK_URL` (secret) | From Render: service, Settings, Deploy Hook |
| `RENDER_SERVICE_URL` (variable) | Used to check the site is up after deploying |
| `DEPLOY_HOST`, `DEPLOY_USER`, `DEPLOY_SSH_KEY` | Only for the optional VM |

## Deploying on Render

`render.yaml` is a Render Blueprint. It creates a free Postgres database and one Docker web service
from the root `Dockerfile`.

1. On Render: New, Blueprint, pick this repo. It reads `render.yaml`.
2. It asks for `SUJOG_SEED_PASSWORD` (password for the demo accounts). `SUJOG_CORS_ORIGINS` and
   `GITHUB_TOKEN` can be left empty. Render generates the JWT secret itself and passes in the
   database URL. Our `DatabaseUrlEnvironmentPostProcessor` turns that URL into a JDBC one.
3. In the service go to Settings, Deploy Hook, copy the URL and add it in GitHub as the
   `RENDER_DEPLOY_HOOK_URL` secret.
4. Merge into `main`. CI runs the tests and then deploys. Render checks `/actuator/health`.

The free plan sleeps after about 15 minutes with no visitors, so the first visit after that is slow.
We use a free cron job (cron-job.org) that hits `/actuator/health` every 10 minutes to keep it awake.

## Deploying on Railway

For the second platform we used Railway, with the same root `Dockerfile` and its own database.

1. On Railway: New Project, GitHub Repository, pick this repo. It finds the `Dockerfile` by itself.
2. Add a PostgreSQL database and name it `sujog-db`.
3. In the `sujog` service, add these variables:
   ```
   DB_URL=jdbc:postgresql://${{sujog-db.PGHOST}}:${{sujog-db.PGPORT}}/${{sujog-db.PGDATABASE}}
   DB_USER=${{sujog-db.PGUSER}}
   DB_PASSWORD=${{sujog-db.PGPASSWORD}}
   SUJOG_JWT_SECRET=<40+ random characters>
   SUJOG_SEED=true
   SUJOG_SEED_PASSWORD=<demo password>
   JAVA_OPTS=-XX:MaxRAMPercentage=70 -XX:+UseSerialGC
   ```
4. Settings, Networking, Generate Domain, with port `8080`.
5. After that it redeploys on its own every time `main` changes.

Two things went wrong the first time and took us a while to figure out:

- The build failed straight away with "Dockerfile failed validation". Railway doesn't accept
  `RUN --mount=type=cache` unless it has a Railway specific id. We just removed the cache mount
  (PR #7). Builds are a bit slower but it works on every platform now.
- After that it built fine but kept failing the health check. The logs showed it was trying to
  connect to `localhost:5432`. Railway had copied `DATABASE_URL` from our `render.yaml`, but the
  value came out empty, so the app used its local default. Setting `DB_URL`, `DB_USER` and
  `DB_PASSWORD` from the `PG*` variables fixed it (when `DB_URL` is set, `DATABASE_URL` is ignored).

## Docker VM (optional)

We didn't use this for the live demo, but the pipeline can also deploy to any Linux server with
Docker (for example an Azure for Students VM). It pulls the images that CI pushes to GHCR and runs
them with `deploy/docker-compose.prod.yml`, with Caddy in front for HTTPS.

1. Make an Ubuntu VM, open ports 22, 80 and 443, and install Docker:
   `curl -fsSL https://get.docker.com | sh`
2. `sudo mkdir -p /opt/sujog && sudo chown $USER /opt/sujog`, then create `/opt/sujog/.env`:
   ```
   GHCR_OWNER=<github-owner-lowercase>
   DB_USER=sujog
   DB_PASSWORD=<strong password>
   SUJOG_JWT_SECRET=<32+ random characters>
   SUJOG_CORS_ORIGINS=https://<your-domain-or-ip>
   SUJOG_SEED_PASSWORD=<demo password>
   SITE_ADDRESS=<your-domain>
   ```
3. If the GHCR packages are private, log in on the VM once:
   `echo <PAT with read:packages> | docker login ghcr.io -u <github-user> --password-stdin`
4. Add `DEPLOY_HOST`, `DEPLOY_USER` and `DEPLOY_SSH_KEY` as GitHub secrets. The next merge into
   `main` copies the compose file and Caddyfile to `/opt/sujog` and starts everything.

## Monitoring

- Spring Boot Actuator gives us `/actuator/health`, `/actuator/info` and `/actuator/prometheus`.
- Prometheus reads `/actuator/prometheus` every 15 seconds (config in `monitoring/prometheus.yml`).
- Grafana comes with the Prometheus data source and our "Sujog backend" dashboard already set up
  (`monitoring/grafana/dashboards/sujog-backend.json`). It shows uptime, requests per second,
  5xx errors, heap memory, response time per endpoint, responses by status code, JVM memory,
  the database connection pool and CPU.

Prometheus and Grafana only start with the monitoring profile:

```bash
docker compose --profile monitoring up --build
```

Then open Prometheus at http://localhost:9090 and Grafana at http://localhost:3000
(user `admin`, password is `GRAFANA_ADMIN_PASSWORD` from `.env`). The dashboard is under
Dashboards, Sujog, Sujog backend.
