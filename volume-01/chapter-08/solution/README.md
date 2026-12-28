# Spring Boot & Microservices Academy — Chapter 08
## Production Readiness & Observability

This is the completed Chapter 8 Order Service. The starter in the archive
is the unchanged Chapter 7 checkpoint. See ../VERIFICATION.md for measured
results and limitations. The solution intentionally exposes health and
metrics for local learning; the prod profile exposes health only and is
not a substitute for authentication or network restrictions.

## Chapter 8 quick start

Use a dedicated development database, not the destructive test database.

```bash
docker compose up -d
mvn spring-boot:run
```

Open http://localhost:8081/actuator/health and /actuator/metrics/orders.created.
See Chapter 8 labs for outage/recovery and retry/restart experiments.
For focused tests run:

```bash
mvn -Dtest=CorrelationIdFilterTest test
mvn -Dtest=ObservabilityHttpTest test
```

The final solution is synchronous; the optional async experiment and shutdown
test route are not enabled. Keep management routes private.

## Prerequisites and normal run

Java 21 JDK (not only JRE), Maven 3.9.12, Spring Boot 4.2.0, Docker with registry access.
From this directory:

```bash
java -version
mvn -version
docker version
mvn clean test
```

Use the clean-terminal instructions below before running the suite.

The shared test infrastructure starts a disposable PostgreSQL 17.12 Testcontainers
database when a database test runs. Liquibase runs the production changelog; JPA
validates the mappings. Testcontainers 2.0.5 is managed by Spring Boot.

The standard suite includes plain unit tests, MockMvc, DataJpaTest, random-port
HTTP and the inherited concurrency tests. Keep database classes serial; the
fixture shares a single database per test JVM. Do not configure JUnit parallel
execution. There is one intentionally opt-in restart test from Chapter 6.

## Focused test runs

```bash
mvn -Dtest=OrderEntityTest,FingerprintTest,OrderPersistenceServiceTest test
mvn -Dtest=OrderControllerTest test
mvn -Dtest=OrderJpaTest test
mvn -Dtest=OrderHttpTest test
mvn -Dtest=PostgresLabTest test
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

## Mockito agent

If the environment disallows dynamic JVM agent attachment, explicitly load
the Mockito 5.24.0 agent at JVM startup. Use the downloaded mockito-core jar
in your Maven local repository. For example, in PowerShell:

```powershell
$agent = "$env:USERPROFILE\.m2\repository\org\mockito\mockito-core\5.24.0\mockito-core-5.24.0.jar"
mvn "-DargLine=-javaagent:`"$agent`"" test
```

For POSIX with a default Maven local repository:

```bash
agent="$HOME/.m2/repository/org/mockito/mockito-core/5.24.0/mockito-core-5.24.0.jar"
mvn "-DargLine=-javaagent:\"$agent\"" test
```

Use the actual local repository if Maven is configured differently. This is
a test JVM argument, not a production application option.

## Deliberate regression (Chapter 8 B1 — correlation context)

In a throwaway copy of solution, temporarily remove the finally cleanup of correlationId in CorrelationIdFilter. Run:

```bash
mvn -Dtest=CorrelationIdFilterTest test
```

Predict the failure of the exception-path cleanup assertion and inspect the tests for prior-context restoration. Restore the original implementation and repeat the focused test. These tests do not require a database. The prior Chapter 8 evidence records the deliberate mutation and restore; no mutation is included in the corrected archive.

## Inherited Chapter 7 regression (B3)

On a throwaway copy, remove the fetch keyword in OrderRepository.findAllWithItems,
then run `mvn -Dtest=OrderJpaTest#nPlusOneRegression test`.
Restore the query and rerun. The expected failing count is four instead of one.
The distributed solution contains the restored query.

## Source continuity

The REST API, database schema and migrations are unchanged. New business
telemetry is published only from the durable idempotency new-create branch.
The standard solution POM uses javac with a Java 21 JDK. The evidence-only
alternate POM records the ECJ fallback used in the verification environment.

## Volume 1 limits

This is a teaching service, not a production-certified platform. No production authentication/authorization, tenant-scoped key policy, enforced maxOrders quota, actual payment, pagination, client ETag/If-Match, durable outbox, cross-service events, external monitoring backend or production Kubernetes/security deployment is implemented. Metrics and local transaction events are process-local. Keep the service private and treat those items as later-volume design boundaries.
