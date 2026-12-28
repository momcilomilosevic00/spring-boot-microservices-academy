# Microservices Academy — Volume 01 / Chapter 03
## REST API Design & In-Memory Domain Operations

Reference stack: Java 21, Spring Boot 4.2.0, Maven 3.9.12. The starter is the Chapter 02 solution. The solution is the completed Chapter 03 milestone.

Use any IDE or terminal. Extract the archive. Work in starter to implement the exercises, or in solution to compare the reference implementation.

```sh
cd solution
mvn clean verify
mvn spring-boot:run
```

Default port: 8081. Stop the service before starting another on the same port. No database or Docker is needed. Example: GET http://localhost:8081/api/orders initially returns an empty array. POST a JSON body with product and quantity; use the returned Location to address the order. The old /sample route is not backed by the map.

Use installed Maven 3.9.12 on PATH and any preferred IDE. See the chapter for shell-specific commands. Run `mvn clean verify` in starter as well to check continuity.

This is a learning checkpoint, not a production service. The map and counter reset on restart, stores are not shared across replicas, input validation can be bypassed by direct Java calls, and POST is not idempotent yet. The following chapter introduces uniform errors and retry keys.

For verification details see VERIFICATION.md. After packaging the solution, optionally run python verify-restart.py from the archive root with Java 21 on PATH. It launches two local instances sequentially on an available port and terminates them after the checks. The recorded run used the same Java executable from the test environment's JDK path.

## Targeted Corrections v0.2

BeanRegistrationTest from Chapter 01 is retained byte-for-byte in this starter and solution. Focused evidence is in evidence/targeted-r01/. The earlier full-suite totals in VERIFICATION.md are historical, not a new full build.
