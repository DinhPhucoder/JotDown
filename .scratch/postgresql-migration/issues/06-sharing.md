# 06: Quyền chia sẻ READ/EDIT được bảo toàn

**What to build:** Hai Người dùng chia sẻ, sửa quyền và thu hồi Ghi chú qua luồng hiện có trên PostgreSQL.

**Blocked by:** 03 — Đăng nhập qua backend hiện tại trên PostgreSQL.

**Status:** local-validation-passed (integration/remaining migration acceptance gates pending)

**Spec coverage:** AC08, AC09, AC11.

## Acceptance criteria

- [x] Giữ READ/EDIT, lookup email, kiểm tra owner và phục hồi share soft-delete đúng uniqueness.
- [x] Port tr_PreventSelfSharing và tr_PreventSelfSharing_Update.
- [x] Port sp_GetRecipientSharedNotes, sp_RevokeAllShares, sp_ShareNoteWithValidation.
- [x] Không đổi API; không gửi email hoặc broadcast tới người dùng thật trong diễn tập.

## Testing requirements

E2E với tài khoản fixture owner/READ/EDIT/người ngoài; self-share insert/update; restore share và rollback; kiểm tra ba routine và hai trigger.

## Scope and handoff

Sở hữu NoteShare và notification của luồng chia sẻ; dùng fixture Ghi chú có sẵn, không phụ thuộc ticket 04.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

## Local verification

Chi tiết native calls, red/green, MySQL oracle1267 và ngoại lệ sửa so sánh email đã duyệt, timestamp và browser/API: [postgresql-sharing-evidence.md](../../../docs/postgresql-sharing-evidence.md). Full Maven suite trên database cách ly ticket06:10 tests,0 failures/errors; gồm6 sharing tests. Chưa nghiệm thu toàn bộ migration hoặc target production.

