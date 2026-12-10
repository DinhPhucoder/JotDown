# Ticket06: PostgreSQL sharing

2026-12-10. Local synthetic fixtures only; no production writes, deployment, real email, or realtime delivery.

## Native SQL calls

V7 owns three business routines, the insert/update self-sharing guards, and note_shares automatic timestamp behavior. V1–V3 remain unchanged. Unsigned argument values outside the signed target domain remain an importer acceptance gate; negative native IDs fail explicitly.

V10 is an additive correction to the sharing routine's receiver-email argument boundary. PostgreSQL does not enforce varchar parameter typmods; assigning the email to a local varchar(255) restores the source22001 failure for overlong input before lookup. The isolated source rejected256 characters with1406/22001; the target regression initially returned the missing-email45000 instead. Applied V7 is unchanged, so its existing checksum remains reproducible.

| Source routine | PostgreSQL invocation | Preserved behavior |
| --- | --- | --- |
| sp_GetRecipientSharedNotes(receiver) | SELECT * FROM sp_GetRecipientSharedNotes(receiver::bigint) | Seven columns in source order: note_id,title,content,shared_by_name,shared_by_email,permission,shared_at; active share and note; sender metadata; newest first |
| sp_RevokeAllShares(note,owner) | CALL sp_RevokeAllShares(note::bigint,owner::bigint) | Requires active owned note; soft-deletes every active share, including shares from another sender; same ownership error |
| sp_ShareNoteWithValidation(note,sender,email,permission) | CALL sp_ShareNoteWithValidation(note::bigint,sender::bigint,email,permission::varchar) | Receiver lookup, active note, ownership, then unique triple restore or insert; same validation order/messages; restore keeps ID/created_at |

Permission is a native varchar input in place of MySQL's ENUM parameter. Lowercase READ/EDIT, numeric enum indices represented as strings '1'/'2', and trailing ASCII spaces canonicalize to READ/EDIT. Invalid non-NULL values fail before body validation; NULL reaches the existing NOT NULL constraint. Typed numeric callers cast the permission to varchar explicitly under the native calling convention. No MySQL wire-protocol compatibility is claimed.

The isolated MySQL8.4.13 database ticket06_oracle was built from canonical source metadata with DEFINER removed and synthetic fixtures only. Original recipient/revoke/guards ran unchanged. Original sharing lookup reproduced1267/HY000, the same unicode_ci-column/0900_ai_ci-parameter defect found in ticket03. To exercise the remaining source sharing behavior, only that comparison was explicitly collated in the isolated oracle. This corrected oracle is identified separately from the original source behavior; PostgreSQL uses the user's approved email-comparison exception and retains parameters/results. Native target tests cover case/accent/trailing-space lookup through mysql_unicode_eq without changing stored email bytes.

## Timestamp preservation

Source oracle confirmed a no-op update leaves updated_at unchanged, a changed permission stamps it, and explicit updated_at=updated_at suppresses automatic stamping even when permission changes. Timestamp/default generation uses statement time truncated to whole seconds in UTC, rather than transaction-start time.

Two scoped PostgreSQL triggers distinguish UPDATE OF updated_at from implicit updates. An explicit assignment records a transaction-local token containing trigger depth and row ID; the timestamp trigger consumes that row's token. Separate depth tokens preserve an outer explicit assignment across a nested write. Transaction-local settings roll back with failed statements. Trigger order is intentional: self-sharing guard, zz00 explicit marker, zz20 timestamp. No SQL-text parsing, new columns, or new tables are used. Explicitly supplied timestamps are preserved; actual changes to other columns stamp only when updated_at was omitted.

## Application correction

The existing native restore updated the database but left the managed NoteShare stale. A revoked EDIT share restored as READ returned EDIT in the HTTP response. The API regression failed on that exact response, then passed after refreshing the managed share immediately after the existing native restore. Other managed entities stay attached; endpoint/request/response shapes and existing statuses remain unchanged.

## Executed checks

Approved seams are existing HTTP API/frontend with a real isolated PostgreSQL18 database, and public SQL routines/table guards. No repository/service internals were mocked. MailService/PusherService were replaced only at the external notification boundary for sharing tests and the temporary browser harness.

- Sequential red/green slices: missing recipient routine; missing revoke routine; missing validated-share routine; missing self-share guards; missing automatic timestamp; stale restored permission response. Each failure was observed before its implementation.
- SQL checks: recipient seven-column shape and deleted filtering; ownership/revoke and caller rollback; restore identity/creation time/uniqueness and permission update rollback; email comparison exception; validation order; insert/update self-sharing atomic failures; timestamp no-op/change/explicit assignment, multirow updates, nested writes, and error rollback.
- Full Maven suite before integration:10 tests,0 failures/errors. After merging ticket05 integration tip and migrating a fresh ticket06 database:13 tests,0 failures/errors. A strengthened timestamp savepoint test also passed: an error after the explicit marker rolls back to a savepoint, then an implicit update on the same connection/transaction stamps correctly. GitNexus had no JotDown index; caller/impact inspection used the actual source and scoped rg searches.
- Existing UI at localhost5173 against backend18086: owner switched EDIT to READ, revoked share640001, restored sharing to the same recipient and observed READ. Recorded requests returned PUT200, DELETE200, POST201 and follow-up GET200. Logged out through the existing UI, logged in as the recipient, and saw the shared note with Quyền đọc. Full owner/READ/EDIT/outsider read/write/share authorization was exercised through HTTP API tests.
- Frontend sources were unchanged. A stalled npm ci in this worktree was stopped; browser verification used the existing installed ticket03 frontend, whose source matches this branch. No IndexedDB reset. Missing Pusher credentials caused expected realtime initialization errors; realtime acceptance remains ticket08.
- Temporary browser harness and processes were removed/stopped. Local fixtures and private oracle/log files remain for later authorized cleanup. Source metadata, source data, credentials and raw private references were not committed.

## Limits and remaining gates

This is the local sharing slice of AC08/AC09/AC11. It does not establish whole-dataset collation parity, importer reconciliation, all21 routines/four source triggers, actual email/realtime delivery, target acceptance, or cutover. Concurrent inserts can still fail the existing unique constraint, as in the source; no new locking/upsert policy was introduced. Ordering ties retain source unspecified order. Source SQLSTATE45000 business errors are retained; engine constraint/coercion diagnostics use native PostgreSQL errors.

Reproduce with Java21/bundled Maven and explicit isolated JOTDOWN_TEST_URL/JOTDOWN_TEST_PASSWORD plus SPRING_DATASOURCE_URL/USERNAME/PASSWORD for the existing context test. Run the suite against a fresh isolated database when integrating earlier-numbered ticket migrations.
