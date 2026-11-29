#!/usr/bin/env bash
# Run only against the disposable full-profile test project passed by the caller.
set -euo pipefail
project=${1:?Pass the name of a disposable ticketing-f6-test-* project}
[[ "$project" == ticketing-f6-test-?* ]] || { echo "Expected a disposable ticketing-f6-test-* project" >&2; exit 2; }
compose=(docker compose -p "$project" --profile full)
api=http://127.0.0.1:${TICKETING_API_PORT:-8080}/actuator/health
notifications=http://127.0.0.1:${NOTIFICATION_SERVICE_PORT:-8081}/actuator/health

check() {
  local url=$1 expected=$2 status deadline=$((SECONDS + 100))
  while (( SECONDS < deadline )); do
    status=$(curl --noproxy '*' --silent --max-time 40 --output /dev/null --write-out '%{http_code}' "$url") || status=000
    if [[ "$status" == "$expected" ]]; then
      echo "$url HTTP $status"
      return
    fi
    sleep 2
  done
  echo "$url expected $expected, last response $status" >&2
  return 1
}

[[ "$("${compose[@]}" port ticketing-api 8080)" == "127.0.0.1:${TICKETING_API_PORT:-8080}" ]]
[[ "$("${compose[@]}" port notification-service 8081)" == "127.0.0.1:${NOTIFICATION_SERVICE_PORT:-8081}" ]]
check "$api/readiness" 200
check "$notifications/readiness" 200
trap '"${compose[@]}" start postgres redis kafka mongodb' EXIT
"${compose[@]}" stop redis kafka
check "$api/readiness" 200
check "$notifications/readiness" 200
"${compose[@]}" stop postgres
check "$api/liveness" 200
check "$api/readiness" 503
check "$notifications/readiness" 200
"${compose[@]}" start postgres
check "$api/readiness" 200
"${compose[@]}" stop mongodb
check "$notifications/liveness" 200
check "$notifications/readiness" 503
check "$api/readiness" 200
"${compose[@]}" start postgres redis kafka mongodb
check "$api/readiness" 200
check "$notifications/readiness" 200
trap - EXIT
