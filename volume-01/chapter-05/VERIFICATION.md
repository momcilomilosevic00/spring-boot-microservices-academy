# Chapter 05 — Technical verification
Verified on 2026-12-23 in a Linux execution environment.
- Java: 21.0.2
- Maven: 3.9.12
- Spring Boot: 4.2.0
- Hibernate ORM: 7.4.15.Final
- H2: 2.5.252

| Checkpoint | Command | Tests | Failures | Errors | Skipped |
| --- | --- | ---: | ---: | ---: | ---: |
| Starter | mvn clean verify | 18 | 0 | 0 | 0 |
| Solution | mvn clean verify | 27 | 0 | 0 | 0 |

Both builds reported BUILD SUCCESS. The execution environment used Maven settings for network access; no custom Maven settings are required by the project itself. The solution's tests are adapted to the new API and include isolated persistence experiments, not a verbatim superset of the starter's tests.

Evidence: see the complete Maven logs and lab-results.txt. The numeric ID values in individual lab runs are illustrative and depend on allocation order. Hibernate statistics and HTTP endpoint assertions are included in tests. Warnings about dynamic Mockito agent loading on Java 21 do not indicate test failure.

Scope and limitations:
- H2 is an intentionally temporary development database; production PostgreSQL, schema migrations, durable idempotency and database concurrency are deferred.
- The process-local idempotency map is not atomic with database commits and cannot coordinate replicas.
- The API now accepts multi-item orders. Item POST is additive and not idempotent; no production lock/retry strategy is claimed here.
- At this historical checkpoint, Windows commands were not executed; equivalent HTTP behaviors were tested on Linux through real HTTP integration tests. The targeted Lab 5.13 Windows replay was subsequently executed by the author, as recorded below.
- The examples are educational, not production hardening or performance benchmarks.

## Targeted Corrections v0.2

Chapter 05 starter now matches corrected Chapter 04 solution including the original BeanRegistrationTest. That exact predecessor checkpoint was targeted-tested (2 passed, see Chapter 04 evidence). The Chapter 05 solution/production sources and historical test results are unchanged; the constructor-specific bean-registration fixture is intentionally retired at the persistence refactor. Revised Lab 5.13 PowerShell reader commands were reviewed statically; The author subsequently executed the revised Lab 5.13 PowerShell sequence on Windows on 26 December 2026, including the separate PATCH case; response, identity, tombstone and original payload integrity checks passed. See the volume-level final technical verification report and Windows evidence summary.
