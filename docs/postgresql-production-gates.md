# Ticket10 production gate refresh

Observed 2026-12-13 (Asia/Saigon). **PARTIAL — DO NOT CUT OVER** applies to overall readiness. No production data writes, deployment, branch change, credential reset, paid-plan change or backup deletion occurred.

## Actual realtime: PASS

The reviewed backend ran locally against the dedicated remote Aiven fixture database with TLS `verify-full`, pool maximum 2, actual Pusher configuration and no mail credential. Two existing synthetic users logged in through the real API. Two separate TLS websocket connections to Pusher subscribed through the backend private-channel authentication endpoint.

The completed receipt records 21 passing checks: each user's own private-user subscription, cross-user private-user rejection (403), exact owner fixture identity, owner and shared-recipient private-note subscriptions, versioned update, received `NoteShared`, `NoteUpdated` with matching version, `NoteRevoked`, rejection of fresh note authorization after revocation (403), and received `NoteDeleted`. Receipt timestamps are 2026-12-12 17:01:12.934–17:01:21.711 UTC. These were actual transport events, not mocked service calls or captured payloads.

The first share-create request failed because the deliberately blank mail credential caused Resend 401; its transaction rolled back. No mail was sent. An exact-identity-guarded SQL insert then created a share for synthetic note 20 between fixture users 610001 and 610002. The existing update-share API exercised `NoteShared` without invoking mail. Consequently this proves real sharing event transport, while successful mail-backed share creation is outside this transport result. Earlier checks also observed recipient note authorization denied before sharing.

Only synthetic channels `private-user.610001`, `private-user.610002` and `private-note.20` were used. Note 20 and share 35 were soft-deleted through the API and retained as identifiable fixtures; no real user was notified. The two sockets were closed and the task-owned fixture backend stopped; port 18090 had no listener afterward. Raw credentials, logs, helper scripts and receipt remain outside Git in the private operator directory.

## Render inventory: observed, configuration pending

The existing authenticated service is `JotDown`, Free Docker, Singapore, service `srv-d7s9bau7r5hc739qjmhg`, with public backend `https://jotdown-8pwv.onrender.com`. Settings showed repository `DinhPhucoder/JotDown`, tracked branch `master`, and live revision `9f8e089acfe70720763b985a1bdc1fd7073787b7`.

Actual settings use root directory `backend`, Dockerfile `./Dockerfile`, Docker build context `.`, empty Docker command override and health path `/up`. Pre-deploy command is unavailable on this free service. A Suspend Web Service control exists; Render's maintenance-mode feature is paid and was not enabled. No setting or deployment was changed.

The environment key inventory contains existing DB, JWT, FRONTEND_URL, Pusher, mail, Cloudinary and SPRING_PROFILES_ACTIVE keys, plus legacy Laravel keys. `DB_SSL_ROOT_CERT` is absent. Secret file `ca.pem` exists and the dashboard documents runtime mounting at `/etc/secrets/<filename>`. Its contents/hash were not retrieved; an existing MySQL CA cannot be assumed valid for the PostgreSQL target. Before deployment, securely verify or replace the secret file with the target CA and configure the matching `DB_SSL_ROOT_CERT` runtime path. Keep hostname verification enabled. No source-code change is necessary for this existing configuration contract.

## Frontend and writer inventory: unresolved

The authenticated Vercel dashboard opened workspace `double-p1`, displayed a VinGlish project and an account 2FA setup dialog. It did not establish the JotDown hosting project. No account security action, permission change, frontend deployment or build-variable edit was performed. The correct existing JotDown workspace/project, public frontend origin, tracked revision and build-time API/Pusher variables still need verification before publishing the client queue fix.

Repository settings and one visible Render service do not establish the complete writer population. Other backend instances, schedulers, API/sync consumers, direct SQL access and stopped-writer/DDL timestamps remain unverified. The final two-copy snapshot and isolated restore must follow a verified writer stop in ticket11. Source MySQL, backups and unrelated resources remain preserved; AC19 user acceptance and AC20 backup cleanup remain pending.

The earlier free-plan/quota and credential checkpoints belong to their separate evidence; no stale quota measurement is promoted to a current result here. The current private target URI authenticated successfully during this transport run, but that observation alone does not establish credential rotation history.

## Verification limits

Only these two evidence documents changed in this refresh. The real transport/API checks and live dashboard observations above were executed. No additional full Maven suite, build or lint was run for this reporting-only change. The relevant diff and whitespace were reviewed before commit. This rehearsal transport pass does not replace production smoke checks, transferred-user login or explicit acceptance.
