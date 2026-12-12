# Ticket10 production gate refresh

Observed 2026-12-13 (Asia/Saigon). **HISTORICAL PRE-CUTOVER INVENTORY** — the earlier `PARTIAL — DO NOT CUT OVER` state is superseded by the final production evidence in [the ticket11 cutover record](postgresql-cutover-evidence.md). Retain this document's bounded observations and limits; AC19 user acceptance remains pending and AC20 cleanup has not started.

## Actual realtime: PASS

The reviewed backend ran locally against the dedicated remote Aiven fixture database with TLS `verify-full`, pool maximum 2, actual Pusher configuration and no mail credential. Two existing synthetic users logged in through the real API. Two separate TLS websocket connections to Pusher subscribed through the backend private-channel authentication endpoint.

The completed receipt records 21 passing checks: each user's own private-user subscription, cross-user private-user rejection (403), exact owner fixture identity, owner and shared-recipient private-note subscriptions, versioned update, received `NoteShared`, `NoteUpdated` with matching version, `NoteRevoked`, rejection of fresh note authorization after revocation (403), and received `NoteDeleted`. Receipt timestamps are 2026-12-12 17:01:12.934–17:01:21.711 UTC. These were actual transport events, not mocked service calls or captured payloads.

The first share-create request failed because the deliberately blank mail credential caused Resend 401; its transaction rolled back. No mail was sent. An exact-identity-guarded SQL insert then created a share for synthetic note 20 between fixture users 610001 and 610002. The existing update-share API exercised `NoteShared` without invoking mail. Consequently this proves real sharing event transport, while successful mail-backed share creation is outside this transport result. Earlier checks also observed recipient note authorization denied before sharing.

Only synthetic channels `private-user.610001`, `private-user.610002` and `private-note.20` were used. Note 20 and share 35 were soft-deleted through the API and retained as identifiable fixtures; no real user was notified. The two sockets were closed and the task-owned fixture backend stopped; port 18090 had no listener afterward. Raw credentials, logs, helper scripts and receipt remain outside Git in the private operator directory.

## Render inventory: observed, configuration pending

The existing authenticated service is `JotDown`, Free Docker, Singapore, service `srv-d7s9bau7r5hc739qjmhg`, with public backend `https://jotdown-8pwv.onrender.com`. Settings showed repository `DinhPhucoder/JotDown`, tracked branch `master`, and live revision `9f8e089acfe70720763b985a1bdc1fd7073787b7`.

Actual settings use root directory `backend`, Dockerfile `./Dockerfile`, Docker build context `.`, empty Docker command override and health path `/up`. Pre-deploy command is unavailable on this free service. A Suspend Web Service control exists; Render's maintenance-mode feature is paid and was not enabled. No setting or deployment was changed.

The environment key inventory contains existing DB, JWT, FRONTEND_URL, Pusher, mail, Cloudinary and SPRING_PROFILES_ACTIVE keys, plus legacy Laravel keys. `DB_SSL_ROOT_CERT` is absent. Secret file `ca.pem` exists and the dashboard documents runtime mounting at `/etc/secrets/<filename>`. A subsequent private, in-memory DER fingerprint comparison confirmed that existing `ca.pem` exactly matches the target CA; both expire on 2036-04-02. No certificate contents or fingerprints were logged. Retain that file and add `DB_SSL_ROOT_CERT=/etc/secrets/ca.pem` before deploying the PostgreSQL backend. Keep hostname verification enabled. No source-code change is necessary for this existing configuration contract.

## Frontend inventory: confirmed, build values pending

The user's corrected authenticated Vercel workspace is `maildungdecode-4955s-projects` (Hobby), project `jot-down`, connected to `DinhPhucoder/JotDown`. Its existing production deployment is `bf5cfd41222974a3c02cb042b449c777be8a3f71` from `master`. Both `jotdown.space` and `www.jotdown.space` are verified; the primary production domain is `www.jotdown.space`. No domain assignment changed.

Live Build and Deployment settings show root `frontend`, Vite preset, overridden build command `vite build`, overridden output `dist`, default install command, and Node.js `24.x`. Skipping unchanged root deployments is enabled, and the custom ignored-build command is `git diff --quiet HEAD^ HEAD .`. A latest docs-only commit may therefore cancel the needed frontend rebuild; the deployment operator must explicitly force a fresh build and verify the served revision, without changing this policy unnecessarily.

The production environment tracks `master`. Existing masked keys are `VITE_API_BASE_URL` (all environments), and `VITE_REALTIME_DEBUG`, `VITE_PUSHER_APP_KEY`, `VITE_PUSHER_APP_CLUSTER` (Production and Preview). The reviewed client supports the existing `VITE_API_BASE_URL` name; no new variable name is required. Values were not revealed or changed. Before deployment, privately confirm the API origin, Pusher key/cluster parity and debug=false. The Create Deployment dialog accepts Branch, Commit, or URL and offers Create Preview Deployment. It was cancelled without submission. A pushed dedicated integration branch can be previewed without merging main/master; this does not establish successful build or production promotion.

## Writer inventory: bounded, final stop still pending

Render Compute confirms Free 0.1 CPU/512 MB; manual scaling and autoscaling are unavailable for that service. This bounds the visible service's scale, but does not prove that no other deployment or direct consumer exists. Source inspection identifies the in-process `CleanupScheduler`: daily 02:00 SQL cleanup (JVM timezone) and Sunday 03:00 Cloudinary check that currently only logs. Suspending this backend stops its API, offline-sync processing and in-process scheduler together; external writers and DDL still require independent verification.

A read-only MySQL process/event metadata probe succeeded after correcting a local probe classpath that initially omitted the MySQL driver (`SQLState=08001`); the source endpoint remained reachable. The observation showed one other Daemon connection, no other same-account session, global event scheduler ON, no events in either `jotdown` or `defaultdb` (the private connection defaults to `defaultdb`), and zero visible active write/DDL commands. This is a point-in-time metadata observation, not proof that idle/external consumers cannot reconnect or that all writers are stopped. The final stopped-writer receipt must cover every backend/deployment, direct SQL consumer, event scheduler/DDL and their stop timestamps. The final two-copy snapshot and isolated restore must follow that verified stop in ticket11. Source MySQL, backups and unrelated resources remain preserved; AC19 user acceptance and AC20 backup cleanup remain pending.

## Concrete deployment handoff

After the remaining pre-cutover gates pass: push the exact reviewed integration revision to its dedicated branch; create a forced fresh Vercel preview build from that same revision with the existing verified values; record its immutable deployment and smoke results. Retain the current public domains until ticket11 coordinates promotion. On Render, preserve root `backend`, Dockerfile `./Dockerfile`, context `.`, `/up`, and all unrelated integration values. While writers are stopped and only after the final backup/restore/reconciliation passes, switch the existing service's branch/revision and DB host/port/database/user/password to the rotated PostgreSQL target, set `DB_SSL_ROOT_CERT=/etc/secrets/ca.pem`, and retain hostname verification. Check the precise production profile contract before submitting the environment update. No branch, environment, deployment or public routing write was made during this inventory.

The earlier free-plan/quota and credential checkpoints belong to their separate evidence; no stale quota measurement is promoted to a current result here. The current private target URI authenticated successfully during this transport run, but that observation alone does not establish credential rotation history.

## Verification limits

Only these two evidence documents changed in this refresh. The real transport/API checks and live dashboard observations above were executed. No additional full Maven suite, build or lint was run for this reporting-only change. The relevant diff and whitespace were reviewed before commit. This rehearsal transport pass does not replace production smoke checks, transferred-user login or explicit acceptance.
