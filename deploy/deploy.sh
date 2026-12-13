#!/usr/bin/env bash
set -euo pipefail

# Deploy or roll back SHA-pinned Mieterstrom images in /opt/mieterstrom.
# Usage:
#   ./deploy.sh <owner> <target_sha> [rollback]

OWNER="${1:?GHCR owner required}"
TARGET_SHA="${2:?Full git SHA required}"
MODE="${3:-deploy}"

DEPLOY_DIR="${DEPLOY_DIR:-/opt/mieterstrom}"
cd "${DEPLOY_DIR}"

if [[ ! -f compose.yml || ! -f .env ]]; then
  echo "Missing compose.yml or .env in ${DEPLOY_DIR}" >&2
  exit 1
fi

write_override() {
  local sha="$1"
  cat > compose.override.yml <<EOF
services:
  backend:
    image: ghcr.io/${OWNER}/mieterstrom-backend:${sha}
  frontend:
    image: ghcr.io/${OWNER}/mieterstrom-frontend:${sha}
EOF
}

check_readiness() {
  for attempt in $(seq 1 30); do
    if curl -sf http://127.0.0.1:8080/actuator/health/readiness | grep -q '"UP"'; then
      echo "Backend readiness UP (attempt ${attempt}/30)"
      return 0
    fi
    sleep 2
  done
  return 1
}

# Step 1: Record the currently running healthy SHA before deploying a new version.
if [[ "${MODE}" != "rollback" && -f current-sha ]]; then
  if curl -sf http://127.0.0.1:8080/actuator/health/readiness | grep -q '"UP"'; then
    cp current-sha previous-sha
  fi
fi

# Step 2-3: Pin both images to the target SHA, pull, and start.
write_override "${TARGET_SHA}"
docker compose -f compose.yml -f compose.override.yml pull
docker compose -f compose.yml -f compose.override.yml up -d

# Step 4: Poll localhost-only readiness probe 30 times every 2 seconds.
if check_readiness; then
  printf '%s\n' "${TARGET_SHA}" > current-sha
  echo "Deployment succeeded for SHA ${TARGET_SHA}"
  exit 0
fi

# Step 5: Automatic rollback on failed readiness check.
echo "Readiness check failed for SHA ${TARGET_SHA}" >&2
if [[ "${MODE}" != "rollback" && -f previous-sha ]]; then
  PREVIOUS_SHA="$(cat previous-sha)"
  if [[ -n "${PREVIOUS_SHA}" && "${PREVIOUS_SHA}" != "${TARGET_SHA}" ]]; then
    echo "Rolling back to previous healthy SHA ${PREVIOUS_SHA}..." >&2
    write_override "${PREVIOUS_SHA}"
    docker compose -f compose.yml -f compose.override.yml up -d
    check_readiness || echo "Rollback readiness check also failed" >&2
  fi
fi

exit 1
