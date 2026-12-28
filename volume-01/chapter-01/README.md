# Microservices Academy — Volume 01 / Chapter 01
## Spring Boot Fundamentals

Reference stack: Spring Boot 4.2.0, Java 21, Maven 3.9.12.
A full JDK (not just a JRE) is required. Use any IDE or terminal.
No database, Docker, or API keys are needed.

## Structure

- `starter/`: standalone project at the start of this chapter.
- `solution/`: completed standalone project.
- `evidence/`: original build logs from the verified checkpoints.
- `VERIFICATION.md`: test results, known limits and remaining review items.
- `.github/workflows/build.yml`: optional CI template, not a hosted or verified workflow.

Extract this ZIP into its own chapter directory. Open the chosen project directory
in your IDE, or run these commands from the extracted archive's root:

```bash
cd solution
mvn clean verify
mvn spring-boot:run
```

To work through the exercises yourself, use `starter` instead of `solution`.
Run `mvn clean verify` in both projects to check them. Use installed Maven 3.9.12 on PATH;
the POM pins the Spring Boot version and Maven dependency management supplies the
managed library versions. Stop a running service before starting another on the
same port. These are learning checkpoints, not production-ready services.

## Checkpoints

The starter bootstraps Spring Boot without an application route yet. The solution
exposes `/api/orders/hello`, `/api/orders/sample` and `/api/orders/info` at port 8081.
The info endpoint is a teaching fixture, not an operational health check.

Continue to the revised Chapter 02 starter, byte-identical to this Chapter 01 solution, including BeanRegistrationTest. Diagnostic test fixtures remain test-only.
