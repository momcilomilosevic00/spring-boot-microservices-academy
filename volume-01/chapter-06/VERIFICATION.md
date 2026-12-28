# Chapter 06 — technical verification

> **v0.4 follow-up (26 December 2026):** Windows v0.3 evidence: Chapter 6 targeted 8/8 passed; unsafe DB_URL rejected; Chapter 8 standard build 67 passed, 1 opt-in skipped. Chapter 8 opt-in WRITE and READ passed after the local Java/driver fixes. The shipped Java fix matches the tested file byte for byte. The author subsequently completed the final v0.4 Chapter 8 standard regression on Windows (68 discovered, 67 passed, zero failures/errors, one intentional opt-in skip; JAR packaged), and both phases of the shipped portable PowerShell restart driver (WRITE id=1, READ unchanged id=1, three changesets; both BUILD SUCCESS). The Chapter 8 run covers inherited fixtures but is not a new standalone run of every earlier chapter. See the volume-level v0.4 report. All original chapter results below remain historical.

> **v0.3 status:** Results below are historical (before the new test-only safety fixture). The previous external/native database and alternate-POM reproduction commands are archival only and must not be run against v0.3. Use solution/README.md and the v0.3 final verification report. No new Maven, Docker or PostgreSQL suite was executed in this environment.

Release checkpoint: 23 December 2026.

## Provenance and stack
The 42 files in starter/ were compared byte-for-byte with every solution/ file in the Chapter 05 archive. No Chapter 01–05 builds were rerun. Only Chapter 06 changes were verified, using Java 21.0.2, Maven 3.9.12, Boot 4.2.0, Spring 7.1.0, Hibernate 7.4.15.Final, Liquibase 5.0.4, JDBC 42.7.14, real native PostgreSQL 17.12. No H2 in solution. Isolation actually reported: READ_COMMITTED.

## Executed checks
| Run | Test executions | Failures | Evidence |
|---|---:|---:|---|
| Initial focused standard suite (3 hash + 9 PostgreSQL) | 12 | 0 | solution-build.log |
| Additional four PostgreSQL tests + scheduling wiring | 5 | 0 | extra-build.log |
| Schema catalog, expired/product races and Hibernate ordering | 3 | 0 | last-build.log |
| Restart write phase | 1 | 0 | restart-write.log |
| Actual database restart then application read/replay phase | 1 | 0 | restart-read.log |
| Total | 22 | 0 | all logs above |

20 standard test methods, and one checkpoint method executed twice across a native PostgreSQL restart. The solution suite was expanded incrementally; the earlier tests were not rerun after test-only additions. The standard suite can be run together using `mvn test` in the dedicated lab DB; restart tests are opt-in.

## Lab mapping
| Lab | Measured / asserted result |
|---|---|
| 6.1 | Liquibase three changesets applied; Hibernate validate succeeded; lock released; schema constraint names and both sequence increments 50 confirmed; restart returned same ID 102 with changelog count 3. |
| 6.2 | Grouping/order equality, quantity mismatch, case/space difference, ambiguity prevention, overflow and malformed text rejection. Independent Python test vector: 147bc393f63f9d5baf9b2c8fae8d4ce0d951339a132510c3568659e595fe86fb. |
| 6.3 | Both order/key committed; duplicate key caused SQLSTATE 23505 pk_idempotency_keys; loser order absent and lost ID not reused; 20 concurrent equivalent requests one order; competing different payload one winner; HTTP 201/201/409/400 and current-state replay after PATCH, tombstone conflict after DELETE. |
| 6.4 | At TTL minus 1 microsecond replay; at equality reused key; stale cutoff cannot remove replacement; two concurrent expired-key requests produced one replacement. |
| 6.5 | Five expired + one live key: 4 deleted then 1, orders untouched. Two workers deleted 8 within their independent bounds. Empty table EXPLAIN chose sequential scan despite expiry index. Scheduling fixture with annotation registered one task, without annotation no task holder. |
| 6.6 | Unsafe lost update: 2 -> 3. Two parent-version attempts: exactly one committed; fresh add succeeded. Deterministic optimistic retry forced two initial stale loads, then a third fresh load and two committed additions. Advice direct method returned 409 for optimistic exception. |
| 6.7 | Pessimistic parent locking: 2 + 1 + 1 = 4. Controlled second transaction exceeded local 150ms lock_timeout, SQLSTATE 55P03, translated to PessimisticLockingFailureException. Progress resumed after release. |
| 6.8 | Duplicate product insert and two concurrent alternate-writer inserts: named uq_items_order_product rejected competing INSERT; original product and quantity retained. |
| 6.9 | Hibernate direct entity remove followed by persist (test-only bypass) failed at flush because INSERT preceded deletion; SQLSTATE 23505; corrected reconciler retained item identity. No-op version unchanged. |

## Limits and unexecuted tasks
- Integration tests use independent PostgreSQL transactions and multiple threads in one JVM, not two separately deployed concurrent replicas. Restart phases use separate application contexts/processes and an actual native PostgreSQL server restart.
- The Compose file is supplied for the reader's environment; Docker was not used here. The PostgreSQL native test setup used a disposable cluster on 127.0.0.1:55432. PostgreSQL 17.12 was actually exercised.
- Manual break exercises B1 (destructive schema generation) and B2 (starter restart) and manual HTTP/psql procedures were not executed separately. Tests exercised their core Chapter 6 counterparts. B3 was tested using a small scheduling fixture; a wall-clock timed cleanup experiment was not run separately.
- Query plan is small-fixture evidence, not a performance benchmark. No exact SQL-count claim for reconciliation; no-op version assertion and persistent item identity are backed by tests.
- Handler 409 mapping for optimistic conflict is a direct handler test, not a full HTTP endpoint driven through the alternative optimistic writer. The HTTP implementation uses pessimistic locking. No exact mapping is promised for every possible infrastructure exception.
- Production follow-ups: tenant key scoping; robust observability and security; rolling migration strategy; ETags/client preconditions; workload-specific pool and lock tuning; durable idempotency for non-idempotent additions; test suite strategy in Chapter 7.
- Editorial independent-review and commercial-print qualification are not claimed. PDF uses the previous chapter's layout system and was checked for readable selectable text, bounds and page breaks.

## Commands
Use the disposable database procedure in README. Targeted build logs record the actual executed Maven commands in evidence/commands.txt. Keep `target/restart-id.txt` between write/read phase and do not run tests that delete data between phases.

## Targeted Corrections v0.2 — documentation only

The historical execution results above are unchanged. Clarified development versus disposable database selection, restart rules and safety boundaries. SQL migration identities remain academy:001, academy:002 and academy:003 (filenames 001-orders.sql, 002-idempotency.sql and 003-concurrency.sql). No migration, application source, POM or test-source change was made to this chapter. No PostgreSQL or Docker tests were rerun in this phase.
