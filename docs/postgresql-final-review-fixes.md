# Final review fixes: SQL argument boundaries

## Spec disposition

Both final spec-review P2 findings are addressed by additive Flyway migration V11. V1–V10 remain unchanged. The approved email comparison correction, routine signatures/results and label query filters/order are retained. No API, schema-column, dependency or unrelated service change is included.

| Finding | Disposition |
| --- | --- |
| Email functions ignore their declared varchar(255) argument bound; password change can skip the bound when the user is missing | Assign each argument to a local varchar(255) before lookup/update, retaining source character-length and trailing-space behavior |
| FilterByLabel accepts negative unsigned source arguments | Reject either negative ID with SQLSTATE 22003 before running the existing query |

The standards review found no hard violation. Its low-priority save/flush/refresh duplication heuristic requires no change and is left outside these fixes.

## Independent source oracle

Canonical routines were recreated with strict SQL mode in the new synthetic `finalfix_oracle` database inside the isolated restored MySQL 8.4.13 container. The restored `jotdown` database and live MySQL were not modified. The two canonical email functions reproduced the already-approved collation error 1267 on otherwise valid input; a separate oracle step applied only the approved comparison collation correction to establish successful lookup expectations.

| Input | MySQL result retained by V11 |
| --- | --- |
| Email: 255 characters, including supplementary Unicode characters; missing address | Numeric 0 |
| Email: 256 non-space characters | Reject with 22001 before lookup |
| Email: SQL NULL | Numeric 0 after approved comparison correction |
| Email/password: 255 characters followed only by a space | Accept and truncate the excess space to the declared bound |
| Password: 255 characters; missing user | No-op |
| Password: 256 non-space characters; missing or NULL user | Reject with 22001 |
| Password: NULL user and NULL password | No-op |
| Filter: either ID negative, including NULL in the other position | Reject with 22003 |
| Filter: NULL ID, zero IDs, or missing maximum signed bigint IDs | Empty result |

Unsigned overflow was also checked: MySQL accepts IDs through 18446744073709551615 and rejects 18446744073709551616 with 22003. The agreed PostgreSQL/Java Long mapping uses signed bigint; these changes preserve that existing signature and verify rejection of explicitly cast values above 9223372036854775807, rather than expanding the accepted ID domain. No source snapshot value beyond the agreed Java Long range is implied to be supported.

## Verification

Java 21 (IntelliJ JBR), bundled Maven and UTC JVM/session configuration were used against owned local PostgreSQL 18.6 databases. External mail and Pusher credentials were absent.

- Email regression failed at V10 because 256 characters did not raise; it passed after the V11 assignments, including Unicode, NULL and trailing-space cases.
- Label regression failed before the V11 guard because negative arguments returned empty rows.
- Password behavior depends on PostgreSQL plan selection before the fix: a custom plan may reject the overlong value during planning, while a generic plan skips the assignment for a missing row. The regression uses one connection with `force_generic_plan`, resets that setting in `finally`, and failed at V10 because no exception was raised.
- Complete V1–V11 migration on fresh `finalfix_green`, Hibernate validation and targeted login/label suite passed: nine tests, zero failures/errors/skips (19.442 seconds). Full backend Maven suite then passed: 37 tests, zero failures/errors/skips (33.868 seconds).
- Final scoped diff and `git diff --check` passed. No new browser, remote target, production or cutover check was run for these SQL-only fixes. Flyway retains its existing warning that PostgreSQL 18 is newer than its vendor-tested PostgreSQL 17; actual migrations and tests passed without upgrading dependencies.

Local fixtures are preserved: `finalfix_oracle` on isolated MySQL; `finalfix`, `finalfix_password_red`, and `finalfix_green` on the existing PostgreSQL probe. The first PostgreSQL database contains the intermediate users-only V11 used for the first green cycle; final verification uses `finalfix_green` with the complete V11. No repair/reset of existing migration histories or shared fixtures was performed.

GitNexus currently has no JotDown index. Direct SQL source and Java caller searches were used; graph-based impact remains unavailable. Review scope is the four public SQL routine boundaries, not target/cutover or full migration acceptance.
