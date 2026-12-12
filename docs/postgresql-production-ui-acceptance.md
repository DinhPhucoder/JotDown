# Production UI acceptance after PostgreSQL cutover

Observed 2026-12-13 (Asia/Saigon), from 2026-12-12 19:16 UTC. **PARTIAL: one reproducible offline-image failure and one second-user authentication blocker.** AC19 remains pending explicit user acceptance; AC20 backup cleanup has not started.

The tested application was [www.jotdown.space](https://www.jotdown.space), using the production Render API recorded in [the cutover evidence](postgresql-cutover-evidence.md). That record identifies production frontend deployment `dpl_FyBq3Wyr7BJ6mRK9THxsoqes4Jqt` and reviewed source `aa02dba435012f8382e8081920c54e18a829ceb9`. This session tested the served application and did not redeploy it.

## Executed UI checks

Playwright ran an existing installed headless Chromium with two fresh isolated browser contexts. The Playwright MCP profile was busy, so its user-owned profile was not killed or reused. Login, note editing, labels, upload, lock/unlock and cleanup were performed through actual application controls. Browser network responses and real Pusher websocket frames supplied transport evidence. No production behavior was mocked. No existing user's browser storage was accessed or reset.

| Flow | Result | Observed evidence |
| --- | --- | --- |
| Transferred demo account 1 UI login | PASS | Submitted the existing README credentials through the login form; reached `/notes`. Login, authenticated user, notes and sync reads returned 200. |
| Transferred demo account 2 UI login | BLOCKED | Login POST returned 401 with the application's invalid-email-or-password message; one bounded retry had the same result. No password reset, account creation or credential change was attempted. |
| Note create, edit and reload | PASS | A uniquely named task note returned POST 201 and PUT 200; edited title and content remained after reload. |
| Pin and unpin | PASS | Hover exposed the actual pin control. Each state was acknowledged and independently confirmed after reload. |
| Labels create, attach, rename and filter | PASS | Create 201, attach 200 and rename 200; renamed label survived reload, and selecting it showed the task note. |
| Real online image upload | PASS | Uploaded a generated 68-byte PNG through the file input. Signature 200 and attachment creation 201; Cloudinary image decoded visibly and remained after reload. |
| Protected blur and unlock | PASS | Acknowledged lock save 200, reload showed `blur(4px)` and the password challenge. Correct-password verification returned 200 and opened the editor. Removing the task lock returned 200. |
| Actual Pusher transport and live update | PASS, bounded | Private-channel auth returned 200; websocket host `ws-ap1.pusher.com` delivered subscription acknowledgements and `NoteUpdated` frames. A changed task title appeared in the second isolated context without reloading it. Both contexts used demo account 1 because account 2 was unavailable; this does not establish two-user sharing permissions. |
| New offline note and label | PASS | Context network disabled and `navigator.onLine=false`. Created a note, label, image and then edited the note offline. Note and label queues each retained one entry before reconnect. Reconnect produced label creation 201 and sync push/pull 200; queues drained and the edited text plus label remained after reload. |
| Image on a new offline note | FAIL | Reconnect persisted the new note but its image disappeared from the card/editor. The original 68-byte attachment remained in IndexedDB under the local UUID instead of the new server note ID. No upload-signature request for that image occurred. Reload did not recover it. |
| Offline edit and image on an existing server note | PASS | Separately edited the already persisted task note and added a PNG with network disabled. Reconnect produced signature 200, attachment creation 201 and sync push 200. The changed text and both uploaded images survived reload; only the failed new-note attachment remained queued. |
| Exact task image, note and label cleanup | PASS, bounded | Both uploaded attachments were removed through their own image controls, each DELETE 200. Task note 60 and label 38 were removed through confirmation/UI controls, each DELETE 200. Reload confirmed their absence. The failed fixture below was intentionally retained. |
| Two-user READ/EDIT/revoke sharing | BLOCKED | A valid second controlled user's login is required. No share invitation was sent, so notification delivery and cross-user permission enforcement were not exercised. |
| Deliberate conflict and failed-request retry acceptance | NOT RUN | Incidental stale-version PUTs returned 409 during closely spaced saves, but no controlled conflict-resolution or failed-request queue acceptance case was executed. These responses are not counted as a conflict acceptance pass. |

No uncaught page errors were recorded in the recovered test browser. This does not establish that the application has no console warnings or unrelated defects.

## Reproducible offline-image failure

1. Log into a fresh context as the working existing demo user, and disable that context's network.
2. Create a new note, add a small image through its file input, and close the editor. The image preview is present offline. This run also created and attached a unique label and edited the note before reconnecting.
3. Restore the network. Note and label synchronization returns success, but the image disappears and no signature/upload request is made for it.
4. Reload online. The note's edited content and label remain; the attachment is absent from the editor and the original attachment queue record remains.

Direct source inspection provides a bounded explanation: `NotesPage.jsx` calls `syncOfflineAttachments()` before processing queued note CREATE actions. That function skips attachments whose `note_id` is not server backed. The retained record still referenced the original UUID after CREATE succeeded; no remapping was observed. Product code was not changed, and no graph-based impact analysis or fix validation is claimed.

## Fixture inventory and preservation

All fixture names start with `PG-UI-2026-12-12T19-16-50-690Z`.

- Removed: note `60`, label `38`, and the two actual uploaded attachments belonging to that note. Only task-created resources were touched.
- Retained failed case: note `61` (`... offline-note`), label `39` (`... offline-label`), and one original pending attachment record `local-3e787906-c5bf-4db8-b0ce-efe5433ee832`.
- Its original local note key is `5c9b6c49-1777-4013-abb1-48d3de2c2446`; the file is the task's 68-byte PNG. Final queue counts were one attachment, zero note-sync entries and zero label-sync entries.
- Private evidence directory: `C:\Users\Phu\JotDown-private\production-ui-acceptance-PG-UI-2026-12-12T19-16-50-690Z`. It contains the exact pending attachment metadata and base64 file bytes, sanitized request/frame receipt, and screenshots restricted to the task note editor. No credentials, tokens or existing user-note content were included in those receipts.

The failing context and its pending queue were left open at handoff; headless context lifetime depends on the automation runtime. The private attachment export provides durable task-data evidence without relying on that lifetime. No global cache reset or queue deletion occurred. The retained failed fixture has not been cleaned up because its evidence and pending image must remain available for a separately authorized decision.

## Scope and remaining limits

Only this evidence document changed. No product code, dependency, database schema, migration, deployment setting, source MySQL data, backup or main/master branch was changed. No email was intentionally sent. All migration backups and restore resources remain retained.

Executed checks were the production browser flows and bounded observations listed above. Full Maven/Vitest suites, lint and builds were not rerun for this documentation-only change. The relevant diff and whitespace were reviewed before commit. Overall production UI acceptance remains PARTIAL; neither AC19 acceptance nor complete sharing/offline-image acceptance can be claimed.
