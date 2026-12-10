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

