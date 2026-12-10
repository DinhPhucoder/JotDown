# MySQL snapshot and isolated restore

Temporary migration tooling, Python 3.11+ standard library and Docker only. The pinned official MySQL image was verified as 8.4.13. The source connection is used only for SELECT/metadata reads and mysqldump; system users and credentials are never dumped. No application runtime configuration is changed.

## Snapshot

Choose a **new directory outside every repository**. Credentials are an external UTF-8 env file with `DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD`; never print or commit it. Prohibit source DDL during any snapshot. All scoped base tables must be InnoDB; the command refuses other engines.

```powershell
python tools/migration/mysql_snapshot.py backup --mode rehearsal --credentials C:\private\mysql-source.env --output C:\private\snapshot-new
python tools/migration/mysql_snapshot.py verify --manifest C:\private\snapshot-new\manifest.json
```

The dump includes `jotdown` and empty `defaultdb` schema metadata, data, triggers, routines and events; no system schema. One transaction covers InnoDB data. SQL rows use individual INSERT statements so manifest row counts come from the same snapshot rather than separate live queries. The manifest is published only when the expected 17 tables, four triggers and 21 routines are present. Dump bytes are written directly; shell encoding conversion is avoided. Failed output is retained and must not be treated as a usable backup.

Before export, verify Drive upload/delete capability with a disposable, non-sensitive file. Create an unshared migration folder and read its permissions. Upload `snapshot.sql` and `manifest.json` once through the Google Drive connector; verify owner-only permissions, byte sizes and both SHA-256 values with metadata readback. Save URLs and comparison receipts privately outside Git. Never duplicate an upload merely because a later step fails. Keep both copies until user acceptance under ticket12.

## Isolated restore

```powershell
python tools/migration/mysql_snapshot.py restore --manifest C:\private\snapshot-new\manifest.json
```

Restoration verifies the hash first, refuses any existing `jotdown-migration-mysql-rehearsal` container or `jotdown-migration-mysql-rehearsal-data` volume, and creates only those isolated resources. Native MySQL and project compose data remain untouched. The random root secret stays beside the manifest; the container mounts it rather than exposing it in command arguments. Docker assigns a loopback-only port; inspect it with `docker port jotdown-migration-mysql-rehearsal 3306`.

Only the streamed isolated copy has DDL definers rebound to its restore user; original dump bytes are preserved. The event scheduler stays disabled. The restore fails on SQL errors, mismatched per-table row counts or different table/trigger/routine/event name sets. A PASS receipt is written only after all comparisons pass. It proves snapshot restoration and inventory/count preservation; full value and business-behavior validation belongs to later migration tickets. Do not run production writes to test this tool. Resources and backup files are deliberately retained; no automatic cleanup or overwrite is provided.

## Final snapshot gate

The existing rehearsal is **not** the final AC03 cutover snapshot. Ticket11 must independently stop all writers (backend, sync, schedulers, external consumers) and DDL, record their identities and timestamps, then use `--mode final --stop-receipt C:\private\write-stop.json` with a new output directory. The JSON receipt must contain nonempty `all_writers_stopped_at`, `ddl_stopped_at`, `operator`, `sources_checked`. The CLI requires this operator evidence; it cannot prove that remote writers are stopped. Its digest is retained in the private manifest. Repeat the two-copy verification and isolated restore before declaring the final snapshot gate passed; arrange fresh isolated resources without deleting this rehearsal prematurely.

## Checks and evidence

```powershell
python -m unittest discover -s tools/migration -p test_mysql_snapshot.py
```

Five CLI behavior checks cover missing dump, hash mismatch, integrity before restore, absent final stop receipt and SQL restore failure without false PASS. SQL failure uses a fake Docker process boundary on Windows; it does not establish database success. The real rehearsal on 2026-12-10 separately exported/restored 17 tables with 222 rows, four triggers and 21 routines. Local/Drive dump and manifest SHA-256 values matched, with owner-only Drive permissions. Private handoff and receipts contain artifact locations; no note contents, emails, password hashes or session/job payloads are in this repository.

Reference: [MySQL 8.4 mysqldump manual](https://dev.mysql.com/doc/refman/8.4/en/mysqldump.html). Context7 lacked version-specific 8.4 coverage; the official 8.4 manual was checked directly.
