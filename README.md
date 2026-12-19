# Mieterstrom Platform (Demo)

Public, hosted demonstration of a German Mieterstrom (rooftop PV tenant electricity) customer portal for the fictional energy supplier **MUSTER company GmbH**. Built for prospective energy suppliers and housing companies to inspect the domain model, billing accuracy, UI, API-first workflow, and production operations.

See [docs/technical-specification.md](docs/technical-specification.md) for the normative specification.

## Demo Credentials

The demo uses one intentionally public, read-only tenant account. Visitor write requests (payment details, password change, contract termination) are validated like a production API and then rejected with `403 DEMO_READ_ONLY` without mutating state.

- **Username:** `demo-user`
- **Password:** `demo-user123`

## Pinned Toolchain & Versions

| Layer | Component | Version |
| --- | --- | --- |
| Backend | Java | 25 (`eclipse-temurin:25-jdk` / `25-jre`) |
| Backend | Gradle | 9.9.4 (Kotlin DSL + `gradle/libs.versions.toml`) |
| Backend | Spring Boot | 4.2.0 (Spring Security 7.2.0, Hibernate 7.4.15.Final, Jackson 3) |
| Backend | OpenAPI Generator Gradle plugin | 7.14.0 (`interfaceOnly`, OpenAPI 3.1 contract) |
| Backend | Springdoc OpenAPI WebMVC UI | 3.2.1 (serves `openapi/openapi.yaml` at `/v3/api-docs` & `/swagger-ui`) |
| Backend | Bouncy Castle (`bcprov-jdk18on`) | 1.87 (Argon2id runtime) |
| Backend | Apache PDFBox | 3.0.8 (embedded Liberation Sans TTF, SIL OFL 1.1) |
| Backend | Spotless / Palantir Java Format | 8.12.0 / 2.103.0 |
| Backend | JaCoCo / ArchUnit / SonarQube plugin | 0.8.16 / 1.5.1 / 7.6.0.18749 |
| Contract | Redocly CLI | `@redocly/cli@2.91.0` |
| Contract | Orval | `8.53.0` |
| Frontend | Node.js / npm | 22 (`node:22-alpine`) / 10.9.4 |
| Frontend | React / Vite / TypeScript | 19.3.1 / 8.4.1 / 5.9 |
| Frontend | TanStack Router / TanStack Query | 1.170.46 / 5.108.7 |
| Frontend | Tailwind CSS / Recharts / Lucide / Sonner | 3.4.19 / 2.15.4 / 0.475.0 / 2.0.8 |
| Frontend | Vitest / Playwright / Prettier / ESLint | 5.1.2 / 1.66.0 / 3.10.2 / 9.39.5 |
| Runtime | PostgreSQL / Caddy | `postgres:17-alpine` / Caddy `v2.11.9` compiled from source, served from `caddy:2-alpine` |

### Password Hashing (Argon2id)

Passwords are hashed using Spring Security 7.2.0's `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()`:

- Algorithm: `Argon2id`
- Salt length: 16 bytes
- Hash length: 32 bytes
- Parallelism: 1
- Memory: 16384 KiB
- Iterations: 2

### Container Images & Vulnerability Gate

Both runtime stages apply the operating system's security updates at build time (`apt-get upgrade` on `eclipse-temurin:25-jre`, `apk upgrade` on `caddy:2-alpine`), and the frontend image compiles Caddy from its release tag with patched Go dependencies (`github.com/klauspost/compress`, `golang.org/x/net`) instead of shipping the prebuilt binary. CI passes a new `PACKAGE_REFRESH` build argument on every run and re-run, so these two upgrade layers are rebuilt each time instead of being replayed from the build cache with the package versions of an older build; the build stages stay cached. The backend image also deletes `/usr/bin/pebble`, a Go binary that the Ubuntu 26.04 base ships outside of any package and that the application never runs: Trivy reports its built-in Go standard library for every new Go CVE, and no `apt-get upgrade` can ever fix that.

This is deliberate: the release is blocked when Trivy finds a fixed `CRITICAL` or `HIGH` vulnerability in either image, and unfixed findings are ignored only through `--ignore-unfixed`. New findings appear without any change to this repository, because the vulnerability database is updated continuously, so a previously green `main` can turn red on its next push. If a release is blocked by a new finding:

1. Trigger a rebuild first. CI resolves the floating base-image tags against the registry, so it picks up a patched base image as soon as one is published. A finding can also be purely a race: the database may list a package fix hours before the Ubuntu archive serves it. Re-running the failed job is enough: every attempt rebuilds the two upgrade layers with the current package versions.
2. For a finding in the Caddy binary, raise the pinned dependency versions in the `go get` line of `frontend/Dockerfile`, or raise `CADDY_VERSION` once a fixed Caddy release exists. The Go builder image (`golang:1.26-alpine`) must be at or above the fixed Go patch version for this to take effect.
3. Remove binaries the image does not need instead of shipping them with known vulnerabilities.
4. Do not add ignore rules for vulnerabilities that already have a fix.

## Architecture Overview

- **Reverse Proxy & Static Serving (`deploy/Caddyfile`):** Caddy serves the prebuilt Vite SPA and static SEO/legal HTML pages (`/so-funktionierts/`, `/impressum/`, `/datenschutz/`, `/robots.txt`, `/sitemap.xml`), reverse-proxies `/api/*`, `/swagger-ui*`, and `/v3/api-docs*` to `backend:8080`, blocks `/actuator*` with `404`, enables gzip, sets security response headers (`X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, `X-Frame-Options: DENY`), and manages HTTPS for `{$DOMAIN}`. `robots.txt` and `sitemap.xml` contain `{{env "DOMAIN"}}`, which Caddy renders when it serves them, so their URLs are absolute for the configured domain even though the domain is unknown at image build time.
- **Deploy & Rollback (`deploy/deploy.sh`):** Pins both images to a full git SHA through `compose.override.yml`, runs `docker compose pull && docker compose up -d`, and polls `http://127.0.0.1:8080/actuator/health/readiness` 30 times every 2 seconds. A failed pull, a failed start (the frontend depends on a healthy backend, so `docker compose up -d` itself fails when the new backend never turns healthy), or a failed readiness check pins the images back to the last healthy SHA, starts it, and exits `1`. `current-sha` is written only after a successful readiness check. The CI job `deploy-script` proves these paths with a fake `docker`, `curl`, and `sleep` (`deploy/deploy.test.sh`).
- **Modular Monolith (`com.muster.mieterstrom`):** Enforced by ArchUnit (`ArchitectureTest`):
  - `shared` — Berlin `Clock` configuration (with `@Profile("e2e")` clock override excluded from `prod`), RFC 7807 `application/problem+json` error handling.
  - `auth` — Argon2id `DemoUserInitializer`, RS256 JWT (15 min TTL, 30s skew), opaque refresh token rotation + family reuse detection (14-day absolute family expiry, SHA-256 hex, constant-time compare), in-memory per-IP rate limiting.
  - `metering` — Deterministic `mulberry32` + Box–Muller daily consumption/PV generator (Appendix A), 06:00 Berlin availability clock, cumulative meter readings. Zero dependency on `billing` or `auth`.
  - `billing` — `BillingCalculator` (`BigDecimal` `HALF_UP`), startup 90 %-cap tariff invariant validator, immutable monthly invoice storage, date-derived invoice status, on-demand Apache PDFBox A4 invoice generator.
  - `account` & `content` — Master/contract/meter/payment read models, ISO 13616 mod-97 IBAN validation, fixed-order notifications, read-only `403 DEMO_READ_ONLY` endpoints, German FAQ catalog.
  - `web` — Controllers implementing OpenAPI-generated Java interfaces (`interfaceOnly`).
  - `CatchUpCoordinator` — Acquires `pg_advisory_xact_lock(482001)` to catch up missing readings and newly eligible invoices atomically on boot, at `06:15 Europe/Berlin`, and lazily before reads; gates `/actuator/health/readiness`.
- **Frontend SPA (`frontend/`):** React 19 + TanStack Router + TanStack Query wired strictly to the Orval-generated client (`frontend/src/api/generated`). Access tokens are kept in module memory only (never `localStorage`/`sessionStorage`), refreshed via first-party `HttpOnly` cookie on reload and single-flight 401 retry.

## Local Development

### 1. Generate local RSA-2048 JWT keys (once, do not commit)

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out jwt-private.pem && openssl pkey -in jwt-private.pem -pubout -out jwt-public.pem
```

`*.pem` is gitignored. Export the keys before running the backend (the server never auto-generates keys on startup):

```bash
export JWT_PRIVATE_KEY_PEM="$(cat jwt-private.pem)"
export JWT_PUBLIC_KEY_PEM="$(cat jwt-public.pem)"
```

### 2. Start PostgreSQL, Backend, and Frontend

```bash
# Terminal 1: PostgreSQL 17 on localhost:5432
docker compose -f deploy/compose.local.yml up -d postgres

# Terminal 2: Spring Boot backend on http://localhost:8080
./gradlew :backend:bootRun

# Terminal 3: Vite dev server on http://localhost:5173 (proxies /api, /swagger-ui, /v3 to :8080)
cd frontend && npm ci && npm run dev
```

Local URLs:
- Portal UI: `http://localhost:5173`
- Static public pages: `http://localhost:5173/so-funktionierts/`, `/impressum/`, `/datenschutz/`
- Swagger UI (public): `http://localhost:5173/swagger-ui` (or `http://localhost:8080/swagger-ui`)
- OpenAPI 3.1 contract: `http://localhost:8080/v3/api-docs`
- Public build metadata: `http://localhost:8080/api/v1/public/build`

## Running Tests & Verification Checks

```bash
# OpenAPI 3.1 lint + Orval drift check
npx --yes @redocly/cli@2.91.0 lint openapi/openapi.yaml --config openapi/redocly.yaml
(cd frontend && npm run api:generate && git diff --exit-code src/api/generated)

# Backend: Spotless, JUnit 5 + Testcontainers PostgreSQL 17, ArchUnit, JaCoCo
./gradlew :backend:spotlessCheck :backend:test :backend:jacocoTestReport

# Frontend: Prettier, ESLint (--max-warnings=0), TypeScript strict, Vitest (incl. forbidden-word scan), build
(cd frontend && npm run format:check && npm run lint && npm run typecheck && npm run test && npm run build)

# deploy.sh deploy and rollback paths against a fake Docker (no server needed)
bash deploy/deploy.test.sh
```

### Containerized Playwright E2E (Golden Clock `2026-12-11T10:15:00+01:00`)

```bash
export GIT_COMMIT="$(git rev-parse --short HEAD)"
docker build -f backend/Dockerfile --build-arg "GIT_COMMIT=${GIT_COMMIT}" -t mieterstrom-backend:e2e .
docker build -f frontend/Dockerfile -t mieterstrom-frontend:e2e .

export JWT_PRIVATE_KEY_PEM="$(openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 2>/dev/null)"
export JWT_PUBLIC_KEY_PEM="$(printf '%s\n' "$JWT_PRIVATE_KEY_PEM" | openssl pkey -pubout 2>/dev/null)"

docker compose -f deploy/compose.e2e.yml up -d --wait --no-build
(cd frontend && E2E_BASE_URL=http://127.0.0.1:8081 npm run test:e2e)
docker compose -f deploy/compose.e2e.yml down -v
```

## Operator Launch Checklist

Complete these steps before sharing the hosted demo URL externally:

1. **Replace legal placeholders:** Edit `frontend/public/impressum/index.html` and `frontend/public/datenschutz/index.html` and replace all four placeholders with the website operator's real details:
   - `TODO_OPERATOR_NAME`
   - `TODO_OPERATOR_ADDRESS`
   - `TODO_OPERATOR_EMAIL`
   - `TODO_OPERATOR_PHONE`
2. **Update SonarCloud link:** Create a public SonarCloud project for this repository, configure repository secret `SONAR_TOKEN` (and optional `SONAR_PROJECT_KEY` / `SONAR_ORGANIZATION` variables), and replace `TODO_SONAR_PROJECT_KEY` in `frontend/public/so-funktionierts/index.html`.
3. **Provision VPS (minimum 2 GB RAM):** Install Docker Engine + Docker Compose plugin, open inbound ports `80` and `443` only (keep `5432` and `8080` unexposed publicly), and create `/opt/mieterstrom/`.
4. **Configure DNS:** Point the `A` / `AAAA` record of your target domain to the VPS IP so Caddy can obtain TLS certificates automatically.
5. **Create `/opt/mieterstrom/.env` (mode `0600`):** Copy `deploy/.env.example` to `/opt/mieterstrom/.env`, `chmod 600 /opt/mieterstrom/.env`, set `DOMAIN`, a strong random `POSTGRES_PASSWORD`, and a freshly generated 2048-bit RSA keypair (`JWT_PRIVATE_KEY_PEM` / `JWT_PUBLIC_KEY_PEM`). Log the VPS into GHCR if images are private.
6. **Configure GitHub Actions deploy secrets:** Set `VPS_HOST`, `VPS_USER`, and `VPS_SSH_KEY` (dedicated deploy key with access to `/opt/mieterstrom`). Until they exist, the `deploy` job is skipped with a warning, so a green pipeline does not mean the site is online. The same applies to `SONAR_TOKEN`: without it the `sonarcloud` job skips the analysis.
7. **Verify the first deployment and the rollback:** After the first successful deploy, run `workflow_dispatch` once with `rollback_sha` set to the full git SHA of a previously published version; `deploy/deploy.sh` pins both images, runs `docker compose pull && docker compose up -d`, and verifies `http://127.0.0.1:8080/actuator/health/readiness`. An ordinary deploy that fails to become ready rolls back to the previous healthy SHA by itself and marks the job as failed.

## License & Attribution

- Application source code: MIT License (demo project; all energy supplier, customer, meter, and billing entities are fictional).
- Embedded PDF font: Liberation Sans (`backend/src/main/resources/fonts/`), licensed under the SIL Open Font License 1.1.
- Web font: Inter (`@fontsource/inter` and `frontend/public/fonts/`), licensed under the SIL Open Font License 1.1.
