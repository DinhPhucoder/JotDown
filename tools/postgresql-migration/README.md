# PostgreSQL feasibility probes

Run only against the named migration target or an isolated local database. No source data is read by these probes. SQL fixtures create named probe schemas inside a transaction and roll back; the Flyway probe requires its schema absent, creates one synthetic migration/history and drops exactly that schema on exit. Never run Flyway clean.

## SQL

Use PostgreSQL18 psql with `-X` and `ON_ERROR_STOP`. Pipe `probe-capabilities.sql` and `probe-collation.sql` to psql. For Aiven set `PGSSLMODE=verify-full` and `PGSSLROOTCERT` to the downloaded project CA. Supply host, port, database and credentials through an external private environment file, never source control or command arguments. The capability probe reports server version, connection ceiling, database bytes, active TLS and ICU version; it does not assert the service plan or available storage quota.

`mysql-comparison-oracle.sql` is SELECT-only synthetic constants. Run on the restored MySQL8.4 rehearsal, not production. Its two collations distinguish table PAD SPACE semantics from routine-parameter NO PAD semantics.

`probe-collation.sql` deliberately reports raw ICU mismatch for trailing ASCII spaces. It asserts a bounded candidate using `rtrim(value, ' ') COLLATE ...`: eight oracle cases, lookup, expression uniqueness, preservation of the stored original and rollback. This is design evidence, not a complete application compatibility layer. Applying the expression consistently to unique keys, lookup, ordering and trigger/routine predicates belongs to the schema/persistence tickets. Do not normalize stored strings or claim universal UCA equivalence from eight cases.

## Managed dependency compatibility

`pom.xml` pins precisely the PostgreSQL driver42.7.4 and Flyway PostgreSQL10.20.1 managed by Spring Boot3.4.1. It is a temporary migration probe, not a backend dependency upgrade.

With existing Java21/Maven, run `mvn -f tools/postgresql-migration/pom.xml dependency:build-classpath -Dmdep.outputFile=<private absolute path>`. Then run `java --class-path <resulting classpath> tools/postgresql-migration/FlywayCompatibilityProbe.java <private properties file> tools/postgresql-migration/fixture`.

Private properties contain `jdbcUrl`, `user` and `password`; the JDBC URL must contain no credentials. Target URL uses `sslmode=verify-full&sslrootcert=<CA absolute path with forward slashes>`. Do not run the application with the source credential file to test connectivity.

Negative control: give the probe an absent migration directory. Expected exit1 with `Expected one synthetic migration`; restore the real directory for green. For hostname verification, psql may use the real resolved `PGHOSTADDR` and a deliberately wrong `PGHOST`; the certificate must be rejected before a query executes. Keep credentials in the external environment file.

Flyway10.20.1 warns that PostgreSQL18 is newer than its latest tested17. Record that warning alongside actual migration/validation results; this probe does not establish vendor support or Hibernate/application acceptance.

## Evidence and remaining gates

See [ticket01 environment evidence](../../docs/postgresql-environment-evidence.md). Full snapshot collision/value comparison, complete schema, Hibernate validation and business flows are later acceptance gates. A successful capability probe never authorizes cutover.
