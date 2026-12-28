# Microservices Academy — Volume 01, Chapter 05
Spring Data JPA & Hibernate Deep Dive

## Requirements
- JDK 21 and Maven 3.9.12 installed and available on PATH.
- An IDE of your choice (optional).
- No Docker or standalone database for this chapter.

## Layout
- starter/ — the Chapter 4 solution, unchanged.
- solution/ — repository-backed, multi-item order application.
- evidence/ — actual clean build logs and extracted experiment observations.
- VERIFICATION.md — environment, results and known limits.

Extract the archive. From starter or solution, run:
```shell
mvn clean verify
mvn spring-boot:run
```
The solution listens on port 8081 and uses an in-memory H2 database. Stop another service on that port before launching. Follow the chapter's HTTP examples. The API changes from single-product to multi-item orders; Chapter 4 requests must be adapted.

Run individual lab methods, for example:
```shell
mvn -Dtest=PersistenceLabTest#identityMapOneSelectOneUpdate test
mvn -Dtest=PersistenceLabTest test
mvn -Dtest=AggregateHttpTest test
```
The Probe/assigned-ID/identity fixtures live only in test code. Read the chapter alongside the complete tests for fixtures and imports. The intentional error cases are assertions, not failing builds.

## Targeted Corrections v0.2

The starter retains BeanRegistrationTest byte-for-byte from Chapter 04. The Chapter 05 solution intentionally retires this constructor-specific fixture when OrderService becomes persistence-backed and requires OrderPersistenceService. Do not add a no-argument production constructor to satisfy an earlier teaching test. The original experiment remains in Chapters 1–4 and this starter. For the corrected Lab 5.13, use the master manuscript v0.2: capture returned order/item IDs and preserve the original create JSON for the final replay.
