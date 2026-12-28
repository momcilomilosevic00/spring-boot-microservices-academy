# Spring Boot & Microservices Academy — Chapter 08
## Production Readiness & Observability

- starter/: exact Chapter 7 solution, including its original README and tests.
- solution/: completed Chapter 8 project; same Java 21 / Boot 4.2.0 baseline.
- evidence/: actual technical verification and runtime logs.
- VERIFICATION.md: outcomes, test counts, known limitations.

Start with the manuscript, implement against starter/, compare with solution/.
The final solution preserves the existing REST API and database changelog. It
adds Actuator, a commit-bound creation event, structured logging, correlation
filter and a small set of automated observability tests.

For normal execution, use a full Java 21 JDK, Maven 3.9.12 and Docker.

```bash
cd solution
docker compose up -d
mvn spring-boot:run
```

Visit http://localhost:8081/livez, /readyz and /actuator/metrics on the same host.
The service has NO production authentication infrastructure. Use locally on a
trusted network; do not publish it on the Internet.

Run `mvn clean test` in solution/; the PostgreSQL integration tests use a
dedicated disposable Testcontainers database only; see the guarded setup in
solution/README.md. All tests destroy their disposable data.

## Targeted Corrections v0.2

Superseded by v0.3: use only the guarded Testcontainers route and the supplied verified Docker restart script; arbitrary DB_URL/TEST_DB_URL alternatives are rejected. The inherited opt-in restart test has its own generated fixture and preserves data between phases. The Chapter 8 B1 correlation filter regression is documented separately from inherited Chapter 7 B3. No additional business feature is implemented.
