# 04: Ghi chú giữ CRUD, khóa, ghim và Phiên bản ghi chú

**What to build:** Người dùng thao tác Ghi chú qua UI/API hiện tại và nhận cùng trạng thái sau khi đọc lại trên PostgreSQL.

**Blocked by:** 03 — Đăng nhập qua backend hiện tại trên PostgreSQL.

**Status:** ready-for-agent

**Spec coverage:** AC08, AC09, AC10, AC12, AC15.

## Acceptance criteria

- [ ] CRUD, ownership, khóa/bỏ khóa, pin/unpin, version và thời gian giữ hành vi.
- [ ] Port tr_Notes_BeforeUpdate và tr_AfterNoteDelete_Clean, không refactor quyền quản lý logic sang Spring hoặc tạo soft-delete trigger mới.
- [ ] Port fn_IsNoteProtected; sp_ManageNotes_AutoSave/Delete/GetHome/Init; sp_ChangeNotePassword; sp_RemoveNotePassword; sp_SetNotePassword; sp_Organize_TogglePin/Search; sp_UI_UpdateNoteColor.
- [ ] Response và dữ liệu sau flush/read-back nhất quán; lỗi nghiệp vụ/status API không đổi.

## Testing requirements

E2E fixture tạo/sửa/ghim/khóa/xóa; stale version; SQL kiểm thử 11 routine và hai trigger, physical-delete/cascade và rollback; không thao tác MySQL live.

## Scope and handoff

Sở hữu Note và routine/trigger của Ghi chú; dùng fixture liên quan, không chờ slice attachment/chia sẻ. Không thay module offline.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

