# syntax=docker/dockerfile:1

FROM node:22-alpine AS builder
WORKDIR /app

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci

COPY frontend/ ./
RUN npm run build

FROM golang:1.27-alpine AS caddy-builder
ARG CADDY_VERSION=v2.11.9
RUN apk add --no-cache git
WORKDIR /src
RUN git clone --depth 1 --branch "${CADDY_VERSION}" https://github.com/caddyserver/caddy.git . \
    && go get github.com/klauspost/compress@v1.20.2 golang.org/x/net@v0.65.0 \
    && go mod tidy \
    && CGO_ENABLED=0 go build -trimpath -ldflags="-s -w" -o /usr/bin/caddy ./cmd/caddy

FROM caddy:2-alpine AS runtime

# CI passes a new value on every run and re-run. The package upgrade below must never come from
# the build cache: a cached layer keeps the package versions of the day it was built, and the
# Trivy image scan fails as soon as a fix for one of them is published. Only this layer is
# rebuilt each run; the build stages above stay cached.
ARG PACKAGE_REFRESH=0
RUN echo "package refresh ${PACKAGE_REFRESH}" \
    && apk update \
    && apk upgrade --no-cache
COPY --from=caddy-builder /usr/bin/caddy /usr/bin/caddy
COPY --from=builder /app/dist /srv
COPY deploy/Caddyfile /etc/caddy/Caddyfile

EXPOSE 80 443
