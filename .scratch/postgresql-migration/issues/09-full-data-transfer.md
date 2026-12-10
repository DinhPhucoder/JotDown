# 09: Chuyển đủ snapshot và dữ liệu Laravel lưu trữ

**What to build:** Người vận hành chuyển được snapshot đã restore vào PostgreSQL và nhận báo cáo đối chiếu đầy đủ từng bảng/khóa.

**Blocked by:** 02 — Khôi phục được snapshot MySQL từ hai bản backup; 03 — Đăng nhập qua backend hiện tại trên PostgreSQL.

**Status:** ready-for-agent

**Spec coverage:** AC05, AC06, AC07.

## Acceptance criteria

- [ ] JDBC importer có mapping tường minh; 7 bảng hoạt động và 10 bảng lưu trữ được chuyển đủ, history PostgreSQL không bị ghi đè.
- [ ] Giữ NULL/JSON/hash/time/version/soft-delete, ID và next AUTO_INCREMENT kể cả bảng rỗng; không chạy lại jobs/session/token cũ.
- [ ] Đối chiếu toàn bộ giá trị logic theo khóa, không chỉ row count; không log dữ liệu riêng tư.
- [ ] Snapshot lặp lại trong môi trường cách ly cho kết quả tương đương; target không được chạy nguồn ghi/scheduler trong nhập và đối chiếu.

## Testing requirements

Round-trip trên snapshot restore; fixture range/NULL/JSON/thời gian, missing row/FK mismatch và importer thất bại; báo lỗi và giữ backup.

## Scope and handoff

Sở hữu importer/validator và mapping archive; không chỉnh baseline đã được 03 khóa, không đợi port routine vì kiểm tra dữ liệu dùng target cách ly không có nguồn ghi.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

