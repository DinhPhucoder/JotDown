# Ticket10: Aiven PostgreSQL rehearsal

Status: **PARTIAL — DO NOT CUT OVER**. Direct rehearsal on 2026-12-11 (Asia/Saigon), integrated revision `d926786`; actual Pusher and Render settings refreshed on 2026-12-13. No source production writes, production deployment/cutover, backup deletion or paid-plan change. Actual Pusher transport now passes; remaining deployment, frontend-host, writer-inventory and final-snapshot gates are described in [the production gate refresh](postgresql-production-gates.md).

## Target isolation and schema

The existing Aiven `jotdown-postgresql` service is the target. Its original database had zero public base tables and measured 8,279,743 bytes; it remains untouched. Two initially absent databases were explicitly created: `jotdown_ticket10_snapshot_20261211` for the frozen restored snapshot, and `jotdown_ticket10_fixture_20261211` for synthetic SQL/API/browser checks. No unknown database or schema was dropped or overwritten.

Both fresh databases applied reviewed Flyway V1–V11 in strict order. No baseline, out-of-order execution, checksum repair, constraint disabling or trigger bypass was used. Snapshot history is exactly 1,2,3,4,5,6,7,8,9,10,11 with zero failed migrations. The application suite validated all Hibernate mappings against the real remote fixture database. Managed Java 21/PostgreSQL JDBC 42.7.4/Flyway 10.20.1 dependencies were unchanged. Flyway's warning that PostgreSQL 18 is newer than its vendor-tested 17 remains a limitation, despite actual successful migration and application checks.

Semantic inventory found all 21 expected business routine names, zero missing; four original business triggers; ten support functions and five additional support triggers. Support objects implement PostgreSQL helpers and MySQL timestamp/enum behavior and are counted separately. The raw total is therefore not expected to equal the source trigger/routine count.

## Snapshot reconciliation and comparison

The verified isolated MySQL 8.4.13 restore was used as the only import source. Its original restored `jotdown` remained frozen; only synthetic databases were used by earlier source oracles. After the interrupted session, Docker was stopped: the first import failed closed at connection SQLSTATE 08S01 before transfer. Existing Docker Desktop and the named isolated restore were restarted, its changed loopback port was rechecked, and the private configuration was corrected. No live MySQL was connected for writes.

Import passed for 17 tables and 222 rows, then a separate validation after all business/browser checks passed again. Every explicitly mapped column and complete key was compared, including NULL, JSON logical values, exact strings/password hashes, ID/composite relations, timestamps, soft deletes, note versions and attachment metadata. Every next identity value was verified against source AUTO_INCREMENT, including empty tables. Source transaction isolation was REPEATABLE_READ; JVM/session/comparison time convention was UTC. PostgreSQL history remains independent; the three MySQL history rows reside only in migration_archive.

The enabled constraints and comparison indexes accepted the full snapshot without a unique-key collation collision or normalization. An additional read-only source-versus-target pair comparison covered every distinct-row pair in users.email (45), labels.name (36), notes.title (136) and notes.content (136): 353 pairs, zero equality mismatches. The eight existing Unicode boundary cases also passed directly on target, including accents, NFC/NFD, sharp-s expansion and PAD SPACE. Raw ICU's trailing-space mismatch was correctly handled by the reviewed comparison helper. These checks cover the observed snapshot and bounded edge matrix, not every possible Unicode input.

All five migrated Cloudinary URLs returned HTTP 200 to HEAD requests. No image bytes were downloaded/copied, and no Cloudinary asset was uploaded or deleted.

## API, routine and browser evidence

The existing complete Maven suite ran on the separate remote fixture database: 37 tests, zero failures/errors/skips. Coverage includes login/Laravel-format bcrypt/preferences and argument bounds; note routines/triggers/protection/pin/version/response read-back; labels and personal classification; READ/EDIT/outsider sharing/revoke/restore/self-share guards; attachment metadata/permissions/enum/timestamp behavior; offline cursor/conflict/tombstone and per-item API transactions; native bulk Unicode/JSON/owner/queue behavior and whole-call rollback. All 21 business routines belong to these reviewed SQL test groups. Mail and Pusher stand-ins in existing tests are explicitly external notification boundaries; they do not establish real delivery.

The unchanged frontend source at the ticket08 checkout is identical to this integration's frontend and reused its installed dependencies. An isolated Playwright context used localhost:5173 and a real backend:18090 connected to the remote fixture database:

- Synthetic Laravel-format account login returned 200. Note creation returned 201; editing returned 200. Title/body survived a full reload.
- While offline, editing the same note showed the existing Offline badge/banner. Reconnection sent the queued change through the existing sync endpoint: 200 and success_count 1. Reload still showed the offline title/body. No IndexedDB database, queue or browser storage was reset.
- The existing delete UI removed the note; reload showed its absence. A subsequent guarded cleanup physically removed only that exact synthetic note by ID, owner email, title and expected soft-deleted state.
- Runtime console errors identified the absent Pusher app key. Actual realtime remains unverified; this browser run used no transport stand-in. The browser tab and both task-owned services were stopped; ports 5173/18090 had no remaining listeners.

This browser run is bounded CRUD/offline verification. The complete permission/protection/attachment/failure matrix above was executed through the real remote API/SQL suite, rather than repeated in every UI flow. A password for an actual transferred end-user account was not available: hash values reconciled exactly, and the migrated-format synthetic login passed, but existing-user password login remains a production acceptance check.

## TLS, rights, storage and free connection budget

Direct target: PostgreSQL 18.7; local rehearsals 18.6, same major 18. JDBC used project CA and sslmode=verify-full. Active TLS was TLS1.3/TLS_AES_256_GCM_SHA384. The original environment ticket also recorded a failed wrong-hostname negative control; that negative control was not repeated here.

Transactional schema/table/identity/ICU/function/procedure/trigger capability fixtures passed and rolled back on target. Target ICU 153.128 differs from the local 153.136, so the snapshot and edge comparisons were actually rerun remotely.

Target max_connections 20, three superuser-reserved slots. Eight simultaneous verified JDBC connections succeeded; nine total client sessions including the provider session were observed, then all owned probe connections closed. Operational budget: backend pool 5 + importer 1 + Flyway 1 + verifier 1 = 8; verify actual free capacity before every maintenance phase. Remote tests used pool maximum 2/minimum idle 0 per cached Spring context and were completed before browser services started. End-of-rehearsal observation was two clients.

Snapshot database measured 9,762,495 bytes after import. All connectable databases together measured 44,249,531 bytes. This does not include every provider filesystem/WAL/backup overhead. The prior console evidence recorded a free 1GB plan; its current quota/remaining disk and billing setting still need live console confirmation before cutover. No upgrade was requested or performed.

## Timing and rollback dry run

| Phase | Measured result |
| --- | --- |
| Snapshot fresh Flyway SQL migration execution | 12.205s; end-to-end shell timing lost in session interruption |
| Fixture fresh Flyway SQL migration execution | 11.920s within application suite |
| Remote snapshot import plus full built-in comparison | 42.560s |
| Independent post-business snapshot comparison | 15.314s |
| Complete remote 37-test Maven execution | 248.030s wall time |
| Isolated rollback/reconciliation fixture | 2.870s |

These are measured rehearsal phases, not a promised maintenance duration. Final writer shutdown, fresh dump/Drive verification, restore, deployment, real realtime checks and operator decisions are additional time. The earlier backup/restore report remains separate evidence.

The rollback fixture used reserved synthetic IDs and real target tables. An uncommitted failing update was rolled back and the baseline read back unchanged. After a separately committed update plus insert, writes stopped, both delta rows and expected versions were retained in a private synthetic journal and reconciled before deciding cleanup. Both notes and their test account were then removed by exact IDs. This establishes database rollback/delta preservation behavior; switching Render connections back to MySQL was not performed or claimed. Never repoint production to an old snapshot after new PostgreSQL writes without reconciliation.

## AC matrix

PASS below means the stated rehearsal evidence, not production acceptance.

| AC | Rehearsal result and remaining gate |
| --- | --- |
| AC01 | PASS same major 18 and actual managed-driver/application compatibility; current free plan/quota console confirmation pending |
| AC02 | PASS fresh V1–V11, independent history, Hibernate validation on Aiven |
| AC03 | PENDING final stopped-writer/DDL-free snapshot; retained rehearsal backup is not the final snapshot |
| AC04 | PASS prior isolated 17-table/222-row MySQL restore and verified two copies; final snapshot restore must repeat |
| AC05 | PASS 17-table whole-value/key import and independent later comparison |
| AC06 | PASS full logical values, hash bytes, metadata, timestamps, NULL/JSON/soft-delete/version comparison |
| AC07 | PASS sequences plus remote constraint/default/cascade/failure suite |
| AC08 | PASS 21 business routines/four business triggers semantic inventory and remote SQL behavior suite; helpers counted separately |
| AC09 | PASS snapshot 353-pair comparison, unique collision gate and bounded Unicode cases; no universal ICU parity claim |
| AC10 | PASS remote synthetic migrated-format login and note/label API plus bounded UI; actual transferred-user password login pending |
| AC11 | PASS remote READ/EDIT/outsider/share/restore/revoke/self-share API/SQL suite |
| AC12 | PASS remote protection/pin/version/timestamp/response-persisted suite |
| AC13 | PASS all migrated image HEADs 5/5 and remote masking/permission/metadata suite; no real upload/delete |
| AC14 | PASS rehearsal: remote cursor/conflict/bulk/API, actual browser offline reconnect and actual Pusher transport/private-channel authentication; see production gate refresh for transport scope |
| AC15 | PASS remote physical/soft-delete/cascade/rollback SQL/API fixtures |
| AC16 | PASS isolated databases and identifiable fixtures; exact browser/rollback fixture cleanup; remaining suite fixtures retained for pending gates, no real mail/production broadcasts |
| AC17 | PARTIAL direct rights/TLS/ICU/connection/storage observations passed; current console quota/free plan confirmation and credential rotation pending |
| AC18 | PARTIAL checklist and isolated rollback/delta reconciliation passed; live Render writer/configuration/deployment inventory and production routing dry run pending |
| AC19 | PENDING separate production acceptance and explicit user sign-off |
| AC20 | NOT STARTED; backups and copied rehearsal data retained until acceptance |

## Blocking gates

1. Actual Pusher transport and private-channel authentication passed on 2026-12-13 with two isolated synthetic users, real TLS websockets and four received event types. The original missing-key browser observation above is historical; see the refresh for the separate mail-disabled share-create limitation.
2. Render service settings, deployed revision and runtime key/secret-file inventory were read live on 2026-12-13. PostgreSQL CA delivery/path, exact frontend publication target and complete external writer inventory remain unresolved. No configuration change or deploy was performed.
3. The target password exposed in an earlier diagnostic required rotation before production. Rotation is handled by the separate credential-verification checkpoint; this refresh used the current private URI successfully but does not independently prove how it was rotated. No credential value is in this report or Git.
4. No final maintenance snapshot, production change, acceptance or cleanup may proceed while the above or any unexplained mismatch remains.

## Maintenance and rollback checklist

1. Verify free plan, available disk/connections, rotated credential/CA and intended deployed revision. Inventory every backend instance, scheduler, sync/API client and direct SQL writer; repository configuration alone is insufficient.
2. Declare maintenance; stop every writer and scheduler and prohibit DDL. Record UTC times and independently verify the stop. Preserve device IndexedDB/unsent queues.
3. Capture a fresh full consistent MySQL dump/manifest; verify local/private Drive sizes and SHA-256; restore to isolated MySQL. Do not substitute this rehearsal's snapshot.
4. Apply the reviewed strict fresh PostgreSQL migrations and check history, Hibernate and semantic object inventory. Import from only the verified frozen restore, then compare every table/value/key/sequence and collision gate. Do not normalize, deduplicate, omit or discard mismatches.
5. Run controlled account business/offline/actual realtime checks, then verify exact fixture cleanup and snapshot state. Measure each phase. Verify current target capacity and credential runtime configuration before routing the existing backend.
6. Before any new production PostgreSQL writes, failed gates permit returning to unchanged MySQL after verifying its readiness. After any new writes, stop writes, preserve/export and reconcile the delta first; do not blindly repoint to the old source.
7. Open writes only after all gates pass. Obtain user acceptance from the full report. Only after that acceptance, perform the already-scoped inventory-based deletion of migration copies; source MySQL, unrelated existing volumes and provider backups are outside that scope.

## Retained resources and limits

Keep both verified backups, isolated source restore and prior local rehearsal resources. Keep the ticket10 remote snapshot database, fixture database with remaining synthetic suite rows, private operator scripts/configurations/logs and synthetic delta journal until the remaining gates and acceptance are resolved. The exact private inventory is in the operator handoff. The task-created temporary directory junction was removed without deleting its referenced installed dependencies.

Only this evidence document is added by ticket10. No API, migration, runtime configuration, frontend source or dependency was changed here. Existing source/test changes are the integrated V11 commit. Final diff/scope review and whitespace check were performed; no additional tests/build/lint were run after the completed remote suite and bounded browser checks because only reporting changed.
