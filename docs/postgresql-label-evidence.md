# Ticket05: labels and personal classification

2026-12-10, isolated local rehearsal only. No production deployment or live MySQL writes.

## Changes and retained behavior

LabelRepository uses the existing `mysql_unicode_eq` comparison for duplicate-name checks and name lookup, preserving source utf8mb4_unicode_ci PAD SPACE comparisons without normalizing stored names. No unique constraint was added: source labels have none. Existing Java behavior remains: create/update trim input; a case-only rename is a no-op because of `equalsIgnoreCase`; an accent-only rename can fail the duplicate check against the current row. Concurrent duplicate-creation behavior is unchanged.

V6 ports `sp_Organize_FilterByLabel` as a native SQL function: `SELECT * FROM sp_Organize_FilterByLabel(user_id, label_id)`. It returns the complete notes row shape, ordered by pinned descending then updated_at descending. The original joins on note_id and filters note owner, active status and label_id only. It deliberately retains duplicate results from pivot rows differing by user_id and does not introduce a pivot-user/label-owner predicate. This legacy SQL behavior differs from the existing API's personal label authorization; it was preserved, not exposed as a new endpoint.

## Source oracle

Fresh synthetic `ticket05_oracle` in the restored MySQL8.4.13 container on loopback46215 uses canonical users/notes/labels/note_labels DDL and the original filter body. Original restored data was not changed. Column metadata confirms utf8mb4_unicode_ci. Literal comparison probes returned one match for Café with a trailing space versus CAFE, Straße versus STRASSE, and composed é versus decomposed e+accent. The decomposed expression required explicit column collation because CONVERT without COLLATE produced MySQL1267; this expression-only artifact is not a claim of an application failure or an additional approved correction. Corresponding PostgreSQL helper probes returned true for all three pairs. No stored value was rewritten.

The original filter returned the active owner's note twice with two different pivot users, excluded a deleted note, returned a different owner's note when called with that owner and the first owner's label, and returned no rows for NULL owner. PostgreSQL public-routine tests use those independent expected outcomes. Exhaustive ICU/UCA parity is outside this bounded matrix.

## Executed checks

Approved seams are existing HTTP API through MockMvc with real PostgreSQL and public SQL routines. No internal collaborators are mocked.

- API red: creating CAFE after Café returned201 instead of source-compatible422. Green after repository comparison change: duplicate rejection, cross-user same-name allowance, case-only rename no-op, list isolation and unauthorized rename403.
- SQL red: filter function absent. Green after V6: duplicate pivots, owner/deleted filters, foreign-owned label behavior and NULL owner.
- Three label tests passed, zero failures/errors: the above plus attach/detach, foreign note403, foreign label deletion403 and label deletion cascade observed by subsequent note GET. Fixture setup uses reserved example.invalid emails; SQL is used for fixture setup and the agreed public routine seam.
- Full Maven suite on fresh PostgreSQL18.6 database ticket05_fresh passed seven tests, zero failures/errors. Flyway applied V1/V2/V3/V6 from empty schema and Hibernate validated the mappings; V4/V5 remain reserved for ticket04. Java21 and the existing managed dependencies were used.
- Existing unchanged frontend with installed lockfile dependencies ran against backend18085 and isolated database ticket05. Playwright context ticket05: login, create label201, attach to note200, reload preserved the label, and selecting its filter showed the labelled note while excluding an unlabelled control. Network hydration200. No IndexedDB reset. Backend/frontend processes stopped and browser tab closed afterward.
- Frontend runs at localhost5173 to match existing HMR/CORS configuration. Initial port5175 caused HMR retries; initial127.0.0.1 origin returned403. Neither required product changes. Final console errors were missing synthetic Pusher credentials, so realtime is not validated. Chrome DevTools exposed a separate blank browser, not this Playwright context.
- GitNexus has no JotDown index; source and direct callers were inspected with rg. No graph impact result is claimed.

## Remaining gates

Only this local label slice is verified. UI rename/delete and two-account shared-note browser interactions were not run; API checks cover ownership and cascade, and other tickets cover sharing. Full source snapshot reconciliation, exhaustive collation cases, direct target validation and production acceptance remain pending. Preserved isolated resources: ticket05 and ticket05_fresh PostgreSQL databases and ticket05_oracle MySQL database, for authorized final cleanup. No dependency, frontend, API contract, schema V1-V3 or production configuration changes belong to this ticket.
