# Ticket07: PostgreSQL attachment metadata

2026-12-10. Local synthetic fixtures on PostgreSQL 18.6 only. No production writes, deployment, image backup, or real Cloudinary asset deletion.

## Preserved persistence behavior

Existing NoteAttachment/AttachmentResponse already map file_size as Java Long and JDBC BIGINT. The PostgreSQL schema retains the source unsigned-int domain 0–4294967295 with a CHECK and both IMAGE/FILE kinds. The application continues to create IMAGE only; this ticket adds no FILE upload feature or API field.

V8 preserves the source note_attachments timestamp defaults and ON UPDATE behavior: statement time truncated to UTC seconds; no-op updates retain updated_at; actual changes stamp it unless updated_at was explicitly assigned, including updated_at=updated_at. It follows V7's scoped UPDATE OF marker pattern, with depth/row tokens consumed by the timestamp trigger. Multirow, nested updates and savepoint rollback are covered. Earlier migrations and ticket04 cleanup remain unchanged.

V8 also preserves the source enum input boundary for case/accent/trailing-space names and string indices '1'/'2', storing canonical IMAGE/FILE. NULL and invalid values still fail table constraints. Native numeric SQL callers cast to varchar under the PostgreSQL calling convention. The existing mysql_unicode_eq comparison is reused; there is no stored metadata normalization beyond the source enum coercion.

An isolated MySQL 8.4.13 ticket07_oracle database used a synthetic attachment table from canonical source column metadata. Independent oracle results confirmed FILE at 4294967295, implicit-change/no-op/explicit-assignment timestamps, ímage followed by a trailing space→IMAGE, index 2→FILE and '1 '→IMAGE. The restored snapshot database and live MySQL were not modified.

## API and browser evidence

Approved seams: existing HTTP API/frontend with a real isolated PostgreSQL database, and public SQL table constraints/triggers. Internal services/repositories are real. Mail/Pusher stand-ins are only external notification boundaries. CloudinaryService uses explicit fixture configuration; it signs locally and makes no external request for metadata operations.

- Sequential red/green: an implicit metadata update initially retained the old timestamp; V8 corrected it. A source-valid accented enum input initially failed the CHECK; V8 canonicalization corrected it. Flyway requires a fresh isolated database when adding reserved V8 below already-applied V10; no checksum repair or out-of-order configuration was used.
- Metadata regression checks retain ID/note ID, original Cloudinary URL, FILE kind, 4294967295-byte size, Unicode original name, MIME type, nullable fields, created_at/updated_at and deleted_at. Negative/overflow file_size fails. Soft-deleted metadata remains stored and is excluded from note responses.
- Existing HTTP routes retain owner/EDIT signature, add and delete permissions. READ/outsider cannot add/delete or use a note-specific signature; outsider cannot read the note. Added metadata is retrieved through GET before removal; delete remains a metadata soft-delete.
- Protected note GET returns the e_blur:2000 URL for owner/READ/EDIT. Wrong password fails; correct verification returns the original URL; outsider verification fails.
- Existing frontend at localhost5173 against backend18087: owner uploaded an in-memory PNG through the current file input, obtaining signature 200 and metadata POST 201. Cloudinary upload and image responses were Playwright route stand-ins scoped to ticket07-fixture. Reload still displayed the new image; UI remove returned DELETE 200, and the persisted row was soft-deleted. No real upload/delete occurred.
- After fixture protection, the card image used e_blur:2000. Password verification 200 opened the original URL. Logging out and logging in as the READ recipient retained protected access; after password verification the image opened and no add/delete image controls were present. No IndexedDB reset was performed.
- Browser console errors were missing-Pusher-key initialization/subscription errors. Actual realtime delivery remains ticket08. Frontend source was unchanged; the installed ticket03 frontend was used. Browser routes/page and backend/frontend processes were stopped, and the temporary browser harness source was removed.
- After merging the integration tip, full Maven suite passed: 26 tests, 0 failures/errors, including 6 attachment tests. Flyway schema and all Hibernate entities validated. Source/diff review and git diff --check passed. GitNexus has no JotDown index, so relationship/impact inspection used scoped actual source and rg.

## Reproduction and limits

Use Java 21/bundled Maven with JAVA_TOOL_OPTIONS=-Duser.timezone=UTC and explicitly isolated JOTDOWN_TEST_URL/JOTDOWN_TEST_PASSWORD plus SPRING_DATASOURCE_URL/USERNAME/PASSWORD. Application main and Docker startup already select UTC; SpringBootTest does not invoke main. An initial non-UTC test JVM shifted LocalDateTime reads by seven hours; running with the approved UTC convention preserved the exact literals without application changes.

This verifies the local attachment slice of AC06/AC07/AC13. Full imported-data reconciliation, signed-bigint ID range gates, whole-dataset collation parity, actual Cloudinary availability, target acceptance and cutover remain outside this ticket. URL masking preserves the existing public-asset behavior; it does not add asset authorization or change response precision. Fixture databases/private logs remain for later authorized cleanup. No credentials, private source rows or raw backup content were committed.
