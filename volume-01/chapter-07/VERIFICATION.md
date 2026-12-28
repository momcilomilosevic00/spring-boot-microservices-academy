# Chapter 07 — Technical verification

> **v0.4 follow-up (26 December 2026):** Windows v0.3 evidence: Chapter 6 targeted 8/8 passed; unsafe DB_URL rejected; Chapter 8 standard build 67 passed, 1 opt-in skipped. Chapter 8 opt-in WRITE and READ passed after the local Java/driver fixes. The shipped Java fix matches the tested file byte for byte. The author subsequently completed the final v0.4 Chapter 8 standard regression on Windows (68 discovered, 67 passed, zero failures/errors, one intentional opt-in skip; JAR packaged), and both phases of the shipped portable PowerShell restart driver (WRITE id=1, READ unchanged id=1, three changesets; both BUILD SUCCESS). The Chapter 8 run covers inherited fixtures but is not a new standalone run of every earlier chapter. See the volume-level v0.4 report. All original chapter results below remain historical.

> **v0.3 status:** Results below are historical (before the new test-only safety fixture). The previous external/native database and alternate-POM reproduction commands are archival only and must not be run against v0.3. Use solution/README.md and the v0.3 final verification report. No new Maven, Docker or PostgreSQL suite was executed in this environment.


Date: 2026-12-23 (Europe/Belgrade).

## Outcome

Final clean run: **55 discovered, 54 passed, 0 failed, 0 errors, 1 skipped**.
The intentionally opt-in Chapter 6 database restart checkpoint was not rerun.
All other inherited tests and all new standard tests executed, on an empty
native PostgreSQL 17.12 database whose three Liquibase changesets ran at startup.

| Test class | Passed | Scope |
| --- | ---: | --- |
| OrderEntityTest | 10 | Plain domain |
| FingerprintTest | 4 | Canonical hash; includes previous three |
| OrderPersistenceServiceTest | 4 | Mockito |
| OrderControllerTest | 9 | MockMvc |
| OrderJpaTest | 6 | PostgreSQL/JPA slice |
| OrderHttpTest | 4 | Actual random-port HTTP, database |
| PostgresLabTest | 16 | Inherited PostgreSQL experiments |
| SchedulingWiringTest | 1 | Inherited scheduling wiring |
| RestartCheckpointTest | 0 | 1 intentionally skipped |

## Actual observed outcomes

- Liquibase applied 001-orders, 002-idempotency, 003-concurrency to empty DB.
- Ten domain invariants, fingerprint vectors, generated-ID mapping, MVC validation and response contracts passed.
- Flush/clear reload, orphan removal, parent deletion and named PostgreSQL unique/check constraints passed.
- CHECK violation SQLSTATE 23514; attempted parent and child records rolled back.
- Prepared statement comparison: lazy traversal 4, explicit fetch 1.
- HTTP create and replay returned 201 with a common Location; changed payload 409, committed quantity remained 2.
- Twenty same-key HTTP requests: 20 successful 201 responses, one distinct ID and one committed order, key and child.
- Twenty HTTP additions: 20 successful 200 responses, quantity 2 -> 22, version 0 -> 20, one child.
- Explicit negative regression B3: removed fetch keyword in a separate temporary copy. Expected one statement but received four; Surefire failed. Restored query, focused test passed. Source in final archive was never mutated.
- B1/B2, optional additional exercises, Docker pull/startup and historical two-phase restart not executed for this chapter.

## Actual tools and limitations

Java 21.0.13.1 OpenJDK (Debian) **runtime**, Maven 3.9.12, Spring Boot 4.2.0,
Spring Framework 7.1.0, Hibernate ORM 7.4.15.Final, Liquibase 5.0.4,
PostgreSQL JDBC 42.7.14, Mockito 5.24.0, Testcontainers 2.0.5.
Native PostgreSQL server: 17.12.
The environment had a JRE without javac and no Docker daemon. Standard Maven
compilation initially failed (release 21 not supported). We did not change the
reference stack or production POM to work around this: the evidence POM uses
Maven Compiler Plugin with Plexus Eclipse Compiler 2.17.0 / ECJ 3.46.0 for
Java release 21. Mockito's dynamic self-attachment also failed in this
restricted runtime; the rerun loaded the actual Mockito jar as a JVM agent.
The final clean run used both workarounds and a fresh native PostgreSQL cluster.

The testcontainers-postgresql dependency and class compiled. The default Docker
path was **not executed**; it requires a normal JDK, Docker and registry access.
This historical Chapter 7 run did not use standard javac; the later author-executed Chapter 8 JDK/Docker gate passed with the inherited fixtures. No separate full Chapter 7 rerun is claimed. The evidence-only POM does
not replace the solution/pom.xml.

## Reproduction of alternate verification

The evidence/verification-pom.xml is a copy of solution/pom.xml with only an extra
compiler plugin configuration. Place it alongside solution/pom.xml as
verification-pom.xml before running it. Set TEST_DB_URL, TEST_DB_USER,
TEST_DB_PASSWORD, TEST_DB_DISPOSABLE=yes to a dedicated disposable PostgreSQL
database. Provide the exact path to your Mockito 5.24.0 jar.

```bash
mvn -f verification-pom.xml "-DargLine=-javaagent:/path/to/mockito-core-5.24.0.jar" clean test
```

Final command used Maven offline after dependencies were resolved; the
temporary absolute settings and repository paths are environment-specific.
The Docker-free database ran on loopback with trust authentication in a newly
initialized isolated process namespace. Do not copy those credentials or
authentication settings to a non-disposable environment.

## Evidence index

- final-clean-build.log: final aggregate test result and SQL/framework output.
- test-results/: Surefire per-class text results from final clean run.
- regression-failure.log, regression-restored.log, regression-exit.txt: deliberate B3.
- postgres-init-final.log, postgres-final.log: fresh native server.
- starter-identity.txt, main-source-identity.txt: exact recursive comparisons.
- environment.txt: actual version output.
- verification-pom.xml: alternate build POM; regular POM unchanged except test deps.
- pdf-check.txt: rendered artifact verification.

Initial setup failures (missing JDK, restricted attachment, process namespace
database connection) were not counted as final test failures. The final log
and separate mutation logs retain the actual outcome. Previous-volume restart
evidence remains in the Chapter 6 archive; not reproduced here.

## Targeted Corrections v0.2 — documentation only

The historical execution results above are unchanged. Clarified development versus disposable database selection, restart rules and safety boundaries. SQL migration identities remain academy:001, academy:002 and academy:003 (filenames 001-orders.sql, 002-idempotency.sql and 003-concurrency.sql). No migration, application source, POM or test-source change was made to this chapter. No PostgreSQL or Docker tests were rerun in this phase.
