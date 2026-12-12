# Offline image synchronization for a newly created note

The approved change adds `created` to the existing `POST /api/v1/sync/push` response. Existing request fields, response counts, conflicts, status codes, per-action transactions, and bulk-sync behavior remain unchanged. No endpoint, schema, dependency, or request field is added.

For a successfully committed CREATE with an existing nonblank `entity_id`, the response includes `{ "entity_id": "<submitted-local-id>", "server_id": 123 }` in `created`. Failed actions and conflicts produce no mapping. A missing local ID produces no mapping. Old clients can ignore the additive field.

The frontend must persist the new server ID on pending image records before removing the acknowledged CREATE from its queue. Image synchronization then runs with that server ID. An upload failure retains the pending image with the mapped ID so a reload can retry it. Existing server-note uploads follow the same upload path.

This change does not provide server-side request deduplication. A lost CREATE response can still cause a replayed CREATE to produce another note, as before. It never infers identity from titles or timestamps. The previously retained production image cannot be safely recovered automatically after its CREATE acknowledgement was already discarded; its original local-to-server identity must be handled separately using the preserved acceptance fixture evidence.

Regression seams are the real HTTP API with an isolated PostgreSQL database and the actual browser UI through offline/reconnect/reload. Only Cloudinary upload and image delivery are simulated in the browser regression; this does not prove real Cloudinary behavior or production acceptance.

Deploy the backend before the frontend: a CREATE acknowledgement without an exact local-ID mapping remains queued rather than losing the pending image's identity. As with a lost response, replaying that CREATE against an older backend can produce another note. Remapping an attachment already mapped to its server ID is harmless; failed or conflicting changes do not remove queue entries.

## Regression evidence

- API RED: `offlineCreateAcknowledgesItsLocalIdWithARetrievableServerNote` failed because `created` had zero entries instead of one. After the backend change, the real HTTP API test passed against the isolated `jotdown_offline_image_fixture_20261213` database.
- Browser RED: the actual offline/reconnect flow received a successful CREATE response and displayed the note, but the loaded remote-image assertion timed out. No attachment signature/upload request occurred because the pending attachment still referenced the local UUID.
- Browser GREEN: the same new-note flow received an exact UUID-to-server-ID mapping, saved the attachment through the real API, displayed the uploaded image, and retained it after reload without another upload or CREATE.
- Browser control: an existing server note accepted an image offline and retained the uploaded image after reconnect/reload.
- Upload failure: a simulated Cloudinary 503 leaves the mapped image available for a later reload and retry. The successful retry must yield one persisted image and one successful upload.

The initial browser setup timeout was caused by the isolated backend's allowed frontend origin, not the product bug; it is excluded from RED evidence. The fixture runtime uses `app.frontend-url=http://localhost:5177` and dummy Cloudinary settings with cloud name `offline-image-fixture`. Simulated uploaded URLs include the existing required `note-attachments` folder. The existing-note control reloads the online-created note before going offline so its server identity has settled.

Run the browser regression with the local frontend proxy pointed only at the isolated fixture backend. Set `PLAYWRIGHT_MODULE` to an already installed Playwright `index.mjs`, optionally set `JOTDOWN_UI_URL` (default `http://localhost:5177`), and run:

```text
node tools/offline-image-regression/browser.mjs new
node tools/offline-image-regression/browser.mjs upload-retry
node tools/offline-image-regression/browser.mjs existing
```

The test uses the existing isolated test account `sync1@example.invalid` by default; fixture credentials may be supplied through `JOTDOWN_FIXTURE_EMAIL` and `JOTDOWN_FIXTURE_PASSWORD`. It creates fixture notes only. API calls, IndexedDB, sync orchestration, and attachment saves are real; no application helper is mocked. Logs remain under the private evidence directory rather than committed with runtime data.

The targeted `PostgresqlSyncTests` suite passed all 10 tests with zero failures, errors, or skips. The frontend production build passed with existing bundle-size and mixed static/dynamic import warnings. The first full Maven run finished with 39 tests, one failure and ten errors: an unchanged cross-statement timestamp assertion in `PostgresqlNotesTests:190` failed, and accumulated Spring test contexts exhausted remote database connection slots before the sync context could start. The rerun uses only the test JVM option `-Dspring.test.context.cache.maxSize=1` to close unused contexts; no product configuration, connection limit, dependency, or paid plan is changed. That rerun completed all 39 tests: 38 passed, one failed, zero errors and zero skips. All 10 sync tests passed again. The sole failure remains the same timestamp assertion: it compares a preceding UPDATE's timestamp with a subsequent SELECT's statement timestamp, so this failure is kept distinct from the image-sync regressions; the test is unchanged in this patch. The full suite is reported as FAIL.

Production acceptance remains PARTIAL until the separately reviewed deployment and real-provider retest. The previous failed production fixture and all migration backups remain untouched.

The timestamp failure was independently reproduced on the untouched backend exported from baseline commit `fcd731592e0ffe1c22ad1846ccd40045b386b3ae`, running only `PostgresqlNotesTests#sqlNoteDefaultsAndUpdatesUseCurrentStatementInsideLongTransaction` against the same isolated database. That baseline run also failed at line 190 with one failure, zero errors, and zero skips. This confirms that the failure predates this fix; the patch does not change the timestamp test or database timestamp behavior.
