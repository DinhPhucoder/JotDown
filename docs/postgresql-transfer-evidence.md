# Ticket09: full snapshot transfer evidence

2026-12-10, local isolated rehearsal only. No Aiven production import, source production write, duplicate backup upload, deployment or cutover.

## Result

The existing verified MySQL8.4.13 restored snapshot was imported into two separately created PostgreSQL18.6 databases, `jotdown_ticket09` and `jotdown_ticket09_repeat`. Both full comparisons passed, and a subsequent standalone comparison of the first database passed. Seventeen tables, 222 rows: seven public business tables and ten migration_archive tables. PostgreSQL public Flyway history remained independent; MySQL history's three rows went only into migration_archive. Applied V1–V7 and V10 were unchanged. After merging integration2284e2a, a third fresh database `jotdown_ticket09_integrated` applied nine migrations including V8 and passed the same222-row/all-column/sequence import. The two earlier databases correctly rejected applying late V8 below V10 under strict Flyway ordering; they were left unchanged, and their standalone data comparisons still passed. No out-of-order override was added. Pending sync migrations are not required for this data-only comparison and their routine coverage remains separate.

| Table | Rows |
| --- | ---: |
| users | 10 |
| notes | 17 |
| labels | 9 |
| note_labels | 5 |
| note_shares | 10 |
| note_attachments | 5 |
| sync_queue | 0 |
| cache | 0 |
| cache_locks | 0 |
| failed_jobs | 0 |
| flyway_schema_history (archive) | 3 |
| job_batches | 0 |
| jobs | 46 |
| migrations | 17 |
| password_reset_tokens | 0 |
| personal_access_tokens | 8 |
| sessions | 92 |

Each comparison reads every explicit column and compares full primary/composite keys and logical values, including NULL, exact text/password hashes, nested JSON, version, attachment metadata, all timestamps and soft-delete state. Source UTC session and target UTC session plus LocalDateTime preserve source precision0 values without timezone conversion or truncation. Source REPEATABLE_READ provides one data snapshot; the restored source was frozen and no application/scheduler connected to these target databases. Every identity's next value equals restored source AUTO_INCREMENT, including empty failed_jobs/sync_queue. No constraints or triggers were disabled; any trigger-induced inserted-row difference fails the comparison.

## Failure and boundary evidence

CLI tests use real JDBC SQL on dedicated synthetic MySQL/PostgreSQL databases, never the restored snapshot. Five executed unittest cases passed in74.257s (one inherited missing-configuration check is repeated); additional subcases cover the failure matrix. Passing coverage includes exact ID9007199254740993, UINT32 file_size/epoch4294967295, attempts255, version2147483647, NULL, Unicode nested JSON, trailing spaces, hash text and distinct whole-second UTC timestamps. Equal row counts with a changed value, missing row, sequence drift and a nonempty import target all fail. Version2147483648 and unsigned bigint18446744073709551615 stop without narrowing. An added FK inconsistency returns23503 and the earlier user inserts roll back. A synthetic BEFORE INSERT trigger returning NULL cannot make an import report PASS; earlier writes roll back. A corrected fixture then imports successfully. Unknown source tables are rejected rather than silently omitted.

The public CLI missing-configuration behavior and unknown-source-table gate were observed failing before their implementations and passing afterward. Remaining edge/failure cases are regression verification. Structured reports exclude row/key/private values and exception text. Backup/Drive copies and the existing restored source are retained unchanged. Additional local databases containing copied data are retained for ticket12 acceptance cleanup: `jotdown_ticket09`, `jotdown_ticket09_repeat`, `jotdown_ticket09_integrated`; synthetic databases: MySQL/PostgreSQL `jotdown_ticket09_fixture`.

## Acceptance boundaries

AC05/AC06/AC07 snapshot value/sequence transfer portion passes on this rehearsal. Full business constraint/default/cascade fixture coverage belongs to the owning schema/routine tickets. This is not the final stopped-writers snapshot or target storage/cutover acceptance. Operator acknowledgements cannot prove remote writers stopped. No application E2E, remote target data import or production SQL was run here. Flyway10.20.1 warns PostgreSQL18 is newer than vendor-tested17; real8- and9-migration executions passed. Context7 had no42.7.4-specific documentation and served current JDBC datetime documentation; executed driver42.7.4 supplied compatibility evidence.

See [CLI operation and test instructions](../tools/postgresql-migration/SNAPSHOT_TRANSFER.md). No new dependency or runtime API was introduced.
