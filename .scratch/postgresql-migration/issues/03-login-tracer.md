# 03: Đăng nhập qua backend hiện tại trên PostgreSQL

**What to build:** Một Người dùng fixture đăng nhập và đọc hồ sơ qua frontend/API hiện có trên PostgreSQL, từ database mới được dựng tự động.

**Blocked by:** 01 — Chứng minh Aiven free và môi trường diễn tập đáp ứng migration.

**Status:** ready-for-agent

**Spec coverage:** AC01, AC02, AC09, AC10, AC17.

## Acceptance criteria

- [ ] Đổi đúng hai dependency runtime đã duyệt, cấu hình datasource local/prod; không nâng framework hoặc đổi API.
- [ ] Flyway dựng đủ bảy bảng và vùng lưu trữ/hình dạng bảng cũ cần cho importer; Hibernate validate toàn bộ entity đạt, history PostgreSQL mới.
- [ ] Khóa mapping tên bảng/cột, kiểu dữ liệu, PK/FK/default, UTC, sequence và collation dùng chung cho các slice sau; không sửa lịch sử MySQL.
- [ ] Đăng nhập bằng hash fixture tương thích nguồn; preferences/JSON và lookup email giữ hành vi.
- [ ] Port fn_CheckUserExists, fn_IsEmailVerified, sp_RegisterUser, sp_ChangeUserPassword, sp_UI_UpdateSettings; mô tả cách gọi native.

## Testing requirements

Khởi tạo DB trống bằng Flyway; test frontend/API login đúng/sai và hồ sơ persisted; ma trận năm routine trên fixture. Mock/cách ly mail theo pattern hiện có.

## Scope and handoff

Sở hữu baseline, dependency/datasource dùng chung và nghiệp vụ Người dùng. Do JPA validate tất cả entity, baseline đủ bảng là phần bắt buộc của tracer đăng nhập, không phải ticket schema riêng.

Cung cấp bằng chứng kiểm thử, các gate chưa đạt và giới hạn. Không thêm endpoint, tính năng, dependency ngoài phương án đã duyệt hoặc thay đổi dữ liệu MySQL live để test.

