# 02: Khôi phục được snapshot MySQL từ hai bản backup

**What to build:** Người vận hành lấy được snapshot đầy đủ và phục hồi vào MySQL cách ly để làm nguồn diễn tập.

**Blocked by:** None (can start immediately after implementation is authorized).

**Status:** rehearsal-complete; final AC03 snapshot deferred to ticket11

**Spec coverage:** AC03, AC04.

## Acceptance criteria

- [x] Dùng mysqldump tương thích 8.4, gồm toàn bộ 17 bảng, trigger/routine và metadata cần thiết; không dump user/credential hệ thống.
- [x] Hai bản local ngoài repo và Google Drive riêng có manifest/hash giống nhau; kiểm tra khả năng upload/xóa.
- [x] Restore vào MySQL cách ly và đối chiếu số hàng/đối tượng; backup còn được giữ đến nghiệm thu.
- [x] Quy trình snapshot cuối bắt buộc dừng mọi nguồn ghi/DDL; snapshot diễn tập không được gọi là snapshot cutover cuối.

## Evidence — 2026-12-10

`tools/migration/mysql_snapshot.py` cung cấp backup/verify/restore; xem runbook cùng thư mục. MySQL 8.4.13 pinned image, restore 17 bảng/222 hàng, bốn trigger/21 routine; đối chiếu số hàng từng bảng và tập tên đối tượng PASS. Hai file dump/manifest local và Drive có SHA-256 khớp; Drive owner-only và upload/delete probe PASS. Giữ nguyên backup/container cho các ticket tiếp theo. Năm kiểm thử CLI PASS (SQL failure fixture qua Docker boundary chỉ trên Windows), gồm thiếu file/hash sai/restore lỗi và gate final.

AC04 đạt cho snapshot diễn tập. AC03 cuối **chưa đạt**: chưa dừng nguồn ghi live, chưa snapshot cutover; ticket11 phải ghi nhận writer/DDL stop và lặp lại export/two-copy/restore. CLI yêu cầu stop receipt khi mode final nhưng không tự chứng minh trạng thái writer từ xa. Full value/behavior validation thuộc các ticket tiếp theo; restore chỉ rebind definer trong bản cô lập và giữ event scheduler tắt. Private artifact paths/URLs và receipts nằm ngoài repository.

## Testing requirements

Thử export/restore và đối chiếu trên snapshot diễn tập; kiểm tra thiếu file/hash sai/restore lỗi được báo rõ, không che lỗi.

## Scope and handoff

Sở hữu công cụ backup/restore và manifest, không sửa runtime ứng dụng. Chưa xóa backup.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

