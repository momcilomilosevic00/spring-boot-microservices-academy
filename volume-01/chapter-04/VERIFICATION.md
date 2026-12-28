# Chapter 04 — Technical verification

Verified with Java 21.0.2, Maven 3.9.12 and Spring Boot 4.2.0 on Linux.
Both checkpoints ran Maven clean verify successfully (solution used the populated
dependency cache). Exact build output is included under evidence/.

| Checkpoint | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| Starter | 10 | 0 | 0 | 0 |
| Solution | 18 | 0 | 0 | 0 |

New automated coverage:
- Missing, blank, oversized key; invalid body and simultaneous header/body errors.
- Malformed JSON, absent orders, wrong ID type, invalid PUT.
- Equal-request replay, reordered JSON properties, same-key conflict, distinct keys.
- Replay after patch and after delete; original-request equality.
- Twenty asynchronous HTTP requests sharing one key and a competing-payload race.
- Java record hash collision versus equality.
- Test-only nested bean validation paths and multiple messages in both validation routes.

The concurrent tests verify observed state and HTTP responses, not exhaustive thread
interleavings. The manual Windows PowerShell exercises, individual source-edit
checkpoints, return-value error path, and multi-process demonstration were not
independently executed in this pass. No performance, crash consistency,
authentication or persistence claims are made. No external services are required.

The starter source and POM are byte-identical to the Chapter 03 solution archive.
Generated target directories are excluded from the deliverable.

## Targeted Corrections v0.2 — 23 December 2026

The original verification results above are historical. No full historical suite was rerun. BeanRegistrationTest is restored unchanged. Selected distinct checkpoints were run with installed Apache Maven 3.9.12, OpenJDK 21.0.13.1 runtime, offline cached dependencies and the Eclipse compiler (ECJ 3.46.0 via plexus-compiler-eclipse 2.17.0). The temporary verification POM differs only by the compiler plugin; the distributed POM remains unchanged. Each selected run executed the two methods of BeanRegistrationTest only, with 0 failures, errors or skips. At that stage the regular javac build was deferred. The final author-executed v0.4 Chapter 8 JDK/Docker gate subsequently passed; this is not a blanket rerun of that historical checkpoint.

To reproduce the focused check in a normal JDK environment: mvn -Dtest=BeanRegistrationTest test. The alternate POMs and raw logs are included only as evidence; they are not the reader's POM.

- ch04-solution: 2 passed, 0 failed/errors/skipped; raw evidence in evidence/targeted-r01/ch04-solution.log.
- Starter is byte-identical to the corrected Chapter 03 solution (separately tested); not rerun.
