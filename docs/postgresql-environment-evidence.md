# PostgreSQL target feasibility evidence — 2026-12-10

Status: environment probes passed; migration acceptance remains partial. No MySQL production writes or application cutover occurred.

## Target and toolchain

- Created one Aiven service `jotdown-postgresql` in the existing project. Console summary showed Free tier, Free-1-1gb, Asia Pacific, monthly price Free; no paid trial selected. Free form forced PostgreSQL18 and disabled version selection. Source MySQL retained unchanged.
- Direct target: PostgreSQL18.7. Local isolated container `jotdown-migration-postgresql-probe`:18.6, loopback55438, image `postgres:18-alpine`. Same major18. Docker Desktop existing installation started; daemon29.10.1. No existing volumes reused.
- Existing IntelliJ Java21.0.8 and Maven3.9.9 used with process-only JAVA_HOME. Spring Boot3.4.1 managed driver42.7.4/Flyway10.20.1, without upgrades.
- Synthetic Flyway migration + validate + persisted fixture passed on local and target; target JDBC uses verify-full. Negative absent-migration control exited1 before real fixture passed. Probe schema/history removed after execution.
- Flyway warns18 is newer than latest tested17. Runtime compatibility probe passed; vendor-tested coverage and full Hibernate/application compatibility are not established by this small fixture.

## TLS, permissions and budget

- Target libpq verify-full with downloaded project CA passed. Active session TLSv1.3, TLS_AES_256_GCM_SHA384. Deliberately wrong hostname with real host address rejected the server certificate; no query executed.
- CREATE SCHEMA, ICU collation, table/identity, trigger, PL/pgSQL function and SQL procedure all passed with real fixture. Rollback removed the named synthetic schema and was checked afterward.
- Target max_connections20, superuser_reserved_connections3. Console connection limit20. Production Hikari current max5; budget migration1 + Flyway1 + verifier1 with backend5 =8 client connections. Provider/admin/reserved sessions also consume capacity: measure actual availability before migration; do not assume20 user connections.
- Empty target database measured8,279,743 bytes before application restore. Console plan storage1GB; sufficient final capacity remains unverified until restore and size measurement. No production data copied by this ticket.
- Local ICU153.136, target ICU153.128: minor ICU differs; run comparison tests on both rather than assuming local exact equivalence.

## Comparison oracle and candidate

Synthetic SELECT-only oracle ran on restored MySQL8.4.13. Eight cases in order: case, accent, NFC/NFD normalization, sharp-s/ss expansion, trailing ASCII space, leading space, punctuation and distinct letter.

| Comparison | MySQL unicode_ci | MySQL0900_ai_ci | raw ICU local/target | rtrim + ICU local/target |
| --- | --- | --- | --- | --- |
| A / a | true | true | true | true |
| học / hoc | true | true | true | true |
| é / e + combining acute | true | true | true | true |
| ß / ss | true | true | true | true |
| x / x followed by space | true | false | false | true |
| leading space + x / x | false | false | false | false |
| a-b / ab | false | false | false | false |
| a / b | false | false | false | false |

Initial raw `und-u-ks-level1`, deterministic=false failed the required trailing-space equality. Green bounded candidate applies `rtrim(value, ' ')` only to comparison expressions with that ICU collation. Expression unique index rejected `original` after storing `Original `; byte-sensitive check confirmed stored text unchanged, and lookup returned the row. Fixtures rolled back on both engines. Do not apply rtrim to0900 NO PAD contexts by default.

This establishes a feasible scoped comparison expression, not universal MySQL UCA equivalence. Schema/persistence must explicitly cover email/label lookup+uniqueness and every relevant trigger/routine comparison, check actual snapshot collisions and run expanded fixtures. Routine parameter0900_ai_ci versus table unicode_ci coercion must be characterized with original routines on the isolated restore. AC09 remains partial until those gates pass.

## Deployment and source writers

Repository Render blueprint identifies existing Docker backend, prod profile and auto-deploy on commit. Live dashboard deployment permission, current environment, active deployment and sources outside the repository have not been verified. No deploy was attempted. Before final snapshot stop all backend instances/API writes, offline sync push and scheduled cleanup; direct DB clients/other deployments require live inventory.

`CleanupScheduler.cleanupSoftDeletedRecords` runs daily02:00 and physically deletes notes/shares/attachments/sync queue. Sunday03:00 Cloudinary method currently only logs intent. Scheduler timezone is not explicit in this class; verify actual JVM deployment timezone. Stopping HTTP alone does not stop this scheduler.

A target credential accidentally appeared in one failed tool diagnostic during private environment-file generation. It was never committed; production deployment is blocked until the user rotates it. Further scripts keep credentials separate and private. Rotation is not automated.

## Acceptance status

- AC01 environment portion: same major18, free console plan, Java21 and actual managed-driver/Flyway fixture passed; full application compatibility remains for schema/persistence acceptance.
- AC09: eight synthetic oracle cases and scoped candidate passed; complete source behavior/collisions still pending.
- AC17: target TLS, rights, ICU and connection ceiling verified; post-restore storage/capacity remains pending.
- Ticket01 deployment/write-source inventory criterion remains open because live Render permissions and external writers were not verified.

Sources: [Aiven free-tier limits](https://aiven.io/docs/products/postgresql/concepts/pg-free-tier), [connection limits](https://aiven.io/docs/products/postgresql/reference/pg-connection-limits), [PostgreSQL ICU collations](https://www.postgresql.org/docs/18/collation.html). These document expectations; observations above are direct probes. Context7 served PostgreSQL17 collation examples and nearest Flyway10.22 docs because10.20.1 was unavailable; compatibility conclusions use executed10.20.1 artifacts.

Local image digest: postgres@sha256:898c60cb390d1085bc97bdd6a1ae968757421df394b071848b52b1c09c89d6a5. This run used the digest returned by Docker inspection; use it to reproduce the recorded18.6 fixture.
