# Mieterstrom Platform (Demo)

Public demo of a German Mieterstrom tenant portal for the fictional supplier **MUSTER company GmbH**.
See [docs/technical-specification.md](docs/technical-specification.md) for the normative specification.

## Pinned Toolchain & Versions

| Component | Version |
| --- | --- |
| Java | 25 |
| Gradle | 9.9.4 |
| Spring Boot | 4.2.0 |
| Spring Dependency Management plugin | 1.1.7 |
| Spotless plugin | 8.12.0 (Palantir Java Format 2.103.0) |
| JaCoCo | 0.8.16 |
| ArchUnit | 1.5.1 |
| SonarQube Gradle plugin | 7.6.0.18749 |
| Git metadata | Native `git` Gradle task (SHA-256 compatible) + `springBoot.buildInfo()` |
| PostgreSQL | 17 (`postgres:17-alpine`) |
| Node.js / npm | 22.22.0 / 10.9.4 |

## Demo Credentials

Public demo account (read-only demo — visitor edits are validated and rejected with `403 DEMO_READ_ONLY`):

- Username: `demo-user`
- Password: `demo-user123`

## Local Development

```bash
docker compose -f deploy/compose.local.yml up -d postgres
./gradlew :backend:bootRun
```

## Tests & Checks

```bash
./gradlew :backend:spotlessCheck :backend:test :backend:jacocoTestReport
```
