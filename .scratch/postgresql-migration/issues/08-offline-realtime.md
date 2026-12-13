# 08: Đồng bộ offline và realtime qua các luồng đã chuyển

**What to build:** Thay đổi đang chờ trên thiết bị được đồng bộ vào PostgreSQL, xử lý xung đột đúng và cập nhật realtime tới phiên test liên quan.

**Blocked by:** 04 — Ghi chú giữ CRUD, khóa, ghim và Phiên bản ghi chú; 05 — Nhãn và phân loại cá nhân hoạt động trên PostgreSQL; 06 — Quyền chia sẻ READ/EDIT được bảo toàn; 07 — Tệp đính kèm giữ liên kết và quyền truy cập ảnh.

**Status:** implemented; local validation complete, actual target realtime remains a ticket10 gate

**Spec coverage:** AC08, AC12, AC14.

## Acceptance criteria

- [x] Push/pull, cursor cũ, CREATE/UPDATE/DELETE và attachment actions giữ contract và phạm vi transaction hiện có trên fixture local.
- [x] Không reset IndexedDB; kiểm chứng cursor cũ, conflict và timestamp payload. Theo bổ sung đã duyệt, frontend gửi từng action và chỉ xóa ID thành công, giữ action lỗi/conflict.
- [x] Port sp_BulkSyncQueue, giữ tính nguyên tử và mô tả gọi native PostgreSQL; so với oracle MySQL cách ly có sửa comparison theo phê duyệt.
- [ ] Realtime dùng tài khoản/kênh test cách ly, không broadcast vào dữ liệu người dùng thật.

## Testing requirements

E2E offline→online với notes/labels/attachments, cursor trước migration, stale version, lỗi một action và phiên test thứ hai; SQL bulk routine success/failure rollback.

## Scope and handoff

Sở hữu orchestration sync/realtime; không sửa lại nghiệp vụ các slice 04–07 ngoài lỗi tích hợp trực tiếp.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

## Evidence and handoff

See `docs/postgresql-sync-evidence.md`: API/SQL red-green, old cursor, per-item versus whole-call rollback, two-browser offline replay and external Pusher/Cloudinary stand-ins. Actual service transport/authentication on isolated target accounts remains unchecked; do not mark whole AC14 or production acceptance complete from the stand-in result. The scoped frontend queue correction and accurate pending warning were explicitly approved after reproducing lost failed entries; no API field or IndexedDB reset was introduced.

