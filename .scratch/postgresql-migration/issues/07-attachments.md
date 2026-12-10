# 07: Tệp đính kèm giữ liên kết và quyền truy cập ảnh

**What to build:** Người dùng xem/thêm/gỡ Tệp đính kèm qua luồng hiện tại; metadata PostgreSQL tiếp tục tham chiếu Cloudinary.

**Blocked by:** 03 — Đăng nhập qua backend hiện tại trên PostgreSQL.

**Status:** local-validation-passed (remaining migration acceptance gates pending)

**Spec coverage:** AC06, AC07, AC13.

## Acceptance criteria

- [x] Giữ metadata/URL, quyền truy cập và hành vi làm mờ ảnh của Ghi chú bảo vệ.
- [x] Mapping file_size không tràn; giữ đầy đủ miền IMAGE/FILE dù app chỉ tạo IMAGE.
- [x] Không tải backup ảnh, không xóa asset Cloudinary thật để thử nghiệm.

## Testing requirements

Test frontend/API bằng fixture và asset test được kiểm soát hoặc stand-in; quyền owner/shared/protected; thêm/gỡ metadata và kiểm tra persisted.

## Scope and handoff

Sở hữu NoteAttachment/JDBC mappings và luồng ảnh, không sửa trigger cleanup thuộc 04 hoặc logic sync thuộc 08.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

## Local verification

Chi tiết mapping, V8 timestamp/enum, red/green, API/frontend fixtures và giới hạn: [postgresql-attachment-evidence.md](../../../docs/postgresql-attachment-evidence.md). Full Maven suite sau integration tip:26 tests,0 failures/errors, gồm6 attachment tests. Chưa nghiệm thu dữ liệu import hoặc target production.

