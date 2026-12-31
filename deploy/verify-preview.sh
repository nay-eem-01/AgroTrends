#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."
shopt -s nullglob
api_jars=(agrotrends-api/target/agrotrends-api-*.jar)
if (( ${#api_jars[@]} != 1 )); then
    echo 'Build one modular API JAR with Maven before running this check.' >&2
    exit 1
fi

preview="agrotrends-preview-$(openssl rand -hex 8)"
database="${preview}-db"
api="${preview}-api"
image="${preview}:local"
preview_context=$(mktemp -d)
export POSTGRES_PASSWORD
POSTGRES_PASSWORD=$(openssl rand -hex 24)

cleanup_preview() {
    local result=$?
    trap - EXIT
    if (( result != 0 )); then
        docker logs --tail 60 "$api" >&2 || true
    fi
    if [[ ${api_created:-} ]]; then docker rm --force --volumes "$api" >/dev/null || result=1; fi
    if [[ ${database_created:-} ]]; then docker rm --force --volumes "$database" >/dev/null || result=1; fi
    if [[ ${network_created:-} ]]; then docker network rm "$preview" >/dev/null || result=1; fi
    if [[ ${image_created:-} ]]; then docker image rm "$image" >/dev/null || result=1; fi
    rm -f -- "$preview_context/app.jar"
    rmdir -- "$preview_context"
    exit "$result"
}
trap cleanup_preview EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

cp -- "${api_jars[0]}" "$preview_context/app.jar"
docker build --file agrotrends-api/Dockerfile.preview --tag "$image" "$preview_context"
image_created=1
docker network create "$preview" >/dev/null
network_created=1
docker create --name "$database" --network "$preview" --network-alias postgres \
    --env POSTGRES_DB=preview --env POSTGRES_USER=preview --env POSTGRES_PASSWORD \
    pgvector/pgvector:pg17 >/dev/null
database_created=1
docker start "$database" >/dev/null

wait_for() {
    for ((attempt = 0; attempt < 60; attempt++)); do
        if "$@"; then return 0; fi
        sleep 1
    done
    echo "Timed out waiting for $1" >&2
    return 1
}

query_preview_database() {
    docker exec "$database" psql -X -v ON_ERROR_STOP=1 -U preview -d preview -Atc "$1"
}

wait_for docker exec "$database" pg_isready -q -h 127.0.0.1 -U preview -d preview
[[ $(query_preview_database "SELECT count(*) FROM pg_tables WHERE schemaname = 'public'") == 0 ]]

export AGROTRENDS_PREVIEW_DB_PASSWORD="$POSTGRES_PASSWORD"
export JWT_SECRET
JWT_SECRET=$(openssl rand -hex 32)
docker create --name "$api" --network "$preview" --publish 127.0.0.1::8080 \
    --read-only --tmpfs /tmp \
    --env AGROTRENDS_PREVIEW_DB_URL=jdbc:postgresql://postgres:5432/preview \
    --env AGROTRENDS_PREVIEW_DB_USER=preview --env AGROTRENDS_PREVIEW_DB_PASSWORD --env JWT_SECRET \
    "$image" >/dev/null
api_created=1
unset POSTGRES_PASSWORD AGROTRENDS_PREVIEW_DB_PASSWORD JWT_SECRET

verify_preview_http() {
    local address
    address=$(docker port "$api" 8080/tcp)
    wait_for curl --fail --silent --max-time 2 --output /dev/null "http://$address/actuator/health/readiness"
    curl --fail --silent --show-error --max-time 2 "http://$address/actuator/health/readiness" |
        python3 -c 'import json, sys; sys.exit(json.load(sys.stdin) != {"status": "UP"})'
    [[ $(curl --silent --show-error --max-time 2 --output /dev/null --write-out '%{http_code}' "http://$address/actuator/health") == 403 ]]
    [[ $(curl --silent --show-error --max-time 2 --output /dev/null --write-out '%{http_code}' "http://$address/api/user/me") == 401 ]]
}

verify_migration_history() {
    query_preview_database 'SELECT installed_rank, version, checksum, installed_on, success FROM flyway_schema_history ORDER BY installed_rank'
}

docker start "$api" >/dev/null
verify_preview_http
[[ $(query_preview_database "SELECT count(*) FROM pg_extension WHERE extname = 'vector'") == 1 ]]
history=$(verify_migration_history)
[[ $(query_preview_database 'SELECT count(*) FROM flyway_schema_history WHERE version IS NOT NULL AND success') -gt 0 ]]

docker restart "$api" >/dev/null
verify_preview_http
[[ $(verify_migration_history) == "$history" ]]
echo 'Preview API passed cold boot, readiness, route denial, and migration restart checks.'
