# Snapshot transfer and full comparison

Temporary Java21 JDBC CLI. Uses the approved existing PostgreSQL42.7.4 and temporary MySQL Connector/J9.1.0, already cached locally; no application dependency added. Append the MySQL driver JAR to the probe classpath. PostgreSQL schema must already be created from reviewed Flyway migrations. Routine completeness is a separate acceptance gate; data-only transfer does not require routines.

```powershell
java --class-path $migrationClasspath tools/postgresql-migration/SnapshotTransfer.java import C:\private\snapshot-transfer.properties
java --class-path $migrationClasspath tools/postgresql-migration/SnapshotTransfer.java validate C:\private\snapshot-transfer.properties
```

The external UTF-8 Java properties file contains `source.url`, `source.user`, `source.password`, `target.url`, `target.user`, `target.password`, `isolatedSnapshot=true`, `targetWritersStopped=true`. URLs must not embed credentials. Source must be the verified isolated MySQL restore, never the live source. A remote target requires `sslmode=verify-full` and its CA. Both acknowledgements are operator evidence, not automatic proof: stop application, scheduler and other writers, prohibit DDL and give the source account SELECT/metadata-only rights where possible. This rehearsal used the existing isolated restore account with JDBC read-only enabled; production was never connected.

`import` requires all 17 destination tables empty and locks them exclusively for the transaction. `validate` locks them in SHARE mode. Do not run either with application writers. All constraints and triggers remain enabled; no replication-role change or trigger bypass. An insertion failure or any post-insert mismatch aborts the transaction. Trigger row drops or mutations cannot silently pass the full comparison. Jobs/sessions/tokens are only copied into `migration_archive`; no worker or scheduler is invoked. Existing public Flyway history is never imported over.

Mapping is explicit for every table, column and full primary/composite key. Extra/missing source base tables or columns fail closed. Comparison covers every logical value and NULL by key, not just totals: text/hash remains exact, JSON is compared through PostgreSQL jsonb canonical rendering without rewriting imported json, numeric values use exact BigInteger, and timestamps use LocalDateTime with UTC sessions. Reject values beyond signed target numeric domains, note versions above existing Java Integer range, and invalid booleans. Foreign/check/unique constraints also validate source values. No normalization, deduplication or truncation. Any collation collision fails insertion.

Every source AUTO_INCREMENT is copied exactly using transactional `ALTER SEQUENCE RESTART`, then checked from last_value/is_called, including empty tables. Unlike setval, restart participates in rollback. The source is held in a single REPEATABLE_READ read-only transaction; the restored source must remain frozen. Reports contain only status, table names, row/column counts, isolation/timezone and failure category/SQLSTATE. Exceptions/SQL/key values are deliberately withheld. No credentials, row values, hashes of private values or private paths are printed.

## Tests

Approved seams are CLI/SQL snapshot comparison. `SnapshotFixtureSql.java` is only the SQL fixture boundary; it refuses any database URL without the dedicated `jotdown_ticket09_fixture` name. Create a separate synthetic MySQL database with the same source DDL and separate PostgreSQL database with reviewed migrations. Never point the fixture configuration at the restored real snapshot. It deletes/resets only synthetic fixture rows. Set `MIGRATION_JAVA`, `MIGRATION_CLASSPATH` and `MIGRATION_FIXTURE_CONFIG` (external file), then:

```powershell
python -m unittest discover -s tools/postgresql-migration -p test_snapshot_transfer.py
```

Without fixture configuration, SQL checks skip explicitly. With it, real JDBC/SQL checks cover roundtrip, range/NULL/JSON/whole-second UTC timestamps, nonempty overwrite refusal, missing row, changed value with equal counts, sequence drift, Java version/unsigned-bigint overflow, FK error rollback and an INSERT trigger silently dropping a row. The CLI missing-file and source-inventory gates were observed red then green. The regression scenarios were then verified on the real engines. No fake database success claim.

Comparison currently retains each table in memory; suitable for the measured 222-row rehearsal, not a streaming guarantee for arbitrary future snapshots. Rehearsal evidence is in [postgresql-transfer-evidence.md](../../docs/postgresql-transfer-evidence.md). Preserve all snapshot and rehearsal copies until ticket12 user acceptance.
