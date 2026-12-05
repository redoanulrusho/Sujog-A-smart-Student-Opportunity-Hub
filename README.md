# Sujog — Smart Student Opportunity Hub with Bangla OCR Ingestion

**Sujog** (সুযোগ, "opportunity") brings scholarships, internships, fellowships and beginner-friendly
open-source issues into one moderated catalogue. Each student gets a match score with an eligibility
checklist, deadline reminders and an application tracker. Contributors can add listings by scanning a
Bangla or English notice (OCR), typing them in, or importing issues from GitHub; moderators check every
listing before students can see it.

CSE 3220 Software Engineering Lab project · Team: [Member 1], [Member 2], [Member 3]

| | |
| --- | --- |
| Live (Render) | https://sujog.onrender.com |
| Live (second platform, Railway) | https://sujog-production.up.railway.app |
| Stack | Java 21, Spring Boot 3.4, Spring Security (JWT, BCrypt), Spring Data JPA, PostgreSQL 16, Flyway, React 18 + Vite, Docker, GitHub Actions, Render, Railway, Prometheus, Grafana |

---

## Contents

1. [Run it locally](#run-it-locally)
2. [Architecture](#architecture)
3. [Database design (ER diagram)](#database-design)
4. [API endpoints](#api-endpoints)
5. [Security and roles](#security-and-roles)
6. [Design patterns](#design-patterns)
7. [Testing](#testing)
8. [Git workflow](#git-workflow)
9. [CI/CD pipeline](#cicd-pipeline)
10. [Deployment: Render](#deployment-render)
11. [Deployment: second platform (Railway)](#deployment-second-platform-railway)
12. [Deployment: optional Docker VM](#deployment-optional-docker-vm)
13. [Monitoring: Actuator, Prometheus, Grafana](#monitoring)

---

## Run it locally

Requirements: Docker Desktop (or Docker Engine with the Compose plugin).

```bash
cp .env.example .env
docker compose up --build
```

Open **http://localhost:8090**. On first start a demo catalogue is created. All demo accounts use the
password from `SUJOG_SEED_PASSWORD` in `.env`:

| Role | Email |
| --- | --- |
| Student | student@sujog.dev |
| Contributor | contributor@sujog.dev |
| Moderator | moderator@sujog.dev |
| Admin | admin@sujog.dev |

No credentials are hardcoded: `docker-compose.yml` and `application.yml` read every secret from
environment variables, and Compose refuses to start if a required one is missing from `.env`
(`.env` is git-ignored).

| Variable | Purpose |
| --- | --- |
| `DB_NAME`, `DB_USER`, `DB_PASSWORD` | PostgreSQL database and credentials |
| `SUJOG_JWT_SECRET` | JWT signing key, at least 32 characters |
| `SUJOG_CORS_ORIGINS` | Allowed browser origin(s) for the API |
| `SUJOG_SEED`, `SUJOG_SEED_PASSWORD` | Demo data on an empty database; empty password = no seeding |
| `GITHUB_TOKEN` | Optional, raises the GitHub API rate limit for issue import |
| `GRAFANA_ADMIN_PASSWORD` | Grafana login (monitoring profile only) |
| `APP_PORT` | Host port for the site (default 8090) |

**Without Docker** (development): start PostgreSQL, then

```bash
cd backend && DB_PASSWORD=... SUJOG_JWT_SECRET=... SUJOG_SEED_PASSWORD=... mvn spring-boot:run
cd frontend && npm install && npm run dev
```

Bangla OCR needs Tesseract with `ben` and `eng` data (`apt install tesseract-ocr tesseract-ocr-ben`).
The Docker images include it.

---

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

Inside the backend, requests flow through layers:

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

On Render the React build is bundled into the Spring Boot jar (root `Dockerfile`), so one container
serves both the site and the API. Locally and on the VM, Nginx serves the site and proxies `/api`.

---

## Database design

8 tables, created and versioned by Flyway (`backend/src/main/resources/db/migration`).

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

| Relationship | Type | JPA mapping |
| --- | --- | --- |
| User → StudentProfile | 1:1 | shared primary key `user_id` |
| User → Opportunity (creator) | 1:M / M:1 | `Opportunity.createdBy` `@ManyToOne` |
| User → SavedOpportunity, Opportunity → SavedOpportunity | 1:M / M:1 | `SavedOpportunity.opportunity` `@ManyToOne` |
| User → Notification | 1:M | `user_id` foreign key |
| Opportunity ↔ Skill | **M:M** | `Opportunity.skillCatalog` `@ManyToMany @JoinTable(opportunity_skills)`, inverse `Skill.opportunities` |
| StudentProfile ↔ Skill | **M:M** | `StudentProfile.skillCatalog` `@ManyToMany @JoinTable(profile_skills)`, inverse `Skill.profiles` |

Skills are also kept as text on each listing and profile because PostgreSQL's full-text search
columns are generated from that text; `SkillService` keeps the join tables in step with it.

**Bangla search:** PostgreSQL has no Bangla text-search configuration, so search combines ranked
English full-text matching with substring matching over a `pg_trgm` index, which works for Bangla words.

---

## API endpoints

All endpoints are under `/api`, use JSON, and return errors in one shape from the global
`ApiExceptionHandler`: `{timestamp, status, error, message, fields?}`.

| Method | Path | Who | Description | Success |
| --- | --- | --- | --- | --- |
| POST | `/auth/register` | Public | Create an account (student or contributor) | 201 |
| POST | `/auth/login` | Public | Sign in, returns a JWT | 200 |
| GET | `/auth/me` | Signed in | Current user | 200 |
| GET | `/opportunities?q=&type=&page=&size=` | Public | Search published listings (English and Bangla) | 200 |
| GET | `/opportunities/closing-soon` | Public | Listings closing within 30 days | 200 |
| GET | `/opportunities/{id}` | Public* | One listing, with match score if signed in | 200 |
| GET | `/opportunities/mine` | Contributor+ | Listings I submitted | 200 |
| POST | `/opportunities` | Contributor+ | Submit a listing (starts as SUBMITTED) | 201 |
| PUT | `/opportunities/{id}` | Contributor+ | Edit a listing (own while SUBMITTED; moderators any) | 200 |
| DELETE | `/opportunities/{id}` | Contributor+ | Delete (own while SUBMITTED; moderators any) | 204 |
| POST | `/opportunities/ocr` | Contributor+ | Read a scanned notice into a draft (saves nothing) | 200 |
| POST | `/opportunities/github/import` | Contributor+ | Import beginner issues from GitHub | 200 |
| GET | `/skills` | Public | Skills catalogue with usage counts | 200 |
| GET | `/skills/{id}` | Public | One skill | 200 |
| POST | `/skills` | Moderator+ | Add a skill | 201 |
| PUT | `/skills/{id}` | Moderator+ | Rename a skill everywhere it is used | 200 |
| DELETE | `/skills/{id}` | Moderator+ | Delete a skill and unlink it | 204 |
| GET | `/profile` | Signed in | My profile | 200 |
| PUT | `/profile` | Signed in | Update my profile (links skills) | 200 |
| GET | `/saved` | Signed in | My saved listings and statuses | 200 |
| PUT | `/saved/{opportunityId}` | Signed in | Save a listing | 200 |
| PATCH | `/saved/{opportunityId}` | Signed in | Change status or notes | 200 |
| DELETE | `/saved/{opportunityId}` | Signed in | Remove from saved | 204 |
| GET | `/notifications` | Signed in | My notifications | 200 |
| POST | `/notifications/{id}/read`, `/notifications/read-all` | Signed in | Mark as read | 204 |
| GET | `/moderation?status=` | Moderator+ | Moderation queue | 200 |
| POST | `/moderation/{id}/transition` | Moderator+ | VERIFY, PUBLISH or EXPIRE | 200 |
| GET | `/admin/stats` | Admin | Platform statistics | 200 |
| GET | `/admin/users` | Admin | All accounts | 200 |
| PATCH | `/admin/users/{id}/role`, `/admin/users/{id}/enabled` | Admin | Change role, suspend or restore | 200 |
| POST | `/admin/maintenance/run` | Admin | Run expiry and reminder job now | 200 |
| GET | `/meta/overview` | Public | Counts for the home page | 200 |

\* Unpublished listings return 404 except to their creator and moderators.
Common error codes: 400 validation, 401 not signed in or bad token, 403 role not allowed,
404 not found, 405 wrong method, 409 conflict or illegal moderation step, 422 publishing past its deadline.

Full CRUD: **Opportunity** (POST, GET, PUT, DELETE), **Skill** (POST, GET, PUT, DELETE),
**SavedOpportunity** (PUT, GET, PATCH, DELETE). 9 REST controllers in total.

---

## Security and roles

- **Spring Security** with a stateless JWT filter (`JwtAuthFilter`); passwords hashed with **BCrypt**
  (strength 11). Sign-out discards the token on the client; tokens expire after 12 hours.
- **Roles:** `STUDENT`, `CONTRIBUTOR`, `MODERATOR`, `ADMIN`. Self-registration can only create
  students or contributors; only an admin can grant moderator or admin.
- **URL-based rules** in `SecurityConfig` (public catalogue, everything else under `/api` needs a token)
  and **method-level rules** with `@PreAuthorize` on controllers (`hasRole('ADMIN')`,
  `hasAnyRole('MODERATOR','ADMIN')`, …), plus ownership checks in services.
- **401 vs 403:** a missing or invalid token gets 401; a signed-in user whose role is not allowed gets
  403 and stays signed in. Error dispatches are not re-authenticated, so 404/405 stay 404/405.
- The GitHub token is attached only to requests that go to the GitHub API host, through a cloned
  HTTP client, so it can never leak to another service.

---

## Design patterns

| Pattern | Where | Why |
| --- | --- | --- |
| **Adapter** | `OcrEngine` → `TesseractCliAdapter`; `GithubClient` → `GithubRestAdapter` | External systems sit behind ports, so they can be swapped or mocked |
| **Template Method** | `IngestionTemplate.ingest()`: validate → extract → parse → finish; `OcrDocumentIngestion`, `GithubIssueIngestion` | One fixed import pipeline, different sources |
| **Strategy** | `MatchStrategy`: skills, department, level, CGPA, interests, blended by `MatchingService` | Add a matching signal by adding one class |
| **Observer** | `OpportunitySubmitted`, `OpportunityStatusChanged`, `OpportunityPublished` events and their listeners | Notifications without coupling them to moderation code |
| **State** | `SubmittedState`, `VerifiedState`, `PublishedState`, `ExpiredState` | Each state owns its allowed transitions; steps can't be skipped |
| Repository, DTO | Spring Data repositories; records in `dto/Dtos.java` | Persistence and API shapes kept apart from entities |

---

## Testing

```bash
cd backend
mvn verify
mvn test
```

| Kind | Tools | Classes | Count |
| --- | --- | --- | --- |
| **Unit** (service layer and domain logic) | JUnit 5, Mockito, AssertJ | `AuthServiceTest`, `OpportunityServiceTest`, `SkillServiceTest`, `ModerationServiceTest`, `SavedServiceTest`, `ProfileServiceTest`, `MatchingServiceTest`, `ModerationStatesTest`, `DatabaseUrlEnvironmentPostProcessorTest` | **50** |
| **Integration** (controller layer) | `@SpringBootTest`, MockMvc, Testcontainers PostgreSQL 16 | `AuthControllerIT`, `AccessControlIT`, `OpportunityFlowIT`, `SkillControllerIT` | **24** |

Integration tests start the whole application against a real PostgreSQL container and exercise real
security: registration and login, 401 vs 403 for every role, the full submit → verify → publish →
save → track flow, CRUD on listings, saved items and skills, validation errors and the Actuator
endpoints. They need Docker; on a machine without Docker, point them at any PostgreSQL with
`TEST_DB_URL`, `TEST_DB_USER` and `TEST_DB_PASSWORD`.

Both suites run in GitHub Actions on every push and pull request; reports are uploaded as artifacts.

---

## Git workflow

| Branch | Purpose | Rules |
| --- | --- | --- |
| `main` | Production; every push deploys | **Protected**: no direct pushes, pull request required, 1 approving review, CI must pass |
| `develop` | Integration branch | Pull request from feature branches, CI must pass |
| `feature/*` | One feature or fix each, e.g. `feature/skills-m2m` | Branched from `develop` |

Flow: `feature/*` → PR into `develop` (reviewed by a teammate) → PR `develop` → `main` (reviewed) →
CI runs the tests and deploys.

Setting up protection (GitHub → Settings → Branches → Add rule for `main`): require a pull request
before merging, require 1 approval, require status checks "Backend build and tests" and
"Frontend build", and do not allow bypassing.

---

## CI/CD pipeline

`.github/workflows/ci.yml`:

```mermaid
flowchart LR
    PR[Push or PR to develop/main] --> BT[Backend: mvn verify<br/>50 unit + 24 integration tests]
    PR --> FB[Frontend: npm run build]
    BT --> G{Push to main?}
    FB --> G
    G -- no --> X[Stop: checks reported on the PR]
    G -- yes --> R[Deploy to Render<br/>via deploy hook]
    G -- yes --> IM[Build and push images to GHCR] --> VM[Deploy to VM over SSH]
```

- **Build and test** on every push and pull request to `develop` and `main`. A failing test blocks
  the merge (branch protection) and the deploy.
- **Deploy to Render** only on a push to `main`, after both build jobs pass: the job calls Render's
  deploy hook (`RENDER_DEPLOY_HOOK_URL` secret). Render's own auto-deploy is off (`render.yaml`), so
  untested code is never deployed.
- **Deploy to the VM** (second platform): images are pushed to GitHub Container Registry, then the
  stack on the server is pulled and restarted over SSH. Skipped cleanly if the VM secrets are not set.

| GitHub secret | Used for |
| --- | --- |
| `RENDER_DEPLOY_HOOK_URL` | Render → service → Settings → Deploy Hook |
| `DEPLOY_HOST`, `DEPLOY_USER`, `DEPLOY_SSH_KEY` | VM deployment (optional) |

---

## Deployment: Render

`render.yaml` is a Render Blueprint that creates a free PostgreSQL database and one Docker web service
built from the root `Dockerfile` (React bundled into the Spring Boot jar).

1. Render dashboard → **New → Blueprint** → connect this GitHub repository → apply `render.yaml`.
2. When asked, fill in `SUJOG_SEED_PASSWORD` (demo account password), `SUJOG_CORS_ORIGINS`
   (the service URL, e.g. `https://sujog.onrender.com`) and optionally `GITHUB_TOKEN`.
   `SUJOG_JWT_SECRET` is generated by Render; the database credentials are wired in automatically
   (`DATABASE_URL` is converted to JDBC by `DatabaseUrlEnvironmentPostProcessor`; the app also
   honours Render's `PORT`).
3. Service → **Settings → Deploy Hook**: copy the URL and add it to GitHub as the
   `RENDER_DEPLOY_HOOK_URL` secret.
4. Merge into `main`: CI tests, then deploys. Health check: `/actuator/health`.

Free-tier services sleep when idle, so the first request after a while can take up to a minute.

---

## Deployment: second platform (Railway)

The same root `Dockerfile` is deployed to Railway, so the app runs on two independent platforms
with separate databases.

1. Railway → **New Project → GitHub Repository** → this repository. Railway detects the root
   `Dockerfile` and builds it.
2. **+ Add → Database → PostgreSQL** (named `sujog-db`).
3. On the `sujog` service, **Variables**:
   ```
   DB_URL=jdbc:postgresql://${{sujog-db.PGHOST}}:${{sujog-db.PGPORT}}/${{sujog-db.PGDATABASE}}
   DB_USER=${{sujog-db.PGUSER}}
   DB_PASSWORD=${{sujog-db.PGPASSWORD}}
   SUJOG_JWT_SECRET=<40+ random characters>
   SUJOG_SEED=true
   SUJOG_SEED_PASSWORD=<demo password>
   JAVA_OPTS=-XX:MaxRAMPercentage=70 -XX:+UseSerialGC
   ```
   The `PG*` reference variables are used directly; when `DB_URL` is set, the app ignores
   `DATABASE_URL`.
4. **Settings → Networking → Generate Domain**, target port `8080`.
5. Railway redeploys automatically on every push to `main`.

Two problems found while setting this up, kept here for reference:

- Railway rejects `RUN --mount=type=cache` without a Railway-specific id, so the build failed at
  Dockerfile validation. The cache mount was removed (#7); the image still builds everywhere.
- A `DATABASE_URL` reference that resolved to an empty string made the app fall back to
  `localhost:5432` and fail its health check. Using the `PG*` variables fixed it.

---

## Deployment: optional Docker VM

Not used for the live demo, but the pipeline supports it. Any Linux VM with Docker works (for example Azure for Students, or DigitalOcean through the GitHub
Student Developer Pack). The same images CI builds are pulled from GHCR and run with
`deploy/docker-compose.prod.yml`, with Caddy in front for HTTPS.

1. Create an Ubuntu VM, open ports 22, 80 and 443, and install Docker:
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
3. If the GHCR packages are private, log in once on the VM:
   `echo <PAT with read:packages> | docker login ghcr.io -u <github-user> --password-stdin`
   (or make the two packages public in GitHub → Packages).
4. Add the `DEPLOY_HOST`, `DEPLOY_USER` and `DEPLOY_SSH_KEY` secrets in GitHub. The next merge into
   `main` copies `docker-compose.prod.yml` and `Caddyfile` to `/opt/sujog` and starts the stack.

---

## Monitoring

- **Spring Boot Actuator**: `/actuator/health`, `/actuator/info`, `/actuator/prometheus`.
- **Prometheus** scrapes `/actuator/prometheus` every 15 s (`monitoring/prometheus.yml`).
- **Grafana** is provisioned with the Prometheus data source and a **Sujog backend** dashboard
  (`monitoring/grafana/dashboards/sujog-backend.json`): uptime, requests per second, 5xx rate, heap,
  requests and average response time per endpoint, responses by status, JVM memory, database pool,
  CPU.

```bash
docker compose --profile monitoring up --build
```

Prometheus: http://localhost:9090 · Grafana: http://localhost:3000 (user `admin`, password from
`GRAFANA_ADMIN_PASSWORD`) → Dashboards → Sujog → Sujog backend.
