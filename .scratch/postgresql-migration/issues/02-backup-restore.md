# 02: Khôi phục được snapshot MySQL từ hai bản backup

**What to build:** Người vận hành lấy được snapshot đầy đủ và phục hồi vào MySQL cách ly để làm nguồn diễn tập.

**Blocked by:** None (can start immediately after implementation is authorized).

**Status:** ready-for-agent

**Spec coverage:** AC03, AC04.

## Acceptance criteria

- [ ] Dùng mysqldump tương thích 8.4, gồm toàn bộ 17 bảng, trigger/routine và metadata cần thiết; không dump user/credential hệ thống.
- [ ] Hai bản local ngoài repo và Google Drive riêng có manifest/hash giống nhau; kiểm tra khả năng upload/xóa.
- [ ] Restore vào MySQL cách ly và đối chiếu số hàng/đối tượng; backup còn được giữ đến nghiệm thu.
- [ ] Quy trình snapshot cuối bắt buộc dừng mọi nguồn ghi/DDL; snapshot diễn tập không được gọi là snapshot cutover cuối.

## Testing requirements

Thử export/restore và đối chiếu trên snapshot diễn tập; kiểm tra thiếu file/hash sai/restore lỗi được báo rõ, không che lỗi.

## Scope and handoff

Sở hữu công cụ backup/restore và manifest, không sửa runtime ứng dụng. Chưa xóa backup.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

