# 09: Chuyển đủ snapshot và dữ liệu Laravel lưu trữ

**What to build:** Người vận hành chuyển được snapshot đã restore vào PostgreSQL và nhận báo cáo đối chiếu đầy đủ từng bảng/khóa.

**Blocked by:** 02 — Khôi phục được snapshot MySQL từ hai bản backup; 03 — Đăng nhập qua backend hiện tại trên PostgreSQL.

**Status:** complete — local restored-snapshot rehearsal; final target/cutover acceptance remains later tickets

**Spec coverage:** AC05, AC06, AC07.

## Acceptance criteria

- [x] JDBC importer có mapping tường minh; 7 bảng hoạt động và 10 bảng lưu trữ được chuyển đủ, history PostgreSQL không bị ghi đè.
- [x] Giữ NULL/JSON/hash/time/version/soft-delete, ID và next AUTO_INCREMENT kể cả bảng rỗng; không chạy lại jobs/session/token cũ.
- [x] Đối chiếu toàn bộ giá trị logic theo khóa, không chỉ row count; không log dữ liệu riêng tư.
- [x] Snapshot lặp lại trong môi trường cách ly cho kết quả tương đương; target không được chạy nguồn ghi/scheduler trong nhập và đối chiếu.

## Testing requirements

Round-trip trên snapshot restore; fixture range/NULL/JSON/thời gian, missing row/FK mismatch và importer thất bại; báo lỗi và giữ backup.

## Scope and handoff

Sở hữu importer/validator và mapping archive; không chỉnh baseline đã được 03 khóa, không đợi port routine vì kiểm tra dữ liệu dùng target cách ly không có nguồn ghi.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.


## Evidence

Two fresh PostgreSQL18 databases imported the same restored17-table/222-row snapshot and passed all-column keyed comparisons and exact identity NEXT checks. CLI/SQL boundary fixtures exercise failure rollback and preservation edge cases; see `docs/postgresql-transfer-evidence.md` and `tools/postgresql-migration/SNAPSHOT_TRANSFER.md`. No source/prod writes, baseline edits, trigger/constraint disabling, new dependency or backup deletion. Final stopped-writer snapshot and remote target transfer remain tickets10–12.
