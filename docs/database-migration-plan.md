# Kế hoạch migration MySQL → Aiven PostgreSQL

Trạng thái: **GRILL HOÀN TẤT — 2026-12-10**. Các quyết định 1–16 đã được người dùng xác nhận, gồm 14A, 15A, 16A ở vòng cuối. Đã thống nhất phạm vi và phương án; chưa bắt đầu triển khai. Các kiểm chứng trên target bên dưới là điều kiện thực thi, không phải kết quả đã đạt.

## Phạm vi đã chốt

- Aiven PostgreSQL free, chi phí bắt buộc bằng 0; dùng PostgreSQL cả local và production. Giữ backend Spring hiện tại; không đổi API hoặc thêm tính năng sản phẩm.
- Chuyển đủ dữ liệu của 17 bảng nguồn. Bảy bảng nghiệp vụ nằm trong schema hoạt động; các bảng Laravel cũ và history MySQL lưu riêng, không kích hoạt jobs/session/token cũ. History Flyway PostgreSQL bắt đầu mới.
- Port bốn trigger và 21 routine, giữ hành vi nghiệp vụ; không refactor sang Spring trong đợt migration.
- Giữ ID, next auto-increment, quan hệ, password hash, JSON, version, thời gian, trạng thái xóa và thông tin Cloudinary. Không tải bản sao ảnh Cloudinary.
- Bảo toàn hành vi so sánh chữ đã quan sát; không tự đổi chuỗi, gộp bản ghi hoặc xóa dữ liệu khi gặp khác biệt collation.

## Hướng mapping và điều kiện kiểm chứng

| Thành phần | Phương án |
| --- | --- |
| Schema và history | Flyway location PostgreSQL riêng; migration dựng đầy đủ schema, tắt baseline-on-migrate tự động cho target mới; Hibernate validate |
| IDs/FKs | PostgreSQL bigint, identity BY DEFAULT; nhập ID gốc và đặt next value không thấp hơn AUTO_INCREMENT nguồn |
| Số unsigned | Mapping theo miền giá trị và Java hiện tại; kiểm tra tràn trước nhập. Không âm thầm thu hẹp miền int unsigned hoặc ép NULL thành 0 |
| Boolean | boolean với default/nullability tương ứng; xác minh tất cả giá trị nguồn thuộc 0/1 trước cast |
| Enum | varchar và CHECK giữ đầy đủ miền READ/EDIT, IMAGE/FILE và default; điều chỉnh JDBC mapping liên quan cho Hibernate validate |
| JSON | Ưu tiên giữ kiểu json phù hợp mapping hiện có, chỉ đổi sang jsonb nếu cần cho bản port routine và đã kiểm chứng không đổi giá trị logic; không thêm index JSON ngoài yêu cầu |
| Thời gian | Quy ước UTC cho JVM/session và bước export/import; ưu tiên timestamp without time zone để giữ hợp đồng LocalDateTime, bảo toàn giá trị và độ chính xác nguồn. Kiểm chứng quy tắc làm tròn/truncate của dữ liệu ghi mới trước chốt SQL cụ thể |
| Collation | Thử ICU phù hợp cho các phép so sánh nghiệp vụ; có kiểm chứng case/accent, normalization, dấu cách cuối và các điều kiện trigger. Không hứa ICU tương đương hoàn toàn MySQL UCA cũ; mismatch là gate dừng |
| Routine trả dữ liệu | Đã chốt 14A: dùng routine native PostgreSQL, function trả bảng/giá trị khi cần; giữ nghiệp vụ, tham số và dữ liệu trả về, giữ tên khi phù hợp và ghi rõ thay đổi CALL/SELECT. Không tạo lớp giả lập cú pháp MySQL. Giữ tính nguyên tử của bulk sync, không sao chép START TRANSACTION/COMMIT máy móc |
| Kết nối Aiven | TLS có xác minh CA/hostname cho target; Hikari production tối đa 5 như hiện tại, tính cả phiên migration/Flyway/kiểm chứng trong budget 20 kết nối |
| Version PostgreSQL | Chọn version Aiven free thực tế hỗ trợ và tương thích dependency hiện tại, dùng cùng major ở local; không mặc định “latest” hoặc tự nâng Spring Boot |

## Dependency cần thiết, chưa thêm

Đã chốt 15A: khi bắt đầu triển khai, thay MySQL JDBC và Flyway MySQL trong runtime bằng `org.postgresql:postgresql` và `org.flywaydb:flyway-database-postgresql`. Lý do: ứng dụng JPA/JDBC và Flyway cần driver/module cho engine mới. Dùng version tương thích do Spring Boot hiện tại quản lý, không nâng framework ngoài phạm vi task. Không có phương án giữ nguyên toàn bộ dependency mà vẫn cho ứng dụng Spring/JPA/Flyway hiện tại kết nối và migrate PostgreSQL.

MySQL Connector/J hiện có chỉ còn phục vụ công cụ migration tạm. Chưa thêm dependency hoặc tải/cài công cụ mới trong giai đoạn grill.

## Đường đi dữ liệu đã chốt — 15A

1. Dùng mysqldump tương thích MySQL 8.4 để export nhất quán schema, dữ liệu, trigger và routine; không export user hệ thống/credential của Aiven. Giữ source database `jotdown` và metadata của `defaultdb` rỗng, không dump schema hệ thống.
2. Tạo manifest các file backup với SHA-256 và phạm vi dữ liệu. Lưu một bản local ngoài repo, một bản Google Drive riêng, kiểm chứng hai bản giống nhau. Không chia sẻ công khai.
3. Thử khôi phục dump vào MySQL local cách ly. Dùng snapshot đã restore làm nguồn chuyển sang PostgreSQL để tái lập được kết quả, không lấy dữ liệu từng thời điểm khác nhau từ live DB.
4. Flyway dựng schema PostgreSQL đã review. Công cụ JDBC tạm có mapping tường minh chuyển dữ liệu theo thứ tự phụ thuộc, transaction và lỗi được báo rõ; không dùng bộ chuyển schema tự động để thay cho bản port trigger/routine đã review.
5. Đối chiếu theo từng bảng và khóa: số hàng, toàn bộ giá trị logic, NULL, JSON, thời gian, FK/unique/check, sequence và các đối tượng DB. Không chỉ dựa trên row count; không ghi dữ liệu riêng tư vào report.
6. Dùng Docker/container chính thức cho client backup và database diễn tập nếu phù hợp, tránh cài thêm thư viện nghiệp vụ. Công cụ cụ thể và version phải được khóa khi bắt đầu triển khai.

## Diễn tập và kiểm chứng

Đã chốt 16A: diễn tập trên local cách ly trước, kiểm thử cả 21 routine và bốn trigger bằng fixture; các trường hợp lỗi được rollback đúng kỳ vọng. Không chạy các routine ghi trực tiếp trên MySQL production trong bước so sánh. Kiểm chứng thêm tính nhất quán response/version sau flush so với dữ liệu persisted, pin/unpin, bảo vệ note, chia sẻ và cleanup/cascade.

Kiểm tra luồng frontend/backend trên PostgreSQL: đăng nhập bằng hash hiện có, CRUD note/label, cấp/đổi/thu hồi quyền, truy cập ảnh, offline push/pull với cursor cũ, realtime và xung đột version. Không reset IndexedDB/hàng đợi offline của người dùng để làm test đi qua. Môi trường thử không được gửi email hoặc broadcast vào dữ liệu người dùng thật.

Người dùng đã cho phép tạo dữ liệu kiểm thử có định danh rõ trên PostgreSQL đích trước go-live và dọn đúng dữ liệu đó. Bảng/routine production đã port chỉ được xem là đạt sau khi kiểm tra trực tiếp trên target về quyền, collation, version và dung lượng.

## Cutover và rollback

- Dừng toàn bộ nguồn ghi trong cửa sổ bảo trì, gồm backend, sync và scheduler; kiểm tra không còn nguồn ghi ngoài repo. Dừng DDL trong lúc snapshot/export.
- Chụp backup cuối, kiểm chứng hai bản, restore và migrate theo quy trình đã diễn tập. Thời lượng bảo trì lấy từ số đo, chưa hứa số phút cố định.
- Kiểm chứng PostgreSQL trước khi mở nhận ghi. Đổi connection của backend hiện có, không thay frontend URL/API contract. Theo dõi lỗi/luồng đã thống nhất.
- Trước khi PostgreSQL nhận ghi mới: có thể quay kết nối về MySQL nguyên trạng nếu validation thất bại.
- Sau khi PostgreSQL nhận ghi mới: dừng ghi và giữ phần mới, đối soát trước khi sửa tiếp hoặc quay về MySQL; không tự rollback làm mất dữ liệu.
- Nếu free plan, quyền thao tác, collation hoặc mapping không đáp ứng thì dừng và báo, không tự trả phí, xóa dữ liệu hay chấp nhận sai khác.

## Nghiệm thu và xóa backup

Migration thành công khi restore rehearsal, đối chiếu đầy đủ dữ liệu/đối tượng DB, kiểm tra luồng trên PostgreSQL đều đạt và người dùng xác nhận nghiệm thu. Sau đó xóa ngay các bản backup migration local/Google Drive và các bản sao dữ liệu diễn tập/tạm đã được liệt kê. Không tự xóa MySQL nguồn, volume cũ có sẵn, backup do nhà cung cấp quản lý hoặc dữ liệu không thuộc task.

Chỉ giữ report không chứa dữ liệu riêng tư và tài liệu thiết kế/SQL source cần cho vận hành. Đường dẫn private đã dùng khảo sát không đưa credential vào Git. Nơi lưu Google Drive cụ thể và khả năng upload/xóa của connector phải được xác nhận trước bước backup; nếu không có quyền thì dừng tại bước đó.

## Các điều kiện thực thi còn phải xác minh

- Aiven PostgreSQL free chưa được tạo; phải kiểm tra version, ICU/quyền tạo collation, quyền tạo routine/trigger, SSL CA và dung lượng target.
- Chưa kiểm tra Render live, quyền triển khai, cấu hình kết nối và consumer ngoài codebase.
- Docker daemon chưa xác minh chạy được. Java trên PATH hiện là 17, project yêu cầu 21; dự kiến dùng toolchain Java 21 trong Dockerfile hiện có, không tự sửa version project.
- Chưa chọn thư mục Google Drive. Chưa export dữ liệu hay chạy migration.

Các điều kiện trên là gate thực thi phải kiểm tra, không phải kết quả đã đạt. Nếu làm thay đổi đáng kể thiết kế, quay lại thống nhất trước khi tiếp tục.

## Điểm kết thúc grill

Không còn lựa chọn kiến trúc đang chờ câu trả lời. Các chi tiết như version target, quyền Aiven, vị trí thư mục Drive, khả năng Docker và thời lượng diễn tập được xác minh ở đầu giai đoạn thực thi theo các ràng buộc đã chốt. Không tự coi việc chấp thuận phương án ở bước grill là lệnh bắt đầu sửa ứng dụng, backup, tạo dịch vụ hoặc cutover.
