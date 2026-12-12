# Ticket11 production cutover evidence

Observed 2026-12-13 (Asia/Saigon). **PARTIAL - BACKEND LIVE ON POSTGRESQL**. The final stopped-writer snapshot, two-copy download/hash verification, isolated restore and complete PostgreSQL import/reconciliation passed. Singapore now runs the exact reviewed PostgreSQL revision; fresh public health/database checks pass. Frontend production promotion and production business smoke remain pending. All backups remain retained pending explicit AC19 acceptance. The sections below retain chronological evidence and superseded preflight blockers.

## Reviewed release reference

The complete reviewed integration revision `aa02dba435012f8382e8081920c54e18a829ceb9` was published to the dedicated remote branch `codex/postgresql-migration`. A subsequent `git ls-remote` returned the exact same SHA. Neither `main` nor `master` was changed. The ticket11 checkout starts from this revision and contains reporting only.

The existing Render and Vercel topology is recorded in [production gates](postgresql-production-gates.md). The latest backend deployment evidence below supersedes its historical MySQL inventory; frontend promotion remains a separate gate.

## Backup capability preflight: PASS with bounded deletion evidence

A new final-cutover folder was created in the already authenticated private Google Drive account. Its sharing dialog showed exactly the owner and restricted general access. A task-owned, non-sensitive 88-byte probe was uploaded once, downloaded, and compared against the local original: byte sizes and SHA-256 matched. The owner's enabled Move to trash control was observed without deleting anything. Earlier rehearsal deletion capability remains historical evidence; this preflight did not execute a deletion.

The probe and downloaded copy are retained for the post-acceptance cleanup inventory. All application backups remain retained. The final stopped-writer snapshot is still pending; the old rehearsal snapshot cannot satisfy AC03.

The approved restore implementation refuses the retained rehearsal resource names. A private operator wrapper selects distinct final-cutover container/volume names and calls that same restore implementation. It has not been run. No existing container, volume or backup was removed or overwritten.

## Frontend build environment parity: PASS

The existing masked Vercel variables were copied through their UI controls and compared privately without revealing values in logs or changing configuration. API origin matches the existing Render origin, realtime debugging is disabled, and the frontend Pusher key and cluster match the backend configuration used in the completed actual transport rehearsal. These keys apply to Production and Preview as recorded in the earlier inventory.

A successful copy was confirmed explicitly; Vercel copies `NAME=VALUE`, which was parsed before comparison. An unchanged clipboard was rejected rather than treated as evidence.

## Preview build: BLOCKED

The Vercel Create Deployment dialog could not resolve the dedicated branch because it returned `GitHub API rate limit exceeded. Please retry after a few minutes.` The Create Preview Deployment button remained disabled. After a cooldown of several minutes, resolving the exact immutable integration SHA returned the same error. Both forms were cancelled; no manual preview build was submitted.

A successful fresh preview build and revision check remain required before maintenance. The configured ignored-build command can cancel documentation-only revisions; when deployment becomes available, explicitly bypass that skip for the release build. No setting was changed to work around the limit. Automatic Git-triggered preview availability has not yet been confirmed.

A later cooldown check successfully resolved the exact integration SHA to `codex/postgresql-migration` in Preview and enabled creation. One preview submission then returned `There is no GitHub account connected to this Vercel account.` No deployment was created. The dialog was cancelled; no account connection, OAuth permission, authentication or security setting was changed. Connecting the intended GitHub account requires the user's manual action before the preview gate can continue.

The coordinated writer inventory additionally identifies a second live Spring backend in Oregon, `srv-d792pgruibrs73bedc6g` (`https://jotdown-backend-8pz8.onrender.com`), sharing the same source MySQL database and cleanup scheduler. The approved cutover must stop both this service and the Singapore service before the final snapshot. After cutover, Oregon must remain suspended with its service and data retained. Neither service was suspended during this preflight.

## Source and target observations

A fresh read-only source metadata query again observed one other Daemon connection, no other same-account client session, no events in the observed default database, and zero visible active write/DDL commands. The earlier explicit two-schema event query found no events in `jotdown` or `defaultdb`. The global event scheduler remains ON. These bounded observations do not prove idle or reconnecting external consumers are stopped.

A fresh TLS-verified target connection succeeded against PostgreSQL 18.7 using the current private URI and CA. It observed maximum connections 20, two client sessions, an empty default public schema, and database-creation capability. A further read-only inventory measured 44,249,531 bytes across connectable databases and confirmed the proposed unique production database name absent. No target database was created. The free provider plan observation remains the earlier dashboard evidence; logical database sizes alone do not remeasure total service disk usage.

## Remaining production gates

- Verify a fresh preview build from the exact reviewed integration revision; verify the backend production profile and current complete deployment/writer inventory.
- Confirm the maintenance trigger with the coordinating operator, then stop every writer/DDL source and record identities/timestamps. No maintenance was started during preflight.
- Create a new final snapshot; verify local/private Drive copies, restore in fresh isolated resources, migrate into a new empty target, and reconcile every table/value/key/sequence from that final snapshot.
- While writers remain stopped, configure the reviewed backend revision, target connection and `DB_SSL_ROOT_CERT=/etc/secrets/ca.pem`, retaining TLS hostname verification and all unrelated integration values.
- Verify startup/Flyway/Hibernate and controlled production business, offline/conflict and realtime flows; promote the matching frontend only within the coordinated cutover.
- Preserve all PostgreSQL writes in the delta journal before any rollback decision. Do not reset browser storage or unacknowledged queues.
- Present the AC01-AC18 production evidence for explicit user acceptance (AC19). No backup cleanup (AC20) before acceptance.

## Verification limits

Executed checks were dedicated-branch publication/readback, authenticated dashboard observations, the non-sensitive Drive upload/download comparison, private frontend environment comparisons and read-only database metadata queries. No tests/build/lint were rerun for this evidence-only change. Production smoke/E2E, final backup/restore/import/reconciliation and acceptance are NOT RUN.

## Authentication recheck after user connection

After the user reported completing the account connection, a fresh read of Vercel Account Settings â†’ Authentication showed GitHub `DinhPhucoder` as a sign-in method, recently used. The account avatar was `maildungdecode-4955`, matching the Hobby project scope. This confirms the account connection is visible; the earlier conclusion that the user still needs to connect it is superseded.

In the same Chrome window, Create Deployment resolved immutable `aa02dba435012f8382e8081920c54e18a829ceb9` to `codex/postgresql-migration`, Preview. Submitting it still returned `There is no GitHub account connected to this Vercel account.` A full page reload followed by one bounded repeat of exact-SHA resolution/submission returned the same error. Both dialogs were cancelled. No preview deployment was created or built; no production setting changed. The project Connect page also listed `jot-down-github`, updated Dec 13, but this connector listing does not establish that deployment's Git credential path works.

The contradictory account/deployment state is a current Vercel integration blocker with no verified root cause. No OAuth, reconnect/disconnect, permission/security change, or account sign-out was automated. No writer was stopped; the maintenance gate remains blocked. Neither a successful build nor source-bundle verification can be claimed. The separate Meet window was untouched.

Read-only Git settings inspection confirmed `DinhPhucoder/JotDown` as Connected Git Repository (Apr 5), and explicitly showed no deploy hooks. Thus no pre-existing hook provides an alternate trigger. The reviewed commit's author/committer email matches an email listed on this Vercel account; this bounded comparison does not prove GitHub's author association. No commit attribution was changed.

Official [collaboration troubleshooting](https://vercel.com/docs/deployments/troubleshoot-project-collaboration) and [Git access troubleshooting](https://vercel.com/docs/errors/error-list) distinguish the account login connection, connected repository and GitHub App repository permissions. These docs do not establish the root cause of the observed contradictory error. The public [Vercel status](https://www.vercel-status.com/) and [GitHub status](https://www.githubstatus.com/) pages reported all systems operational when checked; account-specific integration failures remain possible. No existing deploy hook, authenticated CLI fallback, or successful deployment was verified. A [December 9 community report](https://community.vercel.com/t/vercel-github-integration-not-triggering-deployments-github-api-rate-limit-exceeded/1000000794) describes similar rate-limit/absent-deployment symptoms, without a confirmed resolution; it is supporting context only.


## Direct CLI preview: PASS

The user authorized direct Vercel CLI deployment after the Git integration errors. Official `vercel@69.1.0` ran ephemerally outside the repository, without adding a project dependency or changing a package lock. The user manually approved its device authentication. A fresh authenticated identity/project check matched the existing account and `jot-down` project, with root `frontend`, Node 24, Vite and output `dist`.

An immutable Git archive of reviewed `aa02dba435012f8382e8081920c54e18a829ceb9` supplied the upload. All 86 frontend files matched that archive byte for byte; the dry-run's 243 uploaded files were tracked archive content. Private environment and CLI settings files were excluded. Pulled Preview API origin, debug flag, Pusher key and cluster all matched the verified existing configuration. No cloud environment value changed.

One forced uncached Preview deployment completed successfully: `dpl_7oWMy5WgCLmSZtDD3LfJotpMsuEb`, [immutable preview](https://jot-down-9ua0xqq2v-maildungdecode-4955s-projects.vercel.app). Build logs record Vite 8.0.9, 2,550 transformed modules and completion at 2026-12-12 18:04:23 UTC. Existing chunk-size/dynamic-import warnings did not fail the build.

Existing Vercel Authentication protection remained enabled. Isolated Playwright was redirected to Vercel login; this is not an application failure. The already authenticated desktop Chrome session loaded the exact preview landing and login route without entering application credentials. Served HTML referenced `index-q8JddAyt.js`, `chunk-BNv3lrIs.js` and `index-CLPNDwbJ.css`, matching the build log, and explicitly identified the same deployment ID. This establishes preview source/build/render evidence; production business checks remain pending.

This supersedes the preview blocker above. Production remains unchanged. Maintenance, final snapshot, target import and production promotion have not begun; both writers and all backups remain retained pending the coordinated cutover and later AC19 acceptance.


## First maintenance attempt: stopped before snapshot

After the coordinator's go, Singapore suspension was accepted and `Suspended by you` was observed. The supplied second writer's service URL then returned `Service not found`. A fresh authenticated inventory showed only one workspace, Singapore as its sole ungrouped service, and an empty Production environment in the existing `jotdown` project. The Oregon identity could therefore neither be verified nor stopped.

The attempt stopped before creating a final snapshot, stop receipt, target database or import. To bound downtime, Singapore was resumed with its original MySQL environment and revision; the dashboard explicitly reported `has been resumed`. Its resumed application began startup at 2026-12-12 18:12:22 UTC with the existing production profile. Two 55-second health requests timed out during cold startup. The application then logged successful startup at 18:15:20 UTC (189.51 seconds); fresh `/up` and `/api/ping` requests both returned 200, with the latter reporting database connected. Original MySQL availability was restored.

Fresh read-only MySQL metadata observed one Daemon, no other client session, no active write/DDL command and no scoped event. This point-in-time absence does not replace the missing writer identity/stop evidence. All source data, backups and deployment settings remain preserved. A second maintenance attempt requires resolving that inventory discrepancy first.

## Final stopped-writer snapshot and production target: PASS

The user explicitly confirmed that they had deleted the Oregon backend and that Singapore is the sole remaining backend. This supersedes the earlier instruction to retain Oregon suspended and resolves the missing-service inventory discrepancy; the migration operator did not delete it. The user authorized continuing on the dedicated migration branch, without merging `main` or `master`, and retaining backups until explicit AC19 acceptance.

On the second maintenance attempt, Singapore suspension returned `JotDown has been suspended`; a fresh dashboard read showed `Suspended by you`. After suspension, source metadata showed only the event-scheduler Daemon, zero other client sessions, no events in `jotdown` or `defaultdb`, and zero visible active write/DDL commands. A new operator stop receipt covers the sole remaining backend, API/sync/cleanup scheduler, external-consumer inventory and DDL prohibition. This is bounded operator and metadata evidence, not a database-level access revocation.

The final snapshot ran from 2026-12-12 18:23:45 UTC to 18:25:07 UTC after the stop receipt. It contains all 17 tables and 222 rows, four triggers and 21 routines; its 164,967-byte dump SHA-256 is `ab53dc5a64d651f212816fee806c20d2d32e5d8bdc094e657fe3eb97aec019c5`. These counts came from the new snapshot rather than the old rehearsal. A distinct final MySQL container/volume restored the complete snapshot and passed table/count/object-name inventory. Retained rehearsal resources were not overwritten or deleted.

The Drive connector could not access the already browser-owned folder (404), so the authenticated native Drive session uploaded exactly `snapshot.sql` and `manifest.json` once each. The UI confirmed two completed uploads. Both were downloaded again; complete byte sizes and SHA-256 values matched their local originals. A fresh sharing dialog showed a single owner and Restricted general access. Both copies, downloaded verification copies, older backups and the probe remain retained privately.

A fresh target query confirmed `jotdown_production_20261213` absent before creation. That new database was then created without overwriting any existing database. The first operator Flyway invocation used an incorrect filesystem path and created only an empty history; correcting the path to the reviewed `db/postgresql` applied all 11 migrations successfully without baseline or repair. Readback showed versions 1 through 11 successful. Import from the same frozen isolated final restore passed all 17 tables, every logical column/value/key and all sequence checks. A separate full validation also passed. The final snapshot's 353 comparison pairs had zero collation mismatches. Target observations were PostgreSQL 18.7, TLS 1.3 with hostname/CA verification, production database 9,754,303 bytes and two client sessions against the 20-connection ceiling.

## Production configuration saved; deployment pending

While Singapore remained suspended, the existing five database fields were aligned with the rotated PostgreSQL target and new production database; `DB_SSL_ROOT_CERT=/etc/secrets/ca.pem` was added. A private comparison verified all six values before Save. The existing CA and unrelated integration variables were retained. The branch was separately saved as `codex/postgresql-migration`; remote readback still resolves it to exact reviewed `aa02dba435012f8382e8081920c54e18a829ceb9`. No main/master merge occurred.

An initial native `set_value` operation did not persist React values and revealed original fields; subsequent grounded click/select/type operations and private comparisons corrected the prepared values before saving. An inadvertent screenshot exposed the original source password in tool output. The coordinating operator was informed; it was not written to Git or an application log. Source credential rotation must be handled manually after the rollback window; no credential reset was automated.

The deployment list still showed the original `9f8e089` deployment, with no new build queued. A Resume attempt was rejected because the native window had become minimized; subsequent activation reported user input, and a fresh read still reported minimized. No Resume was accepted at this checkpoint. Singapore remains suspended, the final PostgreSQL target is populated and validated, and frontend promotion/production smoke remain pending. Do not infer production success from these completed backup/import gates.

## Backend resumed and PostgreSQL revision live: PASS

After the user explicitly requested Resume and released Chrome control, a fresh native inventory selected only the existing Render window; the separate Meet window was untouched. The dashboard still showed Suspended by you and the saved dedicated branch. Resume returned an explicit `has been resumed` notification. Manual Deploy then selected the full reviewed `aa02dba435012f8382e8081920c54e18a829ceb9` from the specific-commit selector. Its warning stated that Auto-Deploy would be disabled to prevent accidental deployments. No main/master merge occurred.

The accepted deployment is `dep-dcepg2s9v7es73bqphu0`, [Render deployment](https://dashboard.render.com/web/srv-d7s9bau7r5hc739qjmhg/deploys/dep-dcepg2s9v7es73bqphu0). The checkout log explicitly matched that full SHA and `codex/postgresql-migration`. Maven built the reviewed Docker image. Native accessibility capture temporarily failed; fresh handle selection and screenshot-only observation recovered without another deployment submission. Build status progressed to startup and then `Deploy succeeded | Live`, duration 6 minutes 55 seconds.

Production-profile startup began at 2026-12-12 18:57:27 UTC. Logs reported Pusher initialized successfully and `Started JotDownApplication` at 18:59:49.896 UTC, in 153.295 seconds. The initial 40-second public `/up` request timed out during build/startup; it was not counted as a pass. Fresh requests after Live returned `/up` 200 with `OK` and `/api/ping` 200 with `db=connected,status=ok`.

Independent read-only JDBC checks used CA and hostname verification against `jotdown_production_20261213`: PostgreSQL 18.7, TLS 1.3, all 11 migration records successful through version 11. Before startup only the probe was connected to the production database; during startup it had six JDBC clients, corresponding to the configured five-connection application pool and one probe. Total observed client sessions were seven against the 20-connection ceiling. Successful application startup with the reviewed production profile also passed its configured Flyway and Hibernate validation gates. Root WARN logging does not provide a separate Flyway validation-success line. Flyway emitted the existing warning that PostgreSQL 18.7 is newer than its latest tested PostgreSQL 17; it did not prevent startup. No version/dependency change was made.

This proves the backend deployment and database-health gates, not transferred-user login, business/offline/conflict/realtime production acceptance or frontend promotion. The frontend operator was released to perform the separate promotion only after these checks passed. No source-data DML, backup deletion, account/permission change or credential rotation occurred in this resume/deploy step. All rollback copies and the final isolated restore remain retained; reconcile any PostgreSQL writes before a rollback decision.

## Production frontend promoted and transferred-account API verified: PASS

After the backend-health gate, Vercel CLI 69.1.0 promoted the exact verified Preview once. As documented by [Vercel promote](https://vercel.com/docs/cli/promote), this created a new Production build with Production environment values. `inspect --wait` confirmed `dpl_FyBq3Wyr7BJ6mRK9THxsoqes4Jqt` READY, [immutable production deployment](https://jot-down-ktek2h2zx-maildungdecode-4955s-projects.vercel.app). Authenticated deployment API readback matched the existing project, `source=cli`, metadata `releaseCommit=aa02dba435012f8382e8081920c54e18a829ceb9` and `originalDeploymentId=dpl_7oWMy5WgCLmSZtDD3LfJotpMsuEb`. `gitSource` is null for this archive upload; source provenance relies on that metadata and the preceding byte-for-byte archive verification. No main/master merge occurred.

Both [www.jotdown.space](https://www.jotdown.space) and [jotdown.space](https://jotdown.space) returned HTTP 200; the apex redirected to www. Isolated Playwright contexts rendered the landing and login pages with no page errors. A browser fetch from the frontend origin to backend `/api/ping` returned 200 with database connected and status ok, establishing cross-origin access. The public entry JS, dynamic chunk and CSS returned 200 with the same filenames observed in the reviewed Preview: `index-q8JddAyt.js`, `chunk-BNv3lrIs.js`, `index-CLPNDwbJ.css`. Their SHA-256 values are respectively `cfe9b83a3a9254e9b8a0bd58e24a2df62ae8d98db65aeaf326f3b1d8420c8cc5`, `6f5330f281c713c1b765ec52977b36599538b8d52c5dd3ce94d211f5b0e7debf` and `cb2f563ca30e4c932d76baac06e740edd4d4cb8db2dea10bfbdd4402b609e434`. The served entry JS includes both queue-store names and the reviewed load-queue, purge-stale and enqueue-label error markers. These are served-build checks, not a new production offline-write test.

The public README's existing demo account authenticated against the production backend: POST `/api/v1/auth/login` returned 200 and issued a token privately, followed by authenticated GET `/api/v1/auth/user` returning 200. The bounded pair completed in 6.03 seconds. No credential, token or user payload is recorded here. An initial isolated UI submit was observed for only five seconds and remained inconclusive; production authenticated UI routing is therefore PARTIAL, not an invalid-credential result. Login/API evidence does not claim production note CRUD, conflict, realtime or offline acceptance.

Private deployment, served-asset and authentication receipts are retained outside the repository. No note or notification test writes, user IndexedDB access, native Render browser control, source configuration changes or backup deletion were performed by the frontend operator. All migration backups and restore resources remain retained pending explicit AC19 acceptance.
