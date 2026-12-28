# Spring Boot & Microservices Academy — Volume 01 / Chapter 06

## PostgreSQL, Liquibase & Production Concurrency

- `starter/`: exact Chapter 05 solution checkpoint, including its H2 teaching labs. Do not migrate by editing the old book's solution.
- `solution/`: the cumulative Chapter 06 application, three Liquibase changesets, PostgreSQL-focused tests, and a local Compose fixture.
- `evidence/`: executed Maven output, PostgreSQL start/restart evidence, selected lab results, environment and starter identity verification.
- `VERIFICATION.md`: coverage and limits. See the companion manuscript for the questions, manual exercises and answer key.

## Start the reference solution

Prerequisites: JDK 21, Maven 3.9.12, PostgreSQL 17 for manual development (the tested patch was 17.12), or Docker with the Compose plugin. Automated PostgreSQL tests require Docker. Do not use a database containing valuable data. The integration tests clear the order and key tables; they are deliberately destructive to the dedicated lab data.

```sh
docker compose up -d
docker compose ps
mvn spring-boot:run
```

The default service URL is http://localhost:8081/api/orders. Local DB connection: jdbc:postgresql://localhost:5432/orders, user orders, password orders. The Postgres port is bound to loopback in Compose. The service supports environment variables DB_URL, DB_USER and DB_PASSWORD. An existing dedicated PostgreSQL instance is fine; create an empty orders database and role with schema permissions if not using Compose. On Windows PowerShell set `$env:DB_URL='jdbc:postgresql://localhost:5432/orders'`; on POSIX set `export DB_URL=jdbc:postgresql://localhost:5432/orders`. Set the user/password analogously. Do not commit real secrets.

Check the database with:
```sh
docker compose exec postgres psql -U orders -d orders
```

## Guarded PostgreSQL tests (v0.4)

The development Compose database **orders** is not a test database. Manual
application execution still accepts DB_URL, DB_USER and DB_PASSWORD, but
database tests reject those variables (including legacy TEST_DB_* overrides).
Use a clean test terminal, a full JDK 21, installed Maven 3.9.11 or 3.9.12 and Docker
with access to postgres:17.12. No development database needs to be running.

PowerShell (clear overrides in the test terminal only):

```powershell
'DB_URL','DB_USER','DB_PASSWORD','TEST_DB_URL','TEST_DB_USER','TEST_DB_PASSWORD',
'TEST_DB_DISPOSABLE','SPRING_DATASOURCE_URL','SPRING_DATASOURCE_USERNAME',
'SPRING_DATASOURCE_PASSWORD','SPRING_LIQUIBASE_URL','SPRING_LIQUIBASE_USER',
'SPRING_LIQUIBASE_PASSWORD','SPRING_APPLICATION_JSON','SPRING_CONFIG_LOCATION',
'SPRING_CONFIG_ADDITIONAL_LOCATION','SPRING_PROFILES_ACTIVE' | ForEach-Object {
    Remove-Item "Env:$_" -ErrorAction SilentlyContinue
}
java -version
javac -version
mvn -version
docker version
mvn -Dtest=TestDatabaseGuardTest test
mvn test
```

POSIX: unset the corresponding variables, then use the same Maven commands.
The no-Docker guard unit test is a focused check, not a substitute for the
full Docker integration suite. Do not run both commands if the full suite is
already planned and you do not need a preflight.

DatabaseTestSupport provisions one fresh, non-reusable Testcontainers
PostgreSQL server per test JVM. Before a pool or any Liquibase bean is
created it rejects unsafe overrides and verifies the server's actual database,
user, session user and randomly generated server lease through a bounded,
read-only SQL query. The guard registers explicit test-only DataSource and
SpringLiquibase beans sharing that exact datasource, disables SQL script
initialization and retains Hibernate validate. No raw JDBC URL alternative
is supported. A database name or a marker alone is insufficient. Docker is
required for DB tests; do not bypass a failed preflight. The container role is
privileged only within its disposable server. Keep the shared fixture serial.

The opt-in RestartCheckpointTest is skipped by a normal suite. To verify
durability, run the supplied script from **solution/** (not from starter):

```powershell
.\verify-restart.ps1
```

On Windows, ensure the real Apache Maven bin directory is on PATH (`Get-Command mvn.cmd`). The script calls mvn.cmd directly, checks its exit code and requires a fresh, successful Surefire report from each phase. A custom mvn.bat shim may hide nonzero exit codes. The Java Docker-inspect template uses raw Go string literals and handles absent optional mount fields; the ownership and database checks are unchanged.

POSIX (requires uuidgen):

```bash
bash verify-restart.sh
```

The script creates its own fresh container and anonymous data volume, random
credentials and lease, and an automatically allocated loopback port. Both Maven
phases independently verify Docker container ID, image, ownership label, port,
mounts and server identity/lease, and bind migrations and application data to
that fixture. The script restarts only its own container between the two Maven
JVMs; it does not run ordinary cleanup tests or mvn clean between phases.
Expected: same order ID, quantity 4, three changesets, one key and one order.
Only after both phases (or on failure) does the script attempt removal of the
new container and its anonymous volume. This never calls compose down -v on a
development database. No arbitrary external database is accepted, even with
TEST_DB_DISPOSABLE=yes. Use the supplied script, not the earlier v0.2 commands.
Test-only code protects against configuration accidents, not a hostile Docker
administrator or someone deliberately modifying the test code.

## Migration identity

The SQL filenames are 001-orders.sql, 002-idempotency.sql and 003-concurrency.sql; the changeset IDs are 001, 002 and 003, all with author academy. The path is part of the identity. No migration files or checksums are changed in v0.3.

Manual HTTP exercise (POSIX; in PowerShell use curl.exe and a JSON file):
```sh
curl -i -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: academy-test" \
  --data-binary @order.json
```
Use `{"items":[{"product":"Laptop","quantity":2}]}` in order.json. Repeat with identical contents then change quantity and repeat; observe 201, 201, 409. Existing GET/PUT/PATCH/DELETE routes remain.

## Scope and policy

- Initial create and replay use 201 + Location and return the **current** resource. Deletion retains a key tombstone until expiry. A key is reusable at expiry.
- Normalization uses exact product equality, checked addition, sorted grouping and framed SHA-256. No trim/case-folding.
- Parent-row pessimistic locking powers the HTTP mutations; aggregate marker + @Version protect cooperating optimistic writers. The optimistic retry component is lab-only, not an alternate public endpoint.
- H2-specific Chapter 5 tests remain byte-identical in the starter; Chapter 6 solution tests target the real PostgreSQL behavior. The v0.3 test-safety fixture uses Testcontainers from Chapter 6; Chapter 7 explains it in depth.
- Compose file is a reproducible local setup example, not a production deployment; the recorded verification used native PostgreSQL binaries from the Zonky distribution, not Docker. The Maven commands are IDE-independent.
- No server-side secrets, private datasets or database binary distributions are included in the archive.

The project is a modular teaching service. Tenant scoping, ETags/If-Match, audit/security, production sizing and safe external side effects need additional design before deployment.
