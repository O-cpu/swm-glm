#!/usr/bin/env bash
set -euo pipefail

# Deploy or roll back SHA-pinned Mieterstrom images in /opt/mieterstrom.
# Usage:
#   ./deploy.sh <owner> <target_sha> [rollback]
#
# Always exits 0 only when the target SHA is running and ready. A failed deploy leaves the
# previous healthy SHA running (when there is one) and exits 1.

OWNER="${1:?GHCR owner required}"
TARGET_SHA="${2:?Full git SHA required}"
MODE="${3:-deploy}"

DEPLOY_DIR="${DEPLOY_DIR:-/opt/mieterstrom}"
cd "${DEPLOY_DIR}"

if [[ ! -f compose.yml || ! -f .env ]]; then
  echo "Missing compose.yml or .env in ${DEPLOY_DIR}" >&2
  exit 1
fi

COMPOSE=(docker compose -f compose.yml -f compose.override.yml)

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
# Neither command may abort the script: `pull` fails when an image is missing from the registry,
# and `up -d` fails by itself when the new backend never turns healthy (the frontend service
# depends on a healthy backend and is then not started). Both must reach the rollback below,
# otherwise the site stays on the broken SHA.
write_override "${TARGET_SHA}"
DEPLOY_FAILED=0
"${COMPOSE[@]}" pull || DEPLOY_FAILED=1
if [[ "${DEPLOY_FAILED}" -eq 0 ]]; then
  "${COMPOSE[@]}" up -d || DEPLOY_FAILED=1
fi

# Step 4 + 6: Poll localhost-only readiness probe 30 times every 2 seconds, then record the SHA.
if [[ "${DEPLOY_FAILED}" -eq 0 ]] && check_readiness; then
  printf '%s\n' "${TARGET_SHA}" > current-sha
  echo "Deployment succeeded for SHA ${TARGET_SHA}"
  exit 0
fi

# Step 5: Automatic rollback on a failed pull, start, or readiness check.
if [[ "${DEPLOY_FAILED}" -eq 0 ]]; then
  echo "Readiness check failed for SHA ${TARGET_SHA}" >&2
else
  echo "Pull or start of SHA ${TARGET_SHA} failed" >&2
fi

if [[ "${MODE}" != "rollback" && -f previous-sha ]]; then
  PREVIOUS_SHA="$(cat previous-sha)"
  if [[ -n "${PREVIOUS_SHA}" && "${PREVIOUS_SHA}" != "${TARGET_SHA}" ]]; then
    echo "Rolling back to previous healthy SHA ${PREVIOUS_SHA}..." >&2
    write_override "${PREVIOUS_SHA}"
    "${COMPOSE[@]}" up -d || echo "Starting ${PREVIOUS_SHA} reported an error" >&2
    if check_readiness; then
      echo "Rollback finished: SHA ${PREVIOUS_SHA} is ready again" >&2
    else
      echo "Rollback readiness check also failed" >&2
    fi
  else
    echo "No different previous SHA to roll back to" >&2
  fi
else
  echo "No previous SHA recorded; nothing to roll back to" >&2
fi

exit 1
