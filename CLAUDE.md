# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What This Repository Is

`mieterstrom-platform` implements the normative spec in `docs/technical-specification.md`: a public demo of a German Mieterstrom (rooftop PV tenant electricity) tenant portal for the fictional supplier MUSTER company GmbH — Java 25 / Spring Boot 4 backend, PostgreSQL 17, OpenAPI 3.1 contract, React SPA. All seven implementation steps of spec Section 24 are complete.

When behavior is in doubt, the spec wins. The sections that pin behavior: 7 (billing rules), 9 + Appendix A (generator), 19 (golden numbers), 23 (acceptance), Appendix B (German copy), Appendix C (what must not be copied from the reference prototype).

- This directory is its own git repository (remote `https://github.com/O-cpu/swm-glm.git`, branch `main`); the parent workspace is not a repository.
- The repository uses the git SHA-256 object format, so commit SHAs are 64 characters — never assume 40.
- `../mieterstrom-portal/` is a separate, frontend-only prototype and must stay untouched. It is only the visual and interaction reference; none of its demo model may be ported (client-side data generation and billing, browser-storage sessions, advance payments, spot-price surcharges, a solar discount percentage).
- Keep `README.md` in sync when versions, commands, or the operator checklist change.

## Commands

### Backend (repository root)

Gradle requests a Java 25 toolchain and auto-provisions it through the foojay resolver in `settings.gradle.kts`, so a locally installed JDK 25 is not required. Tests use Testcontainers, so Docker must be running.

```bash
./gradlew :backend:spotlessApply                                          # Format Java (Palantir Java Format)
./gradlew :backend:spotlessCheck :backend:test :backend:jacocoTestReport # Exactly what CI runs
./gradlew :backend:bootRun                                                # Backend on :8080 (see "Local development")
```

### OpenAPI contract (repository root)

```bash
npx --yes @redocly/cli@2.91.0 lint openapi/openapi.yaml --config openapi/redocly.yaml
(cd frontend && npm run api:generate && git diff --exit-code src/api/generated) # Drift check — CI fails on a diff
```

### Frontend (`frontend/`)

```bash
npm ci
npm run dev            # Vite dev server on http://localhost:5173
npm run api:generate   # Orval → src/api/generated (committed)
npm run format         # Prettier --write (npm run format:check only verifies)
npm run lint           # eslint . --max-warnings=0
npm run typecheck      # tsc -b
npm run test           # Vitest (node environment)
npm run build          # tsc -b && vite build
npm run test:e2e       # Playwright against a running Compose e2e stack (see below)
```

### Local development

```bash
docker compose -f deploy/compose.local.yml up -d postgres # PostgreSQL 17 on 127.0.0.1:5432

# RS256 keys. Never committed (*.pem is gitignored); the backend never generates keys itself.
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out jwt-private.pem
openssl pkey -in jwt-private.pem -pubout -out jwt-public.pem
export JWT_PRIVATE_KEY_PEM="$(cat jwt-private.pem)" JWT_PUBLIC_KEY_PEM="$(cat jwt-public.pem)"
./gradlew :backend:bootRun # profile `local` is the default

cd frontend && npm run dev # proxies /api, /swagger-ui, /v3 to :8080 (no CORS)
```

Demo login: `demo-user` / `demo-user123`. Swagger UI: `http://localhost:8080/swagger-ui`.

### Containerized end-to-end (golden clock `2026-12-11T10:15:00+01:00`)

```bash
docker build -f backend/Dockerfile --build-arg GIT_COMMIT="$(git rev-parse --short=7 HEAD)" -t mieterstrom-backend:e2e .
docker build -f frontend/Dockerfile -t mieterstrom-frontend:e2e .

export JWT_PRIVATE_KEY_PEM="$(openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 2>/dev/null)"
export JWT_PUBLIC_KEY_PEM="$(printf '%s\n' "$JWT_PRIVATE_KEY_PEM" | openssl pkey -pubout 2>/dev/null)"

docker compose -f deploy/compose.e2e.yml up -d --wait --no-build # backend on 127.0.0.1:8080, portal on 127.0.0.1:8081
(cd frontend && npm run test:e2e)
docker compose -f deploy/compose.e2e.yml down -v
```

`compose.e2e.yml` declares both JWT variables as required, so they must still be exported for `down -v` (any non-empty value works). Playwright needs a browser: `npx playwright install chromium`, or point `PLAYWRIGHT_CHROME_EXECUTABLE` at an installed Chrome.

## Architecture

### Backend (`backend/src/main/java/com/muster/mieterstrom/`)

Modular monolith. Every feature is split the same way: `api` (interfaces and records other features may use), `domain` (pure logic — no Spring Web, JPA, or Jackson), `internal` (Spring services and configuration), `persistence` (JPA entities and repositories).

| Package       | Responsibility                                                                               |
| ------------- | -------------------------------------------------------------------------------------------- |
| `shared`      | Berlin `Clock` configuration, RFC 7807 error handling (`GlobalExceptionHandler`, `ApiErrorCode`), `BillingProperties` |
| `auth`        | JWT, refresh-token rotation with reuse detection, Argon2id hashing, per-IP rate limiting, `SecurityConfig` |
| `metering`    | Deterministic daily consumption/PV generator, availability clock, `daily_reading` persistence |
| `billing`     | `BillingCalculator`, tariff validation, immutable invoices, `pdf/` (PDFBox renderer)          |
| `account`     | Customer/contract/meter/payment read models, IBAN validation, notifications                   |
| `content`     | Support contact details and the German FAQ catalog                                           |
| `catchup`     | `CatchUpCoordinator`, startup runner, scheduler, readiness indicator                         |
| `web`         | Controllers, DTO mapping (`ApiDtoMapper`), OpenAPI endpoints config                           |

Rules enforced by `ArchitectureTest` (ArchUnit) — keep them green when adding code:

- `metering` must not depend on `billing` or `auth`; `billing` must not depend on `auth` or `web`.
- `shared` must not depend on any feature package or on `web`.
- A feature may touch another feature only through that feature's `api` package.
- Classes named `*Controller` live in `web`.
- Nothing in `..domain..` may depend on `org.springframework.web..`, `jakarta.persistence..`, or Jackson (`com.fasterxml.jackson..` and `tools.jackson..`).

Key invariants:

- **OpenAPI is the single source of truth.** `openapi/openapi.yaml` (17 operations) is linted by Redocly with `openapi/redocly.yaml`: every operation needs an `operationId`, at least one tag, and at least one error response; unused components are rejected. `openApiGenerate` runs on `compileJava` and writes server interfaces to `com.muster.mieterstrom.web.api` and DTOs to `...web.dto` under `backend/build/generated/openapi/`. Controllers implement those interfaces; the generated packages (including the generator's own `org.openapitools` package) are excluded from coverage. Schema constraints on request bodies become Bean Validation annotations, and the generated interfaces validate bodies with `@Valid`: a violated constraint answers `400` without a field code. Keep field validation in the domain validators (`422` with codes), and leave `RefreshRequest` unconstrained — every unusable refresh token must be `401` (`AuthIntegrationTest`).
- **Change flow for an API change:** edit `openapi/openapi.yaml` → rebuild (interfaces regenerate) → adapt the controllers → `npm run api:generate` in `frontend/` → commit the regenerated client. Backend and frontend move together.
- **Swagger UI shows the committed file, not the code.** Springdoc's code introspection is disabled; `web/OpenApiEndpointsConfig` serves the YAML from the classpath at `/v3/api-docs` (and `/v3/api-docs.yaml`) and the UI at `/swagger-ui` points there.
- **Money:** amounts are `BigDecimal` with `HALF_UP` at scale 2, computed only in `billing.domain.BillingCalculator`; decimals travel as JSON strings and are never built from `double`. Invoice status (`OPEN`, `DIRECT_DEBIT_ANNOUNCED`, `PAID`) is derived from the Berlin calendar date and never stored. Billing constants live in `application.yml` (`billing.*`: issue day 2, collection day 12, announcement 5 days, VAT 0.19).
- **Metering:** `metering.domain` is a pure, seeded generator (mulberry32 + Box–Muller, Appendix A) with `pv + grid == consumption`; it knows no prices and no euros. New readings and invoices are created only by `catchup.CatchUpCoordinator` — one transaction guarded by `pg_advisory_xact_lock`, triggered on startup, at 06:15 Europe/Berlin, and lazily before reads. Invoices and invoice lines are immutable (insert-only).
- **Clock:** the default is the system clock in Europe/Berlin. The only override is `E2eClockConfig` under profile `e2e`, reading `demo.clock`; `prod` must never get an overridable clock (`ProdClockTest`).
- **Auth:** RS256 keys come from `JWT_PRIVATE_KEY_PEM` / `JWT_PUBLIC_KEY_PEM`. The access token lives 15 minutes; the refresh token is an opaque, rotating token stored only as a SHA-256 hash, sent in an `HttpOnly` `SameSite=Lax` cookie scoped to `/api/v1/auth`, with family-wide revocation on reuse. Visitor writes (`payment-details`, `password`, `termination`) are fully validated and then answered with `403 DEMO_READ_ONLY` without changing state. Errors are RFC 7807 `application/problem+json`; unknown JSON properties are rejected with `400`.
- **Persistence:** Flyway migrations in `backend/src/main/resources/db/migration/` (`V1` schema, `V2` demo seed); Hibernate runs with `ddl-auto: validate`, so every schema change is a new migration.
- **Profiles:** `local` (default; SQL logging, non-secure cookie), `prod` (structured ECS logging, `Secure` cookie, all secrets from the environment), `e2e` (fixed clock).

### Backend tests (`backend/src/test/java/com/muster/mieterstrom/`)

Integration tests share one setup — copy it for new ones:

```java
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("e2e")
@TestPropertySource(properties = "demo.clock=2026-12-11T10:15:00+01:00")
@Import(PostgresTestContainerConfiguration.class)
@ContextConfiguration(initializers = TestJwtKeys.Initializer.class)
```

- Golden clock `2026-12-11T10:15:00+01:00`: every figure in spec Section 19 is asserted by `GoldenClockApiIntegrationTest`. The fixtures `2026-12-12T10:15:00+01:00` (November invoice paid, open items 0.00) and `2026-12-01T10:15:00+01:00` (no December readings) live in `PaidClockApiIntegrationTest` and `EmptyMonthClockApiIntegrationTest`. All three sit in the `web` test package.
- Pinned generator vectors and boundary days come from the spec. When an expectation fails, check the generator against Appendix A — do not "fix" it by editing the number.
- The invoice PDF is checked by text extraction in the `billing` tests, including the absence of the forbidden terms.

### Frontend (`frontend/`)

React 19, Vite 8, TypeScript (strict), TanStack Router + Query, Tailwind CSS, Recharts. All user-facing copy is German.

- **Routing:** file-based routes in `src/routes/` — `/login`, and under the `_authed` guard `/`, `/verbrauch`, `/rechnungen`, `/profil`, `/support`. `tanstackRouter()` must run before `react()` in `vite.config.ts`. `src/routeTree.gen.ts` is generated and committed; never edit it by hand (it is excluded from ESLint and Prettier, and `vite build` or `dev` regenerates it).
- **Session:** `src/api/session.ts` keeps the access token in module memory only; Web Storage is forbidden everywhere. `_authed.tsx` awaits `ensureSessionBootstrapped()` (one cookie refresh per page load) in `beforeLoad`, so the portal never flashes unauthenticated, and redirects to `/login?returnTo=` with the target sanitized by `safeReturnTo()`.
- **HTTP:** every request goes through the Orval client, which uses the `customFetch` mutator in `src/api/httpClient.ts`. It attaches the Bearer token, sends cookies, answers a 401 with a single-flight refresh and one retry, and otherwise calls `notifyUnauthorized()`. Non-2xx responses become `ApiError` (`status`, `code`, `errors`, `retryAfterSeconds`). Do not hand-write `fetch` calls elsewhere; `downloadInvoicePdf()` in the same file is the one download helper (authenticated request → blob → object URL).
- **Generated client:** `src/api/generated/` (Orval, `split` mode, react-query client) is committed and never edited by hand. Import hooks and functions from `@/api/generated/endpoints` and types from `@/api/generated/model`.
- **No client-side billing:** the SPA displays what the API returns and computes nothing about money. `src/lib/format.ts` is the only place that parses decimal strings, and all formatting is `de-DE`.
- **Error copy:** `src/api/errors.ts` maps field codes (`iban.invalid`, `password.policy`, …) and auth codes to German messages.
- **`/verbrauch`:** URL search parameters `year` and `month` drive the years → months → days drill-down. TanStack Router JSON-parses search values (`"2026"` may arrive as a number), so `validateVerbrauchSearch()` in `src/lib/verbrauchSearch.ts` coerces and validates; invalid values fall back to the years view. With a day selected, the summary carries the Appendix B day hint and a sentence that day amounts are not the source of the monthly total (spec 7.3) — the E2E test asserts both.
- **Forbidden content:** user-facing text must never contain `Abschlag`, `15 %`, a spot price, the name EM Energiemanagement, or the reference prototype's contract number `VTR-2026-0482`. The Vitest scan `src/lib/__tests__/forbiddenWords.test.ts` covers `src/`, `public/`, and `index.html` and also rejects the literal words `localStorage` and `sessionStorage`; CI greps the same paths for the four terms. Matches count even in comments or CSS (a `15%` width fails the build), so do not write those terms anywhere under `frontend/src` — the test builds its patterns dynamically for exactly that reason.
- **Static public pages:** `frontend/public/so-funktionierts/`, `impressum/`, and `datenschutz/` are hand-written HTML, not React, and must stay readable without JavaScript (SEO). The `TODO_OPERATOR_*` placeholders are intentional and are asserted by the E2E test — when an operator fills them in, update that assertion too. `robots.txt` and `sitemap.xml` are Caddy templates (`{{env "DOMAIN"}}`): the domain is only known on the server, so do not replace the placeholders with a hard-coded host.
- **Styling:** the design system is shared with `mieterstrom-portal/` (`src/index.css`, `tailwind.config.ts`; HSL channel triplets as CSS variables). Path alias `@/` → `src/`.

### Containers, Caddy, Compose (`deploy/`)

- **`backend/Dockerfile`:** `eclipse-temurin:25-jdk` build stage → `eclipse-temurin:25-jre` runtime with `apt-get upgrade` in a layer keyed on the `PACKAGE_REFRESH` build argument, non-root `appuser`, `-XX:MaxRAMPercentage=75.0`. It deletes `/usr/bin/pebble`, an unused Go binary that the Ubuntu base ships with no owning package and that Trivy flags with every new Go CVE. The runtime image has no `curl`, so the Compose healthcheck is a pure-bash `/dev/tcp` probe of `/actuator/health/readiness`.
- **`frontend/Dockerfile`:** `node:22-alpine` build stage → `golang:1.26-alpine` stage that compiles Caddy (`CADDY_VERSION`) from source with two bumped Go dependencies → `caddy:2-alpine` runtime with `apk upgrade` in a layer keyed on the same `PACKAGE_REFRESH` build argument.
- **Why the upgrade and compile steps exist:** the Trivy image scan in CI runs with `--severity CRITICAL,HIGH --ignore-unfixed --exit-code 1`, and the spec forbids ignoring fixed vulnerabilities. When a scan fails on a base-layer package, rebuild; when it fails inside the Caddy binary, bump the pinned versions in the `go get` line (or `CADDY_VERSION`, once a fixed release exists). Findings arrive without any change in this repository (the vulnerability database moves on), and a fix can also be only hours ahead of the Ubuntu archive, so re-run a failed image scan before changing anything. Do not weaken the scan.
- **Why `PACKAGE_REFRESH` exists:** CI caches image layers (`cache-from: type=gha`) and passes `PACKAGE_REFRESH=${{ github.run_id }}-${{ github.run_attempt }}` to both builds. A cache hit would replay the upgrade layer with the package versions of an older build, and the scan then fails although a fix is in the repository (this is how `main` went red on 2026-12-19). Keep the argument referenced on the upgrade `RUN` lines and in the workflow; a declared but unused `ARG` does not bust the cache.
- **Caddy:** `Caddyfile` (production, HTTPS for `{$DOMAIN}`) and `Caddyfile.e2e` (plain `:80`) differ only in the site address. Both set security headers, answer `/actuator*` with 404, reverse-proxy `/api/*`, `/swagger-ui*`, and `/v3/api-docs*` to `backend:8080`, and serve `/srv` with an SPA fallback (`try_files {path} {path}/index.html /index.html`). A `templates` directive renders `{{env "DOMAIN"}}` in `robots.txt` and `sitemap.xml` only.
- **Compose:** `compose.local.yml` (PostgreSQL only), `compose.e2e.yml` (golden clock; sets `DOMAIN=e2e.mieterstrom.test` only for those two files), `compose.yml` (production: image tags are pinned through a `compose.override.yml` written by `deploy.sh`, PostgreSQL is not published, memory limits are 768m / 512m / 128m). `.env` files and `compose.override.yml` are gitignored; `deploy/.env.example` is the template.
- **`deploy/deploy.sh`:** exits `0` only when the target SHA is ready. It must never abort on a failing `docker compose pull` or `up -d`: in production `up -d` fails by itself when the new backend never turns healthy (the frontend depends on it), so an early exit would leave the site down without a rollback. Both fall through to the rollback to `previous-sha` and exit `1`. `deploy/deploy.test.sh` covers every one of these paths.

### CI/CD (`.github/workflows/ci.yml`)

- On every pull request and push to `main`: `backend`, `deploy-script`, `openapi`, `frontend`, `gitleaks`, `trivy-fs`, `sonarcloud`.
- `deploy-script` runs `bash deploy/deploy.test.sh`: a fake `docker`, `curl`, and `sleep` on `PATH` play the VPS for six scenarios (slow first deploy, failed start, failed pull, readiness never up, manual rollback, broken first deploy). Until the `deploy` job has its secrets this is the only proof of the rollback path, so extend the test whenever `deploy.sh` changes.
- On `main` only, after all of the above pass: `images` (both images tagged with the full SHA, Trivy image scans, CycloneDX SBOM, push to GHCR) → `e2e` (Compose golden clock + Playwright) → `deploy` (SSH to the VPS, readiness polling, automatic rollback in `deploy/deploy.sh`).
- Images are tagged with the full SHA and nothing else; `:latest` is never used.
- `sonarcloud` and `deploy` exit early with a warning while `SONAR_TOKEN` or the `VPS_*` secrets are not configured, so the pipeline is green before the operator onboarding in `README.md` is done.
- `workflow_dispatch` with `rollback_sha` runs only the VPS rollback for that SHA (40- or 64-character SHAs are accepted).
- Gitleaks uses its default rules: a committed placeholder that looks like a key or has high entropy trips it. Keep templates such as `deploy/.env.example` to empty values and describe the format in a comment.
- `.github/dependabot.yml` opens weekly update PRs for Gradle, npm, GitHub Actions, and the base images in both Dockerfiles.
