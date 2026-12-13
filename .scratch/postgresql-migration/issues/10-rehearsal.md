# 10: Diễn tập migration toàn hệ thống trên target

**What to build:** Người vận hành có một lần diễn tập hoàn chỉnh trên Aiven PostgreSQL đích và bằng chứng trước khi đề nghị cutover.

**Blocked by:** 08 — Đồng bộ offline và realtime qua các luồng đã chuyển; 09 — Chuyển đủ snapshot và dữ liệu Laravel lưu trữ.

**Status:** complete — current final-gate evidence is recorded in `docs/postgresql-cutover-evidence.md`; the earlier rehearsal matrix remains historical and bounded.

**Spec coverage:** AC01–AC18 (diễn tập).

## Acceptance criteria

- [ ] Tích hợp các slice, đảm bảo đủ 21 routine và 4 trigger cùng dữ liệu đầy đủ; không thiếu đối tượng khi merge.
- [ ] Kiểm tra trực tiếp quyền/TLS/collation/storage/connection budget của free target; không dùng kết quả local thay bằng chứng target.
- [ ] Chạy luồng frontend/API với dữ liệu test nhận diện rõ và dọn đúng dữ liệu test.
- [ ] Đo thời lượng, diễn tập rollback trước ghi mới và đối soát phần ghi mới trong môi trường cách ly; chốt checklist bảo trì.
- [ ] Mọi mismatch chưa thống nhất là blocker cutover; không tự trả phí, chuẩn hóa hoặc bỏ dữ liệu.

## Testing requirements

Chạy ma trận AC, các routine/trigger trên fixture và E2E tích hợp; đọc lại persisted state, case Unicode và failure/rollback. Thu báo cáo đạt/chưa đạt không chứa dữ liệu riêng tư.

## Scope and handoff

Sở hữu kết quả tích hợp, checklist và báo cáo; không bắt đầu production cutover trong ticket này.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

