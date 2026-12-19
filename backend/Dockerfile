# syntax=docker/dockerfile:1

FROM eclipse-temurin:25-jdk AS builder
WORKDIR /workspace

ARG GIT_COMMIT=unknown
ARG GIT_BRANCH=main
ENV GIT_COMMIT=${GIT_COMMIT}
ENV GIT_BRANCH=${GIT_BRANCH}

COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
COPY openapi/openapi.yaml ./openapi/openapi.yaml
COPY backend/build.gradle.kts ./backend/build.gradle.kts

RUN chmod +x ./gradlew && ./gradlew :backend:dependencies --no-daemon

COPY backend/src ./backend/src

RUN ./gradlew :backend:bootJar --no-daemon -x test \
    && cp backend/build/libs/*.jar /workspace/app.jar

FROM eclipse-temurin:25-jre AS runtime
WORKDIR /app

# CI passes a new value on every run and re-run. The package upgrade below must never come from
# the build cache: a cached layer keeps the package versions of the day it was built, and the
# Trivy image scan fails as soon as a fix for one of them is published. Only this layer is
# rebuilt each run; the builder stage above stays cached.
ARG PACKAGE_REFRESH=0

# apt-get upgrade: the CI image scan fails on every fixed CRITICAL/HIGH package CVE, so the
# runtime layer is brought up to date here instead of ignoring findings.
# /usr/bin/pebble: a Go binary that the Ubuntu 26.04 base ships outside of any package. This image
# never runs it, and Trivy flags its built-in Go standard library whenever a Go CVE is published.
RUN echo "package refresh ${PACKAGE_REFRESH}" \
    && apt-get update \
    && apt-get upgrade -y --no-install-recommends \
    && rm -rf /var/lib/apt/lists/* \
    && rm -f /usr/bin/pebble \
    && groupadd --system --gid 10001 appuser \
    && useradd --system --uid 10001 --gid appuser --no-create-home appuser

COPY --from=builder --chown=appuser:appuser /workspace/app.jar /app/app.jar

USER appuser
EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
