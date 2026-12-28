# Technical verification — Chapter 03

Date: 23 December 2026. Linux x86_64, OpenJDK 21.0.2, Maven 3.9.12, Spring Boot 4.2.0.

- Starter: clean Maven verify, 5 JUnit executions, no failures/errors.
- Solution: clean Maven verify, 10 JUnit executions, no failures/errors (5 prior-checkpoint tests plus 5 new tests). Solution build used the local Maven cache after resolving the starter dependencies.
- Packaged solution: real HTTP calls before/after JVM restart confirmed the empty initial map, two distinct local IDs, state loss after restart and counter reset.
- The HTTP suite checks actual embedded-server responses at allocated ports. It covers empty list, create / Location, GET, PUT, PATCH, missing/null patch properties, rejection of malformed JSON and invalid values, missing orders, DELETE and repeated POST. The concurrency suite checks independent field edits and 100 concurrent local creations with distinct IDs.
- No claim is made that an executor/latch test covers every interleaving. The deterministic stale-read illustration and deliberately removing @Valid are manual teaching exercises, not executed in this round. Windows PowerShell and incremental source-edit lab variants without recorded evidence were not separately executed in this historical checkpoint. They remain reader exercises, not claimed runtime results. The historical chapter PDF was inspected; the Leanpub publication layout was prepared separately.

Build outputs are included in evidence. The source includes the previous tests so that earlier endpoints and configuration behavior are not accidentally broken. The /demo-id prior assertion changes intentionally: the new /{id} mapping now matches and rejects invalid Long conversion.

## Targeted Corrections v0.2 — 23 December 2026

The original verification results above are historical. No full historical suite was rerun. BeanRegistrationTest is restored unchanged. Selected distinct checkpoints were run with installed Apache Maven 3.9.12, OpenJDK 21.0.13.1 runtime, offline cached dependencies and the Eclipse compiler (ECJ 3.46.0 via plexus-compiler-eclipse 2.17.0). The temporary verification POM differs only by the compiler plugin; the distributed POM remains unchanged. Each selected run executed the two methods of BeanRegistrationTest only, with 0 failures, errors or skips. At that stage the regular javac build was deferred. The final author-executed v0.4 Chapter 8 JDK/Docker gate subsequently passed; this is not a blanket rerun of that historical checkpoint.

To reproduce the focused check in a normal JDK environment: mvn -Dtest=BeanRegistrationTest test. The alternate POMs and raw logs are included only as evidence; they are not the reader's POM.

- ch03-solution: 2 passed, 0 failed/errors/skipped; raw evidence in evidence/targeted-r01/ch03-solution.log.
- Starter is byte-identical to the corrected Chapter 02 solution (separately tested); not rerun.
