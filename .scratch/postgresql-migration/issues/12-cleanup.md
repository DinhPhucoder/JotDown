# 12: Xóa backup migration sau nghiệm thu

**What to build:** Sau khi người dùng nghiệm thu thành công, các bản backup và dữ liệu tạm của đợt migration được xóa đúng yêu cầu.

**Blocked by:** 11 — Chuyển backend production sang PostgreSQL và nghiệm thu.

**Status:** complete — latest user authorization supersedes the earlier AC19 hold. Remote rehearsal databases, Docker task resources, controlled fixtures and Drive backups are removed. The user executed the local cleanup script; receipt and independent inventory checks confirm 871 files and 199 directories removed, zero remaining, with protected production resources preserved.

**Spec coverage:** AC20.

## Acceptance criteria

- [ ] Xác minh xác nhận nghiệm thu AC19 đã có; nếu chưa có thì chưa được xóa.
- [ ] Xóa ngay hai bản backup local/Drive và bản sao dữ liệu diễn tập/tạm theo danh mục đã xác định.
- [ ] Không xóa MySQL nguồn, volume cũ, backup nhà cung cấp hoặc dữ liệu ngoài task.
- [ ] Chỉ giữ tài liệu/source schema và báo cáo không chứa dữ liệu riêng tư; ghi nhận kết quả xóa từng mục.

## Testing requirements

Kiểm tra danh mục trước/sau xóa và phạm vi đường dẫn/tài nguyên; xác minh từng mục đã xóa, báo phần chưa xóa được; không chạy deletion rộng để kiểm thử.

## Scope and handoff

Sở hữu dọn backup migration và bản sao tạm; điều kiện nghiệm thu là blocker bắt buộc.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

## Current authorization and evidence (2026-12-13)

See `docs/postgresql-cleanup-local-evidence.md` for the later explicit user instruction, completed cleanup, local deletion blocker and preserved acceptance limitations. The old checklist above is historical scope; unchecked items do not become passes through authorization. No source MySQL or provider-managed backup was deleted.
