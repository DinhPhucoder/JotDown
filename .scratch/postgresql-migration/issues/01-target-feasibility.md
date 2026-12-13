# 01: Chứng minh Aiven free và môi trường diễn tập đáp ứng migration

**What to build:** Người vận hành xác minh được một PostgreSQL free có TLS, quyền và collation phù hợp để dùng làm đích, cùng môi trường local tương ứng.

**Blocked by:** None (can start immediately after implementation is authorized).

**Status:** ready-for-agent

**Spec coverage:** AC01, AC09, AC17.

## Acceptance criteria

- [ ] Xác minh version Aiven free tương thích dependency hiện tại; local cùng major và Java 21 phù hợp.
- [ ] Kiểm tra quyền tạo schema, trigger, routine, ICU/collation và budget kết nối; không phát sinh phí.
- [ ] Ghi nhận quyền triển khai backend và các nguồn ghi cần dừng; mismatch chưa thống nhất phải dừng.

## Testing requirements

Chạy probe trên dữ liệu tổng hợp cách ly để kiểm tra TLS/hostname, quyền, case/accent/Unicode/dấu cách; không ghi MySQL production.

## Scope and handoff

Chỉ sở hữu cấu hình/probe khả năng môi trường; chưa chuyển dữ liệu hoặc cutover.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.


## Execution checkpoint — 2026-12-10

**Status:** environment implementation ready for integration; ticket acceptance partial.

See `docs/postgresql-environment-evidence.md` and executable probes in `tools/postgresql-migration/`.

- Same major18: local18.6 and Aiven Free18.7; Java21.0.8. Managed driver42.7.4/Flyway10.20.1 synthetic migrate+validate passed on both. Flyway vendor-tested coverage warning retained; no upgrade.
- Target verify-full TLSv1.3 passed; deliberately wrong hostname rejected. Schema/identity/trigger/function/procedure/ICU creation and rollback passed. Connection ceiling20/reserved3, production pool5. Final restored storage/capacity remains a later gate.
- Raw ICU failed PAD SPACE equality. SQL test verifies rtrim comparison candidate, expression uniqueness and original stored value preservation on local+target against eight MySQL8.4 oracle cases. Complete source-specific collation and collision gates belong to schema/data verification; no blanket parity claim.
- Source writers from repo: backend/API+offline push and daily cleanup scheduler. Live Render deployment permission and external writer inventory remain unverified. No cutover.
- Target credential rotation required before deployment after failed private-config diagnostic exposed it in tool output; no credential committed. Parent informed user.

Remaining AC01/09/17 items are explicitly partial, not complete. This checkpoint unblocks isolated schema/persistence work on major18; it does not authorize deployment or opening writes.
