# Mieterstrom Platform (Demo)

Public demo of a German Mieterstrom tenant portal for the fictional supplier **MUSTER company GmbH**.
See [docs/technical-specification.md](docs/technical-specification.md) for the normative specification.

## Pinned Toolchain & Versions

| Component | Version |
| --- | --- |
| Java | 25 |
| Gradle | 9.9.4 |
| Spring Boot | 4.2.0 |
| Spring Security | 7.2.0 (via Spring Boot 4.2.0 BOM) |
| Spring Dependency Management plugin | 1.1.7 |
| OpenAPI Generator Gradle plugin | 7.14.0 (`interfaceOnly`, OpenAPI 3.1 contract) |
| Springdoc OpenAPI WebMVC UI | 3.2.1 (serves `openapi/openapi.yaml` at `/v3/api-docs` & `/swagger-ui`) |
| Redocly CLI | `@redocly/cli@2.91.0` |
| Bouncy Castle (`bcprov-jdk18on`) | 1.87 (Argon2id runtime for `Argon2PasswordEncoder`) |
| Apache PDFBox | 3.0.8 (with embedded Liberation Sans TTF, SIL OFL) |
| Spotless plugin | 8.12.0 (Palantir Java Format 2.103.0) |
| JaCoCo | 0.8.16 |
| ArchUnit | 1.5.1 |
| SonarQube Gradle plugin | 7.6.0.18749 |
| Git metadata | Native `git` Gradle task (SHA-256 compatible) + `springBoot.buildInfo()` |
| PostgreSQL | 17 (`postgres:17-alpine`) |
| Node.js / npm | 22.22.0 / 10.9.4 |

### Password Hashing (Argon2id)

Passwords are hashed using Spring Security 7.2.0's `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()`:

- Algorithm: Argon2id
- Salt length: 16 bytes
- Hash length: 32 bytes
- Parallelism: 1
- Memory: 16384 KiB
- Iterations: 2

## Demo Credentials

Public demo account (intentionally public, read-only demo — visitor write requests are validated and rejected with `403 DEMO_READ_ONLY`):

- Username: `demo-user`
- Password: `demo-user123`

## Local Development

### 1. Generate local RSA-2048 JWT keys (once, do not commit)

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out jwt-private.pem && openssl pkey -in jwt-private.pem -pubout -out jwt-public.pem
```

`*.pem` is listed in `.gitignore`. Export the PEM contents before starting the backend (the backend never generates keys at startup):

```bash
export JWT_PRIVATE_KEY_PEM="$(cat jwt-private.pem)"
export JWT_PUBLIC_KEY_PEM="$(cat jwt-public.pem)"
```

### 2. Start PostgreSQL and Backend

```bash
docker compose -f deploy/compose.local.yml up -d postgres
./gradlew :backend:bootRun
```

Public endpoints when running locally:
- Swagger UI: `http://localhost:8080/swagger-ui`
- OpenAPI spec (JSON / YAML): `http://localhost:8080/v3/api-docs` / `http://localhost:8080/v3/api-docs.yaml`
- Public build info: `http://localhost:8080/api/v1/public/build`

## Tests & Checks

```bash
npx --yes @redocly/cli@2.91.0 lint openapi/openapi.yaml --config openapi/redocly.yaml
./gradlew :backend:spotlessCheck :backend:test :backend:jacocoTestReport
```

## Operator Setup (CI / SonarCloud)

To activate the SonarCloud quality gate in `.github/workflows/ci.yml`:
1. Create a SonarCloud project linked to this repository.
2. Add repository secret `SONAR_TOKEN`.
3. Optionally set repository variables `SONAR_PROJECT_KEY` and `SONAR_ORGANIZATION` if they differ from the `<owner>_<repo>` / `<owner>` defaults.
