# Technical verification — Chapter 02

Recorded on 23 December 2026: Linux x86_64, OpenJDK 21.0.2,
Maven 3.9.12, Spring Boot 4.2.0. The original clean Maven builds passed.
This archive repackages the same verified source files byte for byte.
The logs are historical evidence (their paths reflect the original combined archive).
The CI template is not a hosted or verified GitHub Actions run.

| Checkpoint | Build | JUnit tests | Failures / errors |
| --- | --- | ---: | ---: |
| Starter | PASS | 2 | 0 |
| Solution | PASS | 5 | 0 |
| Packaged solution JAR runtime | PASS | 20 scenarios | 0 |

The runtime scenarios cover profile order, real environment variable binding,
CLI precedence, startup validation, missing/optional configuration locations,
record defaults and port precedence.

Canonical spelling: APP_MAXORDERS. APP_MAX_ORDERS also bound successfully in
the tested configuration record and OS environment. Use the canonical spelling.
See https://docs.spring.io/spring-boot/reference/features/external-config.html.

The runtime script has had its JAR path adapted to the standalone archive.
All 20 runtime checks passed again after extracting this chapter archive
and copying in the previously verified packaged JAR. See evidence/runtime-repack.log.
No Maven source files were changed or rebuilt in this repackaging step.
Remaining manual checks include the payment bean map/qualifier variants,
prototype lookup, and the packaged prod-port variation in Lab 2.7. Windows and
a hosted CI run are not independently verified. The independent pre-publication review was subsequently completed.

## Targeted Corrections v0.2 — 23 December 2026

The original verification results above are historical. No full historical suite was rerun. BeanRegistrationTest is restored unchanged. Selected distinct checkpoints were run with installed Apache Maven 3.9.12, OpenJDK 21.0.13.1 runtime, offline cached dependencies and the Eclipse compiler (ECJ 3.46.0 via plexus-compiler-eclipse 2.17.0). The temporary verification POM differs only by the compiler plugin; the distributed POM remains unchanged. Each selected run executed the two methods of BeanRegistrationTest only, with 0 failures, errors or skips. At that stage the regular javac build was deferred. The final author-executed v0.4 Chapter 8 JDK/Docker gate subsequently passed; this is not a blanket rerun of that historical checkpoint.

To reproduce the focused check in a normal JDK environment: mvn -Dtest=BeanRegistrationTest test. The alternate POMs and raw logs are included only as evidence; they are not the reader's POM.

- ch02-starter: 2 passed, 0 failed/errors/skipped; raw evidence in evidence/targeted-r01/ch02-starter.log.
- ch02-solution: 2 passed, 0 failed/errors/skipped; raw evidence in evidence/targeted-r01/ch02-solution.log.

## Publication review follow-up — 26 December 2026

Independent reviewer: Chapter 2 solution build passed with 7 successful tests. This is the author-reported reviewer handoff, separate from the historical runs above. Reviewer environment/raw logs were not supplied for this documentation pass. See the volume-level PUBLICATION-VERIFICATION.md; no new build was performed here.
