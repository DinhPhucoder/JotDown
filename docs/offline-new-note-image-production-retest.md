# Offline new-note image production retest

Release source: `2a640f683c4eba6915b59d66535b3d1118a9b0ea` on the dedicated migration branch. Main/master is untouched.

## Deployment

The coordinator confirmed Render deployment `dep-dceqll7f3r2c73di3cp0` LIVE at the exact release, `/up` and `/api/ping` 200 with the database connected, and a successful CREATE acknowledgement before authorizing the frontend deployment.

A new forced Vercel production deployment completed READY: `dpl_4F9tgGcUFeFSHLJa8YuaxcAgtvmQ`, [immutable deployment](https://jot-down-bn9rm664a-maildungdecode-4955s-projects.vercel.app), serving [www.jotdown.space](https://www.jotdown.space). No old preview was promoted. Vercel API metadata confirms `releaseCommit` equals the exact release and source `cli`; the existing project ID and production aliases match.

- Existing authenticated official Vercel CLI 69.1.0 and intended account/project confirmed.
- Fresh immutable Git archive SHA256: `4f5e55b0cdf34e5cd2b6263e4005be42c2ee1fa4e922f666624ecea7fc95a20a`. All 252 tracked files match the archive bytes; 86 frontend files.
- Existing project settings remain frontend root, Vite, `dist`, Node 24. Production API origin, debug false and Pusher key/cluster parity confirmed privately.
- Dry upload: 247 files, all archive-tracked. Private environment files and `.vercel` are excluded.
- Public root returned 200. New served JavaScript `/assets/index-DHHx-acI.js`, 1,171,743 bytes, SHA256 `0301ab4a3cb7731c8c698f2ab8a9e4ad0239c69d6a7abda061e3f4358ebd9e29`.

## Production acceptance

Both checks ran against the actual production UI in fresh isolated headless Chrome contexts using the existing valid demo account. No API, IndexedDB, Cloudinary upload, or image-delivery boundary was mocked. Each image was a generated tiny PNG selected through the actual file input. The browser required a visible card image to be complete, have a positive natural width, and use HTTPS after reconnect and again after reload.

| Check | Result | Evidence |
| --- | --- | --- |
| Newly created offline note with offline image | PASS | Exact local UUID `cb653af8-7abb-41f1-906b-5635a8b0cdc3` mapped to server note 63 in the CREATE acknowledgement. Signature POST 200, real Cloudinary upload 200, attachment POST 201 saved attachment 25 on note 63. Image loaded after reconnect/reload; exactly one upload and one CREATE mapping. |
| Existing server note with offline image | PASS | Online-created note 64 was reloaded before offline image selection. Signature POST 200, real Cloudinary upload 200, attachment POST 201 saved attachment 26. Image loaded after reconnect/reload; one upload and zero CREATE mappings. |
| Task fixture persistent cleanup | PASS | UI attachment DELETE 200 for 25/26; UI note DELETE 200 for 63/64. Backend acknowledgement smoke note 62 was deleted through UI only after checking its ID and exact title. Fresh login, notes GET and rendered UI confirmed IDs 62/63/64 absent and no retest cards. |
| Immediate existing-note card disappearance | FAIL, separate cleanup UI observation | The existing-control harness timed out after 90 seconds waiting for the card to detach after successful DELETE. Fresh-session API/UI absence confirmed persistent deletion. No unrelated card-state fix was made. |

The new-note harness completed successfully including immediate cleanup. The existing-control harness process failed only at its final card-detachment assertion, after all image assertions and successful DELETE responses; its raw receipt is retained unchanged. It is not reported as a wholly passing harness run. An initial browser launch failed because the cached Playwright browser executable was missing; selecting the already installed Chrome channel resolved this setup issue without installing anything or using the user's browser profile.

The backend smoke cleanup identity was note 62 with exact title `PG-ACK-OFFLINE-FIX-2026-12-12T20-20-30-089Z`. This retest did not touch the earlier failed fixture note 61/label 39 or its pending attachment export; the fresh cleanup read confirmed note 61 remains. All migration backups remain retained pending AC19.

## Coverage limits and evidence

Upload failure/reload retry was previously exercised with a simulated provider against the isolated fixture runtime; no production failure was forced, and that retry is not counted as real-provider production coverage. Two-user sharing remains blocked by the previously invalid second demo account; no login retry, credential change or sharing test was attempted here. This focused retest does not reclassify the whole migration acceptance as complete.

The previous backend suite remains 38/39 passed, zero errors/skips, with the independently reproduced baseline timestamp assertion failure. No full-suite pass is claimed, and no backend tests or local build were rerun for this documentation-only retest.

Private evidence is retained under `C:\Users\Phu\JotDown-private\cutover-20261213`: `vercel-offline-fix-{source,preflight,dry,deploy,inspect,production-receipt}.json`, `offline-fix-prod-new.json`, `offline-fix-prod-existing.json`, their task-editor screenshots, `offline-fix-ack-cleanup.json` and `offline-fix-cleanup-verify.json`. Runtime credentials and tokens are excluded from the report. Source diff review and `git diff --check` completed for this documentation change.
