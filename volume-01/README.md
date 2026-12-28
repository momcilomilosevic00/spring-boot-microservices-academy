# Volume 1 — Spring Boot Foundations: From Development to Production

Publication source version: v0.4.

Use a full JDK 21, installed Maven, and Docker running Linux containers for database integration tests. The reference stack uses Spring Boot 4.2.0 and PostgreSQL 17.12. Read each chapter README before running its projects; use an isolated test database.

| Chapter | Topic | Projects |
| --- | --- | --- |
| 1 | Spring Boot Fundamentals | [Starter](chapter-01/starter/) · [Solution](chapter-01/solution/) |
| 2 | Configuration, Profiles & Dependency Injection | [Starter](chapter-02/starter/) · [Solution](chapter-02/solution/) |
| 3 | REST API Design & In-Memory Domain Operations | [Starter](chapter-03/starter/) · [Solution](chapter-03/solution/) |
| 4 | Error Handling & Idempotency | [Starter](chapter-04/starter/) · [Solution](chapter-04/solution/) |
| 5 | Spring Data JPA & Hibernate Deep Dive | [Starter](chapter-05/starter/) · [Solution](chapter-05/solution/) |
| 6 | PostgreSQL, Liquibase & Production Concurrency | [Starter](chapter-06/starter/) · [Solution](chapter-06/solution/) |
| 7 | Testing Spring Boot Applications | [Starter](chapter-07/starter/) · [Solution](chapter-07/solution/) |
| 8 | Production Readiness & Observability | [Starter](chapter-08/starter/) · [Solution](chapter-08/solution/) |

## Verification and scope

All 515 project files are byte-identical to the v0.4 publication companion. The seven solution-to-starter transitions are byte-identical. See [project checksums](PROJECT-SHA256.txt) and [publication verification](PUBLICATION-VERIFICATION.md).

This distribution omits historical raw logs, the combined duplicate archive, and editorial documents. Individual chapter notes may refer to evidence files that are not included here. No new Maven or Docker test execution is claimed by this packaging step. This is a single-service educational project, not a production-certified system.

Local example credentials are for disposable development environments only. Do not point automated tests at production databases.
