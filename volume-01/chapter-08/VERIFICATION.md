# Chapter 08 — Technical verification

> **v0.4 follow-up (26 December 2026):** Windows v0.3 evidence: Chapter 6 targeted 8/8 passed; unsafe DB_URL rejected; Chapter 8 standard build 67 passed, 1 opt-in skipped. Chapter 8 opt-in WRITE and READ passed after the local Java/driver fixes. The shipped Java fix matches the tested file byte for byte. The author subsequently completed the final v0.4 Chapter 8 standard regression on Windows (68 discovered, 67 passed, zero failures/errors, one intentional opt-in skip; JAR packaged), and both phases of the shipped portable PowerShell restart driver (WRITE id=1, READ unchanged id=1, three changesets; both BUILD SUCCESS). The Chapter 8 run covers inherited fixtures but is not a new standalone run of every earlier chapter. See the volume-level v0.4 report. All original chapter results below remain historical.

> **v0.3 status:** Results below are historical (before the new test-only safety fixture). The previous external/native database and alternate-POM reproduction commands are archival only and must not be run against v0.3. Use solution/README.md and the v0.3 final verification report. No new Maven, Docker or PostgreSQL suite was executed in this environment.

Date: 23 December 2026 (Europe/Belgrade).

## Result
Final clean solution build: **61 tests discovered, 60 passed, 0 failed,
0 errors, 1 skipped**. The inherited opt-in RestartCheckpointTest was skipped;
the packaged-JAR restart/replay scenario below was independently executed.
All six newly added tests passed alongside the 54 previously passing tests.

| Test class | Passed | Scope |
| --- | ---: | --- |
| OrderEntityTest | 10 | Inherited domain |
| FingerprintTest | 4 | Inherited fingerprint |
| OrderPersistenceServiceTest | 4 | Inherited Mockito |
| OrderControllerTest | 9 | Inherited HTTP slice |
| OrderJpaTest | 6 | Inherited PostgreSQL JPA |
| OrderHttpTest | 4 | Inherited full HTTP + concurrency |
| PostgresLabTest | 16 | Inherited PostgreSQL labs |
| SchedulingWiringTest | 1 | Inherited infrastructure |
| CorrelationIdFilterTest | 3 | New filter success/error/cleanup |
| ObservabilityHttpTest | 3 | New real HTTP + metrics + transactional event |
| RestartCheckpointTest | 0 | Opt-in; one skipped |

The Chapter 7 solution directory is the unchanged Chapter 8 starter. Recursive
diff identity is recorded in starter-identity.txt. Only one existing production
Java class changes (DurableIdempotencyService), three observability classes are
added, and the properties and POM are extended. No migration or REST route changes.
The prior starter was not needlessly rebuilt; the solution regression suite
re-executes all standard inherited tests. The persisted code has no mutation.

## Actual measured outcomes

1. Normal Actuator health, /livez and /readyz HTTP 200; /actuator/env HTTP 404.
   Real HTTP metric included COUNT=51, TOTAL_TIME=4.733101674 seconds and
   MAX=0.323178014 seconds (shared test context; this is not a performance
   benchmark). Tag values used URI templates.
2. First order increment +1, five identical replays +0, conflicting payload
   HTTP 409 +0, second new key +1. Two committed orders in the focused test.
3. Synthetic event publication in a transaction that was rolled back and outside
   a transaction both left the counter unchanged. The first assertion inside
   the transaction also confirmed no early increment.
4. Supplied correlation ID returned on HTTP response. UUID generated for a
   missing header; direct filter tests also cover invalid/duplicate headers,
   exception cleanup and restoring previous context. JSON creation entries in
   final-clean-build.log include lab-a and lab-b and HTTP worker thread names.
5. Deliberate B1 regression in a temporary copy: removed cleanup body. All
   three filter tests failed with stale or improperly restored MDC. Restored
   source, reran focused tests: three passed. Final solution was not mutated.
6. Packaged JAR was built successfully. Started a real PostgreSQL process and
   application, stopped ONLY PostgreSQL: /livez 200 UP, /readyz and aggregate
   health 503 DOWN, /hello 200. Restarted same DB; readiness recovered to
   200 UP while Java kept the same PID. Runtime override of Hikari connection
   timeout to 2 seconds accelerated outage detection; solution default is unchanged.
7. Created a new order; observed one row and counter 0 -> 1. Five replays and
   a changed payload added no rows and no increments. Sent SIGTERM. JSON logs
   show graceful shutdown commencing/completing and Hikari closure.
8. Started the packaged JAR again against the same PostgreSQL data: counter
   reset to 0, replay returned same Location (/api/orders/152), one row remained
   and counter stayed 0. This is a retry-after-restart simulation, not a
   precisely timed network response loss. Both processes stopped normally.

## Environment and remaining checks

Java 21.0.13.1 OpenJDK (runtime, no javac), Maven 3.9.12, Spring Boot 4.2.0,
PostgreSQL 17.12, Mockito 5.24.0, Testcontainers 2.0.5. Reused existing Maven
cache from Chapter 7; resolved only new dependencies/plugins. A fresh native
PostgreSQL cluster was initialized for the tests. Docker was unavailable.
The evidence POM adds the Eclipse compiler (ECJ 3.46.0 via Plexus 2.17.0) to
the otherwise standard, unchanged-stack solution dependency/plugin setup.
Mockito used an explicit javaagent. The application JAR package and runtime
checks used that same compiled code.

Not executed in the historical Linux/ECJ run: Docker/Testcontainers startup route and standard javac build (subsequently exercised by the author in the final Chapter 8 run); actual
Kubernetes deployment and probe timing, optional B2 asynchronous mutation,
optional active-request shutdown timeout mismatch and a controlled lost
network response at the exact commit boundary. The relevant examples are
reasoned expected outcomes, not claimed measured results. The prod profile
exposure is configuration-reviewed but not independently exercised against
a live external network or authentication policy. No Prometheus backend was
deployed; those queries are previews. This is not a security audit, performance
benchmark or production certification.

The final author-executed standard JDK/Docker build and portable restart gate passed as recorded above. Optional experiments remain unexecuted; deployment/security requirements must be validated for a real deployment, not inferred from this educational gate.

## Reproduce on the alternate environment

Copy evidence/verification-pom.xml beside solution/pom.xml. Provide a
disposable PostgreSQL 17.12 connection via TEST_DB_URL, TEST_DB_USER,
TEST_DB_PASSWORD and TEST_DB_DISPOSABLE=yes (see solution/README.md).
Use your local Mockito jar, not the environment-specific path in the logs.

```bash
mvn -f verification-pom.xml "-DargLine=-javaagent:/path/to/mockito-core-5.24.0.jar" clean test
mvn -f verification-pom.xml -DskipTests package
```

Runtime lab uses a packaged JAR against a disposable native database on
loopback. Follow Chapter 8 labs 8.2, 8.4, 8.5, 8.6 and 8.7; for quick recovery
checks optionally use --spring.datasource.hikari.connection-timeout=2000.
Never stop a real production database to run these labs.

## Evidence index

- final-clean-build.log and test-results/: aggregate and individual results.
- package.log: actual executable JAR packaging.
- postgres-init.log, postgres-tests.log: fresh native database and test execution.
- runtime-results.log: the precise measured scenario outcomes and process PIDs.
- runtime-app-1.log, runtime-app-2.log, runtime-postgres.log: raw runtime logs.
- b1-mutation.log, b1-exit.txt, b1-restored.log: failed mutant and restored test.
- starter-identity.txt, source-diff.txt: continuity and tracked delta.
- dependency-resolution.log, environment.txt, verification-pom.xml: toolchain.
- pdf-check.txt: final PDF layout and readability verification.

## Targeted Corrections v0.2 — documentation only

The historical execution results above are unchanged. Clarified development versus disposable database selection, restart rules and safety boundaries. SQL migration identities remain academy:001, academy:002 and academy:003 (filenames 001-orders.sql, 002-idempotency.sql and 003-concurrency.sql). No migration, application source, POM or test-source change was made to this chapter. No PostgreSQL or Docker tests were rerun in this phase.
