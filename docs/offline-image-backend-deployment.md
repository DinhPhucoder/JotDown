# Offline image fix: production backend deployment

## Deployed revision

The dedicated remote branch `codex/postgresql-migration` was fast-forwarded from
`aa02dba435012f8382e8081920c54e18a829ceb9` to
`2a640f683c4eba6915b59d66535b3d1118a9b0ea`; `git ls-remote` confirmed the exact
remote revision. No main/master merge was performed.

Render service `srv-d7s9bau7r5hc739qjmhg` was manually deployed at that exact
commit. Deployment `dep-dceqll7f3r2c73di3cp0` reports **Live** with a duration of
3m 43s. The dashboard records the start at 2026-12-13 03:13:08 GMT+7 and the
service-live log at 03:16:51. Spring startup completed in 170.799 seconds. A page
refresh was needed because the original live-tail observation stopped updating
despite its duration counter continuing to advance.

The existing Free instance, dedicated branch, PostgreSQL database, runtime
environment, CA provisioning and disabled auto-deploy setting were retained.
This deployment required no schema or environment change. The visible Flyway
warning about PostgreSQL 18.7 exceeding the library's tested PostgreSQL 17 range
did not prevent startup.

## Executed production checks

Before deployment, `/up` returned HTTP 200 `OK`. After the exact candidate was
confirmed Live:

| Check | Observed outcome |
| --- | --- |
| `GET /up` | HTTP 200, `OK` |
| `GET /api/ping` | HTTP 200, `status: ok`, `db: connected` |
| Existing controlled demo login | HTTP 200 and token received; credentials/token were excluded from the receipt |
| Authenticated notes read | HTTP 200; existing note contents were excluded from the receipt |
| Controlled sync CREATE | HTTP 200, `success_count: 1`, `failed_count: 0`, `conflicts: []` |
| Additive CREATE mapping | One `created` entry returned the exact submitted local UUID and numeric server ID `62` |
| Exact note GET after acknowledgement | HTTP 200; returned ID and task-fixture title matched the acknowledged CREATE |

The CREATE fixture is note `62`, titled
`PG-ACK-OFFLINE-FIX-2026-12-12T20-20-30-089Z`. It was handed to the frontend
production UI run for precise cleanup; cleanup was still pending when this
backend receipt was written. The earlier failed fixture `61` and its pending
attachment evidence remain preserved. No existing user note was edited.

The sanitized private receipt is
`C:\Users\Phu\JotDown-private\cutover-20261213\offline-image-backend-deploy-receipt.json`.

## Limits

These results establish the production backend's additive acknowledgement and
database connectivity. Frontend deployment and offline-image UI acceptance are
reported separately. No full Maven suite, frontend build or lint was rerun for
this evidence-only commit. Both migration backup copies remain retained until
explicit AC19 acceptance; no backup cleanup or database restore was performed.
