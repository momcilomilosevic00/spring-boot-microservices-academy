#!/usr/bin/env bash
set -euo pipefail
for name in DB_URL DB_USER DB_PASSWORD TEST_DB_URL TEST_DB_USER TEST_DB_PASSWORD TEST_DB_DISPOSABLE SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME SPRING_DATASOURCE_PASSWORD SPRING_LIQUIBASE_URL SPRING_LIQUIBASE_USER SPRING_LIQUIBASE_PASSWORD SPRING_APPLICATION_JSON; do
  if [[ -v "$name" ]]; then echo "Clear $name before running tests" >&2; exit 1; fi
done
[[ -f pom.xml ]] || { echo 'Run from chapter solution directory' >&2; exit 1; }
# uuidgen is a prerequisite for this POSIX convenience script.
token=$(uuidgen | tr '[:upper:]' '[:lower:]')
password=$(uuidgen | tr -d '-' | tr '[:upper:]' '[:lower:]')$(uuidgen | tr -d '-' | tr '[:upper:]' '[:lower:]')
id=''
cleanup() {
  unset ACADEMY_RESTART_CONTAINER ACADEMY_RESTART_TOKEN ACADEMY_RESTART_PASSWORD
  if [[ "$id" =~ ^[a-f0-9]{64}$ ]]; then docker rm -f -v "$id" >/dev/null || echo "Could not remove dedicated fixture $id" >&2; fi
}
trap cleanup EXIT
id=$(docker run --detach --name "academy-restart-$token" --label "academy.test.lease=$token" \
    --publish '127.0.0.1::5432' --env POSTGRES_DB=academy_restart \
    --env POSTGRES_USER=academy_restart --env "POSTGRES_PASSWORD=$password" \
    postgres:17.12 postgres -c "academy.test_token=$token")
[[ "$id" =~ ^[a-f0-9]{64}$ ]] || { echo 'Invalid container ID' >&2; exit 1; }
export ACADEMY_RESTART_CONTAINER="$id" ACADEMY_RESTART_TOKEN="$token" ACADEMY_RESTART_PASSWORD="$password"
wait_fixture() {
  for ((i=0;i<60;i++)); do
    if docker exec "$id" pg_isready -h 127.0.0.1 -U academy_restart -d academy_restart >/dev/null; then return; fi
    sleep 2
  done
  echo 'Fixture not ready' >&2; return 1
}
wait_fixture
mvn -B -Dtest=RestartCheckpointTest -Dacademy.restart.phase=write test
docker restart "$id" >/dev/null
wait_fixture
mvn -B -Dtest=RestartCheckpointTest -Dacademy.restart.phase=read test
echo 'Restart checkpoint complete'
