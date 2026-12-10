# Ticket08: PostgreSQL offline sync and realtime payloads

2026-12-11 (Asia/Saigon). Local synthetic fixtures on PostgreSQL 18.6, isolated databases `ticket08_v9` and fresh `ticket08_final`; no production/source writes, deployment, IndexedDB reset or real notification/upload.

## Authorized corrections and contracts

The user approved two bounded exceptions to the migration-only baseline:

- The restored MySQL bulk routine raises 1267 when its action parameter is compared with the queue's differently collated action column. A corrected routine copy in the isolated synthetic MySQL oracle applies the existing Unicode collation to that comparison. V9 ports that approved comparison correction; it preserves arguments, action dispatch, queue consumption and whole-call rollback. This is comparison with the approved corrected oracle, not a claim that the unmodified broken source succeeds.
- The existing frontend cleared every note queue entry after HTTP 200 even when the response reported failed actions. The user approved sending one existing action per request and deleting only its IndexedDB ID after `success_count = 1`. Failed/conflicted actions remain queued, the existing conflict display remains, and reconnect shows a pending warning when needed. No API acknowledgement fields, endpoint, IndexedDB version/schema or new resolution flow were added.

The API still has per-item `REQUIRES_NEW` transactions, independently committed audit entries and HTTP 200 counts/conflicts. A failed item does not roll back successful siblings. The SQL bulk procedure deliberately has different atomicity: all changes and queue deletions from one call roll back on any item failure. No attempt was made to unify these interfaces.

Native PostgreSQL invocation: `CALL sp_BulkSyncQueue(810001, '[{"action":"UPDATE","entity_id":820001,"data":{"title":"Bulk"}}]'::json);`. SQL callers use `data`; the existing HTTP API uses `payload`. The procedure has no result set. Use a normal transaction/autocommit call; a failed call leaves an enclosing PostgreSQL transaction failed until the caller rolls back. This does not emulate MySQL client transaction-control syntax. Source unsigned IDs beyond PostgreSQL's signed bigint domain remain subject to the migration's existing range gate.

V9 preserves CREATE, active owner-only UPDATE/DELETE, Unicode action comparison, NULL/empty payload no-op, rejection of non-array/invalid action payloads and deletion of only the oldest matching queue entry for that user/entity/action. The independent corrected MySQL oracle confirmed rollback after a later invalid action, JSON null becoming the text `null`, JSON object content formatting and accented UPDATE dispatch. Original/approved-oracle logs remain private.

## API and SQL evidence

Approved seams are the existing API/frontend plus public SQL routines against an isolated real database. Mail/Pusher are external-boundary stand-ins; the internal application services/repositories are real.

- Pin replay initially broadcast the pre-trigger pin time; flush/refresh before building the event now returns persisted pin/update times and version.
- Attachment replay initially persisted an image but broadcast an empty attachment list. It now follows the existing NoteService managed-collection pattern. A subsequent red case showed a fractional event timestamp while the persisted trigger timestamp had second precision; flush/refresh fixes add/remove payload timing as well.
- Eight `PostgresqlSyncTests` cover pin payload parity; attachment ID/time parity; constraint failure rolling back only that item's note/labels while the following CREATE/label commits; old pre-migration cursor, stale-version response and DELETE tombstone; READ rejection/EDIT update and attachment add/remove; bulk owner filtering/oldest queue entry; whole-call rollback including queue consumption; bulk Unicode/JSON/CREATE/DELETE/null/empty/error semantics.
- The expanded full-suite run caught accented bulk action dispatch failing in the draft PL/pgSQL simple CASE. The port now uses searched CASE with the existing `mysql_unicode_eq` helper for each action. The regression passed after Flyway created the fresh `ticket08_final` database; no applied checksum repair or out-of-order setting was used.
- The HTTP stale-version response remains `success_count=0`, `failed_count=0`, with `STALE_VERSION` and the server note in `conflicts`. The frontend now retains that action rather than treating HTTP 200 as acknowledgement.

## Browser evidence

The unchanged application routes ran at localhost5173 against backend18088 with two isolated browser contexts and synthetic owner/EDIT accounts. Backend harnesses were temporary test-only code and were removed after use.

- While offline, the owner edited title/body through the editor, created/attached a label and selected an in-memory PNG. The existing note/label queues and attachment store retained them; the cursor was set through the existing frontend storage interface to `2024-12-31T23:59:59Z`. No store was reset.
- Reconnection persisted title/body, label, one image and version 8. The PNG upload/image responses were Cloudinary stand-ins scoped to `ticket08-fixture`; signing and metadata requests used the real local backend. No real asset upload/delete occurred.
- The second EDIT browser had subscribed through the real noteRealtime module. A captured backend NoteUpdated payload was delivered through an external pusher-js stand-in: its existing card changed title/body and displayed the image without reload. This verifies event generation and frontend consumption, not actual Pusher transport/authentication or production channel isolation.
- Red: queued IDs 3 (UPDATE) and 4 (invalid CREATE with a 256-character title) were sent together; PostgreSQL returned HTTP 200 `{success_count:1,failed_count:1,conflicts:[]}`, and both local IDs disappeared.
- Green after the approved fix: IDs 5 (UPDATE) and 6 (invalid CREATE) generated separate one-item HTTP requests. Only 5 was removed; 6 remained and the pending warning was visible.
- Stale UPDATE ID 7 returned `STALE_VERSION` with the existing server-note display; IDs 6/7 remained. A simulated request failure retained IDs 6/7/8. After reconnect, valid CREATE 8 succeeded and only 8 was removed; 6/7 remained. The simulated failure occurred before acknowledgement; ambiguous lost responses and exactly-once/idempotent CREATE delivery were not added or proved.

## Reproduction and remaining gates

Run backend tests with the repository's Java 21/bundled Maven, `JAVA_TOOL_OPTIONS=-Duser.timezone=UTC`, explicit isolated `JOTDOWN_TEST_URL/JOTDOWN_TEST_PASSWORD`, and matching `SPRING_DATASOURCE_URL/USERNAME/PASSWORD`. Target the whole suite or `-Dtest=PostgresqlSyncTests`. Run the existing frontend build against its installed dependencies. Private `ticket08-*` logs contain the red/green runs and runtime evidence; do not commit credentials or private fixture dumps.

After merging integration tip `9dc0aec`, the final full Maven run on `ticket08_final` passed 34 tests (8 sync), zero failures/errors/skips; Flyway and Hibernate validate passed. The frontend production build passed with existing chunk-size/dynamic-import warnings. Relevant source/diff review and `git diff --check` passed. The temporary backend/frontend processes and two browser contexts were stopped. No full-project lint or real remote service check was run.

Local sync validation does not complete AC14 on the target. Actual Pusher delivery/private-channel authentication with isolated test accounts, remote target acceptance and the imported-data rehearsal remain ticket10 gates. Retained conflicts require the existing editing/retry behavior; this ticket adds no conflict-resolution UI, label-queue redesign or delivery idempotency. Source inspection used scoped rg/source reads because GitNexus lists no JotDown index. No GitNexus impact result is claimed.
