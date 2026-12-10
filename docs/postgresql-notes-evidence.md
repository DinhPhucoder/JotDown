# Ticket04: notes PostgreSQL evidence

2026-12-10. Isolated local rehearsal; no live source writes, target deployment or cutover.

## Implementation

V4 ports the note BEFORE UPDATE trigger: ordinary-space-only password check with original45000/message, clearing unprotected passwords, pin timestamps, statement-time updated_at, and collation-aware version override when title/content compare unequal. A supplied version still survives when title/content compare equal, as in the source. No INSERT protection rule was added.

V5 ports the physical AFTER DELETE cleanup and all eleven assigned routines. FKs still physically cascade shares, attachments and pivots; the original cleanup therefore finds no children after physical cascade. Soft delete changes only the note and leaves children physically present and active. V5 also supplies MySQL-style statement-time whole-second defaults for notes; original V1–V3 are unchanged.

Existing Java note updates still increment the version before persistence. Trigger ownership and override rules are preserved. Create/update now flush and refresh before constructing the response or publishing an update, so generated timestamps/version/password/pin state match a subsequent GET. Endpoints, request/response formats and authorization checks are unchanged.

The native calls are:

| Object | Native interface |
| --- | --- |
| fn_IsNoteProtected | SELECT fn_IsNoteProtected(note_id), numeric smallint0/1 |
| sp_ManageNotes_Init | SELECT * FROM sp_ManageNotes_Init(user_id), one `note_id` column |
| sp_ManageNotes_GetHome | SELECT * FROM sp_ManageNotes_GetHome(user_id), all notes columns |
| sp_Organize_Search | SELECT * FROM sp_Organize_Search(user_id,keyword), all notes columns |
| AutoSave/Delete/ChangeNotePassword/RemoveNotePassword/SetNotePassword/TogglePin/UpdateNoteColor | CALL original_name(original parameters) |

Home explicitly uses NULLS LAST for descending pinned_at, retaining MySQL ordering. Search has the narrowly approved comparison correction recorded in [the spec addendum](postgresql-search-collation-addendum.md). All eleven routines reject negative IDs with22003, preserving source unsigned parameter bounds within the supported signed-bigint range. Routine varchar/text size limits remain enforced at the call boundary; no color-format validation or password hashing was introduced into SQL routines.

## Source oracle

A separate `ticket04_oracle` synthetic database was built inside the restored MySQL8.4.13 rehearsal container using the inspected canonical DDL and original routine/trigger definitions with DEFINER removed. Only synthetic fixtures were written. Default client charset was explicitly utf8mb4 for Unicode probes. The original restored `jotdown` and the live source were not changed.

Observed source behavior: repeated same-value AutoSave preserves version; case/accent/PAD SPACE and composed/decomposed equivalents preserve version while stored bytes change; content nonempty→NULL increments and NULL→empty does not; supplied version999 survives an equivalent edit. Pin and password operations preserve version. Ordinary spaces fail locking, while tab/newline/NBSP are accepted. Unprotected password assignment is erased. Deleted protected notes still return1 from the protection function. Soft delete preserves active children, physical delete cascades, and rollback restores them. NOW follows the statement inside a long transaction. Explicit fractional timestamps .499999/.500000 round to second0/1, while default NOW without fractional precision uses the current whole second.

## Executed checks

Approved seams: existing HTTP API through real PostgreSQL and native public SQL routines/triggers. No internal service/repository mocks.

- Red: UPDATE title plus supplied version999 persisted999 instead of source8. V4 made the trigger matrix pass.
- Red: HTTP update response had the old timestamp while GET had the trigger timestamp. Flush/refresh made full response equality pass; create is also checked against GET.
- Red: note lifecycle failed because native Init was absent. V5 made the routine lifecycle and physical cascade/rollback checks pass.
- Red: Search was absent. The approved collation port passed owner/deleted filtering, case/accent, `%`/`_`, empty/NULL keywords, length and independent Home/Search ordering checks.
- Red: an INSERT in a long transaction used the transaction-time default. V5 statement-time defaults made the time check pass.
- Red: a negative ID returned the missing-note default instead of failing. The source oracle confirmed1264/22003; native22003 guards and the regression cover all eleven entry points.
- Existing API CRUD, ownership403, password masking/wrong-password403/verification200, pin/unpin, unlock, stale409 and deleted404 passed against the isolated database. Responses matched read-back values.

The final Java21/Maven suite after merging tickets05/06 passed20 tests, zero failures/errors: seven notes, three login, three label, six sharing and one application context. PostgreSQL18.6 applied the finalized V1–V7 from an empty synthetic database and Hibernate validated all entities. The expanded physical-delete test explicitly covers shares, attachments and label pivots plus rollback.

Playwright used the unchanged frontend on localhost5173 and isolated backend18084/database `ticket04_final`, in a separate browser context. UI create201 and edit200 survived reload; locking persisted and masked content after reload; wrong password returned403 and the correct password reopened the original content. Unlocking restored content. Hover pin returned200/version6 with pinned_at; reloading retained the pin; unpin returned200/version7/pinned_at NULL. UI delete returned200 and reloading showed no note card. No IndexedDB or queue was reset. Console errors were the absent synthetic Pusher key and the intentionally wrong password403. Browser and local services were closed after verification.

## Remaining gates

Production target rights/collation and complete source snapshot value reconciliation remain later-ticket gates. The test matrix is bounded; it is not proof that ICU matches every MySQL UCA comparison. No realtime provider credentials were configured; ticket08 owns realtime delivery. GitNexus listed no JotDown index, so callers were checked in the scoped source instead.

Preserved synthetic resources for the authorized final cleanup inventory: PostgreSQL `ticket04` (intermediate migration rehearsal), PostgreSQL `ticket04_final` (final schema and tests), MySQL `ticket04_oracle`. Private oracle scripts and logs remain outside Git. No backup/volume was deleted.
