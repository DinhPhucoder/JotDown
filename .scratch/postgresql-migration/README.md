# Phân rã tickets: MySQL → Aiven PostgreSQL

Trạng thái: người dùng đã duyệt nguyên cách chia 12 ticket và các blocker. Chỉ lưu local, không publish issue. Mỗi ticket riêng trong thư mục issues có trạng thái ready-for-agent, scope, AC, kiểm thử và bàn giao. Chưa bắt đầu implementation; chỉ nhận ticket khi mọi blocker đã đạt và có lệnh bắt đầu triển khai.

## Breakdown

1. **[Chứng minh Aiven free và môi trường diễn tập đáp ứng migration](./issues/01-target-feasibility.md)** — Blocked by: không có. Người vận hành xác minh được một PostgreSQL free có TLS, quyền và collation phù hợp để dùng làm đích, cùng môi trường local tương ứng.
2. **[Khôi phục được snapshot MySQL từ hai bản backup](./issues/02-backup-restore.md)** — Blocked by: không có. Người vận hành lấy được snapshot đầy đủ và phục hồi vào MySQL cách ly để làm nguồn diễn tập.
3. **[Đăng nhập qua backend hiện tại trên PostgreSQL](./issues/03-login-tracer.md)** — Blocked by: 01. Một Người dùng fixture đăng nhập và đọc hồ sơ qua frontend/API hiện có trên PostgreSQL, từ database mới được dựng tự động.
4. **[Ghi chú giữ CRUD, khóa, ghim và Phiên bản ghi chú](./issues/04-notes.md)** — Blocked by: 03. Người dùng thao tác Ghi chú qua UI/API hiện tại và nhận cùng trạng thái sau khi đọc lại trên PostgreSQL.
5. **[Nhãn và phân loại cá nhân hoạt động trên PostgreSQL](./issues/05-labels.md)** — Blocked by: 03. Người dùng tạo/sửa/xóa Nhãn, gắn/gỡ vào Ghi chú và lọc theo Nhãn của mình.
6. **[Quyền chia sẻ READ/EDIT được bảo toàn](./issues/06-sharing.md)** — Blocked by: 03. Hai Người dùng chia sẻ, sửa quyền và thu hồi Ghi chú qua luồng hiện có trên PostgreSQL.
7. **[Tệp đính kèm giữ liên kết và quyền truy cập ảnh](./issues/07-attachments.md)** — Blocked by: 03. Người dùng xem/thêm/gỡ Tệp đính kèm qua luồng hiện tại; metadata PostgreSQL tiếp tục tham chiếu Cloudinary.
8. **[Đồng bộ offline và realtime qua các luồng đã chuyển](./issues/08-offline-realtime.md)** — Blocked by: 04, 05, 06, 07. Thay đổi đang chờ trên thiết bị được đồng bộ vào PostgreSQL, xử lý xung đột đúng và cập nhật realtime tới phiên test liên quan.
9. **[Chuyển đủ snapshot và dữ liệu Laravel lưu trữ](./issues/09-full-data-transfer.md)** — Blocked by: 02, 03. Người vận hành chuyển được snapshot đã restore vào PostgreSQL và nhận báo cáo đối chiếu đầy đủ từng bảng/khóa.
10. **[Diễn tập migration toàn hệ thống trên target](./issues/10-rehearsal.md)** — Blocked by: 08, 09. Người vận hành có một lần diễn tập hoàn chỉnh trên Aiven PostgreSQL đích và bằng chứng trước khi đề nghị cutover.
11. **[Chuyển backend production sang PostgreSQL và nghiệm thu](./issues/11-production-cutover.md)** — Blocked by: 10. Người dùng sử dụng JotDown production trên PostgreSQL với dữ liệu snapshot cuối được kiểm chứng.
12. **[Xóa backup migration sau nghiệm thu](./issues/12-cleanup.md)** — Blocked by: 11. Sau khi người dùng nghiệm thu thành công, các bản backup và dữ liệu tạm của đợt migration được xóa đúng yêu cầu.

## Triển khai song song

- Frontier ban đầu: 01 và 02 độc lập; chỉ thực thi sau khi được bắt đầu implementation.
- 03 bắt đầu sau 01, không cần đợi backup/restore 02 vì dùng fixture đăng nhập.
- Sau 03: 04, 05, 06, 07 có thể chạy song song; 09 cũng chạy song song khi 02 đã đạt. Tối đa năm nhánh độc lập ở giai đoạn này.
- 08 chờ 04–07 vì kiểm tra sync phải bao phủ tất cả action và quyền; không chờ importer 09 vì dùng fixture.
- 10 chỉ có hai cạnh trực tiếp 08 và 09; các blocker khác đã được bao phủ bắc cầu.
- 11 sau 10, 12 sau 11 và xác nhận nghiệm thu được ghi trong AC19. Không thực hiện cleanup trước xác nhận đó.

## Tránh xung đột và giữ vertical slices

03 sở hữu baseline/type/datasource/dependency dùng chung, gồm đủ bảng để Hibernate validate mọi entity, nhưng kết quả bàn giao là đăng nhập xuyên UI/API/DB hoạt động. Không tách thành ticket chỉ đổi driver hoặc chỉ viết DDL mà chưa có luồng sử dụng được.

Các nhánh nghiệp vụ sở hữu mapping/service/routine/trigger theo chức năng và migration bổ sung độc lập; không cùng sửa baseline đã chốt trong 03. Chốt hình dạng schema bàn giao ở 03 để importer 09 không phụ thuộc các routine đang được port. Nếu thay đổi contract bàn giao là bắt buộc, cập nhật blocker liên quan thay vì để phụ thuộc ẩn.

04 sở hữu hai trigger Ghi chú/physical cleanup; 06 sở hữu hai trigger self-share. Phân bổ routine: 03 có 5, 04 có 11, 05 có 1, 06 có 3, 08 có 1; tổng 21. 10 kiểm lại đầy đủ đối tượng đã tích hợp.

02, 09, 10, 11, 12 là các lát cắt vận hành: đầu vào → thao tác → bằng chứng đầu ra có thể kiểm chứng. Không ép chúng sửa UI/API ngoài scope. Không có prefactor rộng được chứng minh là cần thiết; không thêm ticket refactor hoặc cơ chế dual-engine expand–contract trái quyết định PostgreSQL-only.

## Coverage

| Spec AC | Tickets chính |
| --- | --- |
| AC01–02 | 01, 03, 10 |
| AC03–04 | 02, 11 |
| AC05–07 | 09; nghiệp vụ 05/07; tích hợp 10/11 |
| AC08 | 03–06, 08; kiểm đủ 10 |
| AC09 | 01, 03–06, 10 |
| AC10–13 | 03–07, 10/11 |
| AC14 | 08, 10/11 |
| AC15 | 04, 10 |
| AC16–18 | 10, 11 |
| AC19 | 11 — cần người dùng xác nhận |
| AC20 | 12 |

Số hàng nghiệm thu lấy từ snapshot cuối, không ép theo inventory cũ. Mọi ticket giữ nguyên các điều kiện dừng/ngoài phạm vi trong spec. Việc ready-for-agent sau duyệt mô tả ticket có thể nhận khi blockers đạt, không phải mọi ticket được bắt đầu cùng lúc.

