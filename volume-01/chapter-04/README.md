# Microservices Academy — Volume 01, Chapter 04
## Error Handling, Idempotency & Safe Retries

- `starter/` — Chapter 03 solution, unchanged. Implement the chapter assignment here.
- `solution/` — runnable reference checkpoint with error advice, key-based replay and tests.
- `evidence/` — captured Maven verification logs for both checkpoints.
- `VERIFICATION.md` — tested versions, test coverage and scope.

Requirements: full Java 21 JDK, installed Maven 3.9.12 on PATH. Spring Boot 4.2.0 is pinned in both POMs.
Open the chosen folder as a Maven project in any Maven-compatible IDE, or run:
```sh
cd solution
mvn clean verify
mvn spring-boot:run
```
The default service port is 8081. Use another terminal to make HTTP requests.
The archive uses an installed Maven rather than shipping a Maven Wrapper.

POST /api/orders now requires a non-blank Idempotency-Key (maximum 128 characters).
Examples and the assignment are in the chapter manuscript. The reference solution
returns 201 and the current order representation on an equal-request replay;
a different original request or a deleted associated order produces 409.
All state lives in the running JVM. This is not durable, distributed, authenticated,
or suitable for production as-is. Stop the service to reset its state.

## Targeted Corrections v0.2

BeanRegistrationTest from Chapter 01 is retained byte-for-byte in this starter and solution. Focused evidence is in evidence/targeted-r01/. The earlier full-suite totals in VERIFICATION.md are historical, not a new full build.
