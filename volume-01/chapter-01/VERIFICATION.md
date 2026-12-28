# Technical verification — Chapter 01

Recorded on 23 December 2026: Linux x86_64, OpenJDK 21.0.2,
Maven 3.9.12, Spring Boot 4.2.0. The original clean Maven builds passed.
This archive repackages the same verified source files byte for byte.
The logs are historical evidence (their paths reflect the original combined archive).
The CI template is not a hosted or verified GitHub Actions run.

| Checkpoint | Build | JUnit tests | Failures / errors |
| --- | --- | ---: | ---: |
| Starter | PASS | 0 (bootstrap only) | 0 |
| Solution | PASS | 4 | 0 |

The solution tests bean registration and candidate resolution, direct controller
delegation and actual HTTP routes. A same-name matching factory method wins
over the scanned component in the tested case (general overriding disabled).
Differently named beans of the same type are ambiguous without a selection rule.

Remaining manual checks: temporary source edits for component scanning and
controller stereotypes, required/optional dependency variants, mutable record
exercise and two-JVM counter demonstration. Windows and a hosted CI run are not
independently verified. The original review requirement was subsequently addressed in the independent pre-publication review.

## Targeted Corrections v0.2

Documentation only. Chapter 02 starter now includes the original BeanRegistrationTest, so the adjacent checkpoints are identical. No Chapter 01 test was rerun. See Chapter 02 focused evidence.

## Publication review follow-up — 26 December 2026

Independent reviewer: Chapter 1 solution build passed with 4 successful tests. This is the author-reported reviewer handoff, separate from the historical runs above. Reviewer environment/raw logs were not supplied for this documentation pass. See the volume-level PUBLICATION-VERIFICATION.md; no new build was performed here.
