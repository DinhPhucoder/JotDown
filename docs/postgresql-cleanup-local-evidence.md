# Migration cleanup evidence

Observed 2026-12-13 (Asia/Saigon). The user explicitly authorized cleanup of this migration's backups, temporary/rehearsal resources and retained failed fixture. This later authorization permits cleanup while preserving the earlier acceptance limitations; it does not turn partial or unexecuted acceptance checks into passes.

## User authorization and acceptance limits

The latest user instruction explicitly requested deleting the migration backups/temporary resources, merging the migration into `master`, and making `master` the primary deployment branch. This later instruction supersedes the earlier wait-for-AC19 cleanup hold and authorizes those actions with the already reported limitations. It does not establish that every acceptance check passed: the full suite previously reported 38/39 with an unrelated timestamp failure, the targeted sync checks passed 10/10, UI checks passed 3/3, and real-provider production offline images passed for new and existing notes. The second-account sharing acceptance remained blocked; the earlier cleanup-card timeout remains recorded.

## Completed

- A fresh TLS-verified Aiven inventory identified exactly three task-created rehearsal databases: `jotdown_ticket10_snapshot_20261211`, `jotdown_ticket10_fixture_20261211` and `jotdown_offline_image_fixture_20261213`. These exact databases were dropped. A second inventory contained only the provider/system databases and `jotdown_production_20261213`; production was preserved.
- The existing Docker Desktop normal launcher recovered the daemon. Five stopped task containers were inspected and removed: `jotdown-migration-mysql-final-20261213`, `jotdown-ticket09-merge-pg`, `jotdown-ticket09-merge-mysql`, `jotdown-migration-mysql-rehearsal` and `jotdown-migration-postgresql-probe`.
- Only their five mounted volumes were removed after checking that no unrelated container referenced them: the two named MySQL migration data volumes, and anonymous volumes `ca14c89c76d537b629adb39dfc5a6b21f08469278cc089436b3cb31ebb006c60`, `bb792d762cba3d6ee9e08d26889a3edf111c22ac4acd22d70de1ae400792cdc1` and `26bedd31d24e32b065e0a84fc5c69b6a68fa5d935c9a907dddb6e13975310288`. Subsequent name inventories showed no remaining JotDown migration containers or named volumes. Shared images and unrelated DACNTT resources were retained; no prune/reset ran.
- The production business API authenticated with the existing private demo harness credentials. Before deletion, note `61` matched the exact retained fixture title and label `39` matched the fixture prefix `PG-UI-2026-12-12T19-16-50-690Z`. Both existing DELETE endpoints returned HTTP 200. Fresh business lists contained neither ID. This is the application's existing soft-delete behavior for notes, not a physical database purge. No direct production SQL deletion or Cloudinary deletion was performed.
- Google Drive cleanup completed for both migration backup copies. The rehearsal snapshot/manifest and empty folder were permanently deleted through the connector, with a fresh folder metadata read returning 404. The final snapshot/manifest/probe and empty folder were permanently deleted through an exact four-item native Chrome selection; the UI confirmed four permanently deleted items. Refreshed Trash contained none of those targets and retained 15 unrelated rows; the final folder URL returned 404. No unrelated Drive item or provider backup was deleted. The private sanitized receipt is `C:\Users\Phu\JotDown-private\cleanup-drive-receipt.md`.
- No listener was found on the task fixture ports `18097` or `5177`; no process kill was necessary. The original failed fixture used an isolated headless context, and no persistent task browser profile was found in the private artifact directories. User browser IndexedDB and unrelated pending offline changes were not cleared.

## Local files: manual cleanup completed

Automatic approval review initially rejected both automated deletion alternatives with `blocked by policy`. The user subsequently executed the prepared fixed script successfully. The receipt observed at `2026-12-12T20:51:52.0777754Z` records 871 files deleted and 199 empty directories removed, with zero files/directories remaining. An independent read of every exact inventory path confirmed zero remaining targets. All four preservation flags are true: production URI, CA, production properties and deployment smoke helper. The inventories contain 134 top-level targets, including the local rehearsal/final snapshots, old source staging clones and ZIPs, raw migration logs, rehearsal credential copies, failed-fixture exports/screenshots, and exact Downloads snapshot/manifest/probe copies.

Private operator artifacts, outside Git:

- `C:\Users\Phu\JotDown-private\cleanup-local-targets.txt`
- `C:\Users\Phu\JotDown-private\cleanup-local-files-inventory.txt`
- `C:\Users\Phu\JotDown-private\cleanup-local-dirs-inventory.txt`
- `C:\Users\Phu\JotDown-private\cleanup-local-files-verified.json`
- `C:\Users\Phu\JotDown-private\cleanup-local-approved.ps1`

The user executed the prepared manual script; the sanitized receipt is `C:\Users\Phu\JotDown-private\cleanup-local-manual-after-receipt.json`. It checks exact counts, canonical path boundaries, protected paths, ancestor reparse points, file lengths and SHA-256 hashes before the first deletion. It removes only inventoried files and empty directories and writes a sanitized count-only after-receipt. Parsing the PowerShell script reported zero syntax errors.

Current production PostgreSQL URI, CA and transfer properties, the source MySQL connection file and the deployment login smoke helper are excluded from the delete inventory. Source/schema references and sanitized evidence are retained. Source MySQL and provider backups were not modified. Google Drive cleanup is verified above. Merge into `master` and production deployment are authorized and pending execution.

## Verification scope

Read-only before/after resource inventories, exact business API responses and refreshed lists were checked. No application source changed; no test, lint or build was run. The inventoried migration cleanup is **COMPLETE**, including local and Drive copies. This does not change the acceptance limitations above. The `master` release has not yet started.
