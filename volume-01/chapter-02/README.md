# Microservices Academy — Volume 01 / Chapter 02
## Configuration, Profiles & Dependency Injection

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

The starter is the exact Chapter 01 solution, including BeanRegistrationTest; the fixture is also retained in this solution. The Chapter 02 solution
introduces type-safe, validated configuration, profiles and runtime overrides.
Both expose `/api/orders/hello`, `/api/orders/sample` and `/api/orders/info` at
port 8081. The solution also returns the effective maxOrders in its info response.
The info endpoint remains a teaching fixture, not a health probe. maxOrders is metadata, not a business quota; payment profile examples are incomplete registration stubs, not actual payment processing.

## Optional runtime verification

After `mvn clean verify` in solution, return to the archive root and run:

```bash
python3 verify-runtime.py
```

Python 3 and Java 21 are required. The script launches and stops temporary JVMs,
checks HTTP responses and expected startup failures, and uses ephemeral ports
plus fixed ports 18083–18086 (which must be available). The historical output
is in evidence/runtime.log. It is not a replay of every manual exercise.

## Targeted Corrections v0.2

BeanRegistrationTest from Chapter 01 is retained byte-for-byte in this starter and solution. Focused evidence is in evidence/targeted-r01/. The earlier full-suite totals in VERIFICATION.md are historical, not a new full build.
