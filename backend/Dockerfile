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

RUN apt-get update \
    && apt-get upgrade -y --no-install-recommends \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 appuser \
    && useradd --system --uid 10001 --gid appuser --no-create-home appuser

COPY --from=builder --chown=appuser:appuser /workspace/app.jar /app/app.jar

USER appuser
EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
