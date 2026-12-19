#!/usr/bin/env bash
# Hermetic test for deploy.sh: a fake `docker`, `curl`, and `sleep` on PATH stand in for the VPS,
# so the deploy, failure, and rollback decisions run in CI without a server or a registry.
# Usage: bash deploy/deploy.test.sh
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

export FAKE_STATE
FAKE_STATE="$(mktemp -d)"
trap 'rm -rf "${FAKE_STATE}"' EXIT
mkdir -p "${FAKE_STATE}/bin" "${FAKE_STATE}/deploy"
: > "${FAKE_STATE}/deploy/compose.yml"
: > "${FAKE_STATE}/deploy/.env"

export FAKE_GOOD_SHA FAKE_BAD_SHA FAKE_THIRD_SHA
FAKE_GOOD_SHA="$(printf 'a%.0s' $(seq 1 64))"
FAKE_BAD_SHA="$(printf 'b%.0s' $(seq 1 64))"
FAKE_THIRD_SHA="$(printf 'c%.0s' $(seq 1 64))"

# The fake Docker reads the backend SHA that deploy.sh just pinned in compose.override.yml and
# behaves like the real `docker compose` on the VPS: the backend container is recreated with that
# image, and `up -d` fails by itself when the new backend never turns healthy, because the
# frontend service depends on a healthy backend. FAKE_PULL_FAILS=1 simulates a missing image.
cat > "${FAKE_STATE}/bin/docker" <<'EOF'
#!/usr/bin/env bash
set -euo pipefail
echo "docker $*" >> "${FAKE_STATE}/calls"
pinned="$(sed -n 's#.*mieterstrom-backend:\(.*\)#\1#p' "${FAKE_STATE}/deploy/compose.override.yml")"
case " $* " in
  *" pull ")
    if [[ "${FAKE_PULL_FAILS:-0}" == "1" && "${pinned}" == "${FAKE_BAD_SHA}" ]]; then
      echo "Error response from daemon: manifest unknown" >&2
      exit 1
    fi
    ;;
  *" up "*)
    printf '%s' "${pinned}" > "${FAKE_STATE}/running-sha"
    if [[ "${pinned}" == "${FAKE_BAD_SHA}" ]]; then
      echo "dependency failed to start: container backend-1 is unhealthy" >&2
      exit 1
    fi
    ;;
esac
exit 0
EOF

# The readiness probe is UP only while the healthy SHA runs. FAKE_DOWN_POLLS keeps it DOWN for
# the first N polls (a slow JVM start); FAKE_READINESS_NEVER_UP forces DOWN for the whole run.
cat > "${FAKE_STATE}/bin/curl" <<'EOF'
#!/usr/bin/env bash
set -euo pipefail
echo x >> "${FAKE_STATE}/polls"
if [[ "${FAKE_READINESS_NEVER_UP:-0}" != "1" \
      && "$(cat "${FAKE_STATE}/running-sha" 2>/dev/null || true)" == "${FAKE_GOOD_SHA}" \
      && "$(wc -l < "${FAKE_STATE}/polls")" -gt "${FAKE_DOWN_POLLS:-0}" ]]; then
  echo '{"status":"UP"}'
else
  echo '{"status":"DOWN"}'
  exit 22
fi
EOF

# The real script waits 2 seconds between its 30 readiness polls; the test must not.
printf '#!/usr/bin/env bash\nexit 0\n' > "${FAKE_STATE}/bin/sleep"
chmod +x "${FAKE_STATE}/bin/"*

fail() {
  echo "FAIL: $*" >&2
  cat "${FAKE_STATE}/output" >&2
  exit 1
}

assert_eq() { # <actual> <expected> <label>
  if [[ "$1" != "$2" ]]; then
    fail "$3: expected [$2], got [$1]"
  fi
}

assert_in_output() { # <text> <label>
  grep -q -- "$1" "${FAKE_STATE}/output" || fail "$2: output lacks [$1]"
}

pinned() { sed -n 's#.*mieterstrom-backend:\(.*\)#\1#p' "${FAKE_STATE}/deploy/compose.override.yml"; }
running() { cat "${FAKE_STATE}/running-sha" 2>/dev/null || true; }
recorded() { cat "${FAKE_STATE}/deploy/$1" 2>/dev/null || true; }
compose_calls() { grep -c -- " $1\$" "${FAKE_STATE}/calls" || true; }

fresh_server() {
  rm -rf "${FAKE_STATE}/deploy" "${FAKE_STATE}/running-sha" "${FAKE_STATE}/calls"
  mkdir -p "${FAKE_STATE}/deploy"
  : > "${FAKE_STATE}/deploy/compose.yml"
  : > "${FAKE_STATE}/deploy/.env"
}

# run <label> <expected exit> <mode> <sha> [VAR=value ...]
run() {
  local label="$1" expected="$2" mode="$3" sha="$4" rc=0
  shift 4
  : > "${FAKE_STATE}/output"
  (cd "${FAKE_STATE}/deploy" && env PATH="${FAKE_STATE}/bin:${PATH}" DEPLOY_DIR="${FAKE_STATE}/deploy" \
      "$@" bash "${HERE}/deploy.sh" o-cpu "${sha}" "${mode}") > "${FAKE_STATE}/output" 2>&1 || rc=$?
  assert_eq "${rc}" "${expected}" "${label}: exit code"
  printf 'PASS  %s\n' "${label}"
}

echo "== 1. Slow but healthy first deploy: readiness arrives on the third poll"
fresh_server
run "first deploy" 0 deploy "${FAKE_GOOD_SHA}" FAKE_DOWN_POLLS=2
assert_eq "$(running)" "${FAKE_GOOD_SHA}" "first deploy: running SHA"
assert_eq "$(recorded current-sha)" "${FAKE_GOOD_SHA}" "first deploy: current-sha"
assert_in_output "attempt 3/30" "first deploy polls until ready"

echo "== 2. The new backend never turns healthy: up -d fails, deploy.sh rolls back and fails"
: > "${FAKE_STATE}/calls"
run "broken deploy" 1 deploy "${FAKE_BAD_SHA}"
assert_eq "$(recorded previous-sha)" "${FAKE_GOOD_SHA}" "broken deploy: previous-sha recorded first"
assert_eq "$(pinned)" "${FAKE_GOOD_SHA}" "broken deploy: override pinned back"
assert_eq "$(running)" "${FAKE_GOOD_SHA}" "broken deploy: healthy SHA running again"
assert_eq "$(recorded current-sha)" "${FAKE_GOOD_SHA}" "broken deploy: current-sha untouched"
assert_eq "$(compose_calls 'up -d')" 2 "broken deploy: up -d for the new SHA and for the rollback"
assert_in_output "Rolling back to previous healthy SHA" "broken deploy announces the rollback"
assert_in_output "Rollback finished" "broken deploy confirms the rollback is ready"

echo "== 3. The image is missing from the registry: the pull fails, nothing new starts"
: > "${FAKE_STATE}/calls"
run "pull failure" 1 deploy "${FAKE_BAD_SHA}" FAKE_PULL_FAILS=1
assert_eq "$(compose_calls 'up -d')" 1 "pull failure: up -d only once, for the rollback"
assert_eq "$(pinned)" "${FAKE_GOOD_SHA}" "pull failure: override pinned back"
assert_eq "$(running)" "${FAKE_GOOD_SHA}" "pull failure: healthy SHA still running"

echo "== 4. up -d succeeds but the backend never answers ready: rollback on the readiness poll"
run "never ready" 1 deploy "${FAKE_THIRD_SHA}" FAKE_READINESS_NEVER_UP=1
assert_eq "$(pinned)" "${FAKE_GOOD_SHA}" "never ready: override pinned back"
assert_in_output "Readiness check failed" "never ready names the failed check"
assert_in_output "Rollback readiness check also failed" "never ready does not claim a healthy rollback"

echo "== 5. Manual rollback (workflow_dispatch rollback_sha) only starts the requested SHA"
run "manual rollback" 0 rollback "${FAKE_GOOD_SHA}"
assert_eq "$(recorded current-sha)" "${FAKE_GOOD_SHA}" "manual rollback: current-sha"
if grep -q "Rolling back" "${FAKE_STATE}/output"; then
  fail "manual rollback must not trigger the automatic rollback"
fi

echo "== 6. A broken very first deploy has nothing to roll back to and still fails"
fresh_server
run "broken first deploy" 1 deploy "${FAKE_BAD_SHA}"
assert_in_output "No previous SHA recorded" "broken first deploy explains why nothing was restored"
assert_eq "$(recorded current-sha)" "" "broken first deploy: no SHA recorded as current"

echo
echo "deploy.sh: all 6 scenarios passed"
