# Targeted Corrections v0.2

Original evidence retained. No production source, migration or POM changes.

- modified: README.md
- modified: VERIFICATION.md
- modified: solution/README.md
- modified: starter/README.md
- added: TARGETED-CORRECTIONS.md (this manifest)

## v0.3 R16 follow-up

Test-only guard, explicit guarded DataSource/Liquibase, unit and integration guard tests, generated restart fixture scripts. No business Java, application resources, migrations or existing dependency versions changed. Chapter 6 adds the Boot-managed testcontainers-postgresql test dependency. This was the v0.3-stage status. The author subsequently completed the v0.4 Chapter 8 standard JDK/Docker build and portable restart phases, with inherited test-safety fixtures; earlier standalone checkpoint reruns are not claimed. See the volume-level final technical verification report and PUBLICATION-VERIFICATION.md.

## v0.4 Windows compatibility follow-up

The Windows-tested DatabaseTestSupport.java fixes Docker inspect quoting and null/missing optional mount fields without changing the isolation policy. The portable PowerShell driver resolves mvn.cmd and verifies exit status plus fresh phase reports. The revised driver needs one final Windows runtime check. No production source, migrations, POM or other tests changed.
