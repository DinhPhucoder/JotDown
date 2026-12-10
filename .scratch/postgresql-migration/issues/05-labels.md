# 05: Nhãn và phân loại cá nhân hoạt động trên PostgreSQL

**What to build:** Người dùng tạo/sửa/xóa Nhãn, gắn/gỡ vào Ghi chú và lọc theo Nhãn của mình.

**Blocked by:** 03 — Đăng nhập qua backend hiện tại trên PostgreSQL.

**Status:** ready-for-agent

**Spec coverage:** AC07, AC08, AC09, AC10.

## Acceptance criteria

- [ ] Giữ kiểm tra trùng Nhãn theo case/accent và quan hệ ghép note/label/user.
- [ ] Không rò Nhãn giữa các Người dùng hoặc tự gộp tên Nhãn.
- [ ] Port sp_Organize_FilterByLabel và mô tả cách gọi mới.

## Testing requirements

UI/API với fixture hai Người dùng, gắn/gỡ/lọc Nhãn và xóa cascade; SQL đối chiếu routine; ca Unicode/dấu cách.

## Scope and handoff

Sở hữu Label/pivot và routine lọc; chỉ dùng Ghi chú fixture, không phụ thuộc ticket 04.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

