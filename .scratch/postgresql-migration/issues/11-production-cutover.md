# 11: Chuyển backend production sang PostgreSQL và nghiệm thu

**What to build:** Người dùng sử dụng JotDown production trên PostgreSQL với dữ liệu snapshot cuối được kiểm chứng.

**Blocked by:** 10 — Diễn tập migration toàn hệ thống trên target.

**Status:** user-authorized-with-recorded-limitations — the latest instruction explicitly authorizes cleanup and migration promotion to `master`; cleanup is verified complete and production release on `master` is authorized, pending execution. This is not a claim that all AC checks passed.

**Spec coverage:** AC03–AC19 (production).

## Acceptance criteria

- [ ] Có cửa sổ bảo trì dựa trên diễn tập; dừng mọi nguồn ghi/DDL và xác minh consumer ngoài repo.
- [ ] Chụp backup cuối mới, lưu/kiểm chứng hai bản, restore/import/đối chiếu lại đúng snapshot cuối bằng công cụ đã đạt.
- [ ] Chỉ đổi kết nối backend/mở ghi khi kiểm tra trước mở dịch vụ đạt; giữ API/frontend URL.
- [ ] Kiểm tra luồng sau cutover; nếu đã có ghi mới, dừng ghi và đối soát trước quyết định rollback.
- [ ] Có báo cáo AC01–AC18 và xác nhận nghiệm thu của người dùng (AC19); chưa xóa backup trong khi chờ xác nhận.

## Testing requirements

Thực hiện checklist cutover, đối chiếu cuối và smoke/E2E kiểm soát sau chuyển; không cố gây lỗi mất dữ liệu production để chứng minh rollback.

## Scope and handoff

Sở hữu thao tác production và biên bản nghiệm thu; ticket chỉ hoàn tất khi có xác nhận người dùng, không lấy health check làm thay thế.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

## Current authorization and evidence (2026-12-13)

See `docs/postgresql-cleanup-local-evidence.md` for the later explicit user instruction, completed cleanup, local deletion blocker and preserved acceptance limitations. The old checklist above is historical scope; unchecked items do not become passes through authorization. No source MySQL or provider-managed backup was deleted.
