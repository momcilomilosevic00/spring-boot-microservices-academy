# Volume 1 — publication verification scope

**Status:** Agreed final technical gate PASS (26 December 2026). Independent pre-publication review: 7.63/10; Publish with minor corrections, as reported by the author. This documentation-only publication revision does not claim a new runtime execution.

## Author-executed Windows verification

- Final v0.4 Chapter 8 solution standard regression: 68 discovered, 67 passed, 0 failures, 0 errors, 1 intentional opt-in restart skip; executable JAR packaged successfully. Windows 10, JDK/javac 21.0.8, Maven 3.9.11, Docker Linux containers, PostgreSQL 17.12.
- Final v0.4 portable PowerShell restart driver: separate WRITE and READ phases passed; WRITE id=1, READ unchanged id=1 with three Liquibase changesets; Restart checkpoint complete. The intentional standard-suite skip was exercised separately.
- Earlier Windows v0.3 evidence: Chapter 6 targeted 8/8; negative context rejected unsafe DB_URL; Chapter 8 standard suite and locally corrected restart passed; Chapter 5 Lab 5.13 PowerShell create/replay, item updates including separate PATCH, tombstone and original payload integrity were checked.
- Original chapter-level Linux/ECJ/native PostgreSQL (where applicable) results and earlier focused checks remain historical evidence, not new author or reviewer runs.

Source: academy-volume-01-final-technical-verification-report-v0.4-verified.md (26 December 2026), especially sections 1 and 5. Final Windows logs were reported by the author; the archived v0.3 log hashes are historical. No new log hashes or raw logs are asserted for the final Windows run.

## Independent reviewer verification

| Solution checkpoint | Reported result |
| --- | --- |
| Chapter 1 | Build passed; 4 successful tests |
| Chapter 2 | Build passed; 7 successful tests |

Source: author's approved independent review handoff. These results are separate from the original historical checkpoint counts and the author-executed Chapter 8 regression. The reviewer's raw logs and environment were not supplied for this documentation pass; no further independent runtime claim is made.

## Not executed / not claimed

Actual Kubernetes deployment/probe timing, precisely timed network response loss at the commit boundary, active-request shutdown timeout mismatch, optional asynchronous listener mutation, external network/authentication policy validation, Prometheus backend deployment, and other chapter-specific manual variants without recorded evidence remain unexecuted or unverified. Historical chapter-local environments and tests were not rerun wholesale. This is not production certification or a performance/security audit.

## Publication integrity

Only documentation and derived packaging metadata changed relative to the original v0.4 companion ZIP. Java, tests, POMs, application resources, migrations, restart scripts, all starter/solution trees, original evidence logs, and other non-document files are unchanged byte for byte. No Maven Wrapper was introduced. Use the publication manifest to check the repackaged archive; the historical technical report's SHA-256 continues to identify the original v0.4 archive, not this documentation revision.
