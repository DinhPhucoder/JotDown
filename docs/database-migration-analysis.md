# MySQL → Aiven PostgreSQL: khảo sát và quyết định

Ngày khảo sát: 2026-12-10. Trạng thái: **grill hoàn tất**, đã chốt các quyết định 1–16; chưa triển khai. Kế hoạch đã thống nhất nằm tại [database-migration-plan.md](./database-migration-plan.md).

## Đầu ra cần đạt

Chuyển JotDown từ MySQL sang PostgreSQL trên Aiven và sao lưu dữ liệu hiện có. Trước khi triển khai, thống nhất phạm vi dữ liệu, chi phí, thời gian ngừng ghi, kiểm chứng và phục hồi với người dùng.

## Bằng chứng trong checkout

- `backend/pom.xml`: Java 21, Spring Boot 3.4.1, JPA, MySQL JDBC và Flyway MySQL.
- `backend/src/main/resources/application-prod.yml`: MySQL JDBC có SSL, Hikari tối đa 5 kết nối, Hibernate `validate`, Flyway tự chạy khi khởi động.
- `backend/src/main/resources/application-dev.yml` và `docker-compose.yml`: môi trường local cũng dùng MySQL; dev khai báo MySQL dialect.
- `render.yaml`: cấu hình backend Docker trên Render. Đây là cấu hình trong repository, chưa xác minh deployment thực tế.
- `backend/src/main/resources/db/migration/V1__baseline.sql`: baseline rỗng, dẫn chiếu schema do Laravel tạo trước đây. Không đủ để dựng schema mới.
- `backend/src/main/resources/db/migration/V2__alter_sync_queue_action.sql`: dùng `MODIFY COLUMN` của MySQL; không thể dùng nguyên trạng cho PostgreSQL.
- `backend/src/main/java/com/jotdown/api/entity/`: ánh xạ 7 bảng nghiệp vụ: users, notes, labels, note_labels, note_shares, note_attachments, sync_queue. Đây không phải inventory đầy đủ của database thực tế.
- `User.java`, `SyncQueue.java`: trường JSON. `Note.java`: ID tự sinh, version phát hiện xung đột và soft delete. `NoteLabelId.java`: định danh ghép note, label và user.
- `NoteAttachment.java`: DB lưu metadata và URL; file ảnh nằm trên Cloudinary. Dump DB không bao gồm nội dung ảnh.
- `frontend/src/services/noteOfflineSync.js`: IndexedDB chứa cache, hàng đợi thay đổi và cursor đồng bộ; dữ liệu chưa gửi lên server không nằm trong backup DB.
- `backend/src/main/java/com/jotdown/api/service/SyncService.java`: đồng bộ phụ thuộc timestamp; cần bảo toàn timestamp và ngữ nghĩa múi giờ.
- `backend/src/main/java/com/jotdown/api/service/CleanupScheduler.java`: job xóa bản ghi soft delete và sync_queue cũ; phải kiểm soát khi chụp dữ liệu cuối và kiểm chứng.
- `HealthController.java`: `/up` trả OK, `/api/ping` chỉ chạy SELECT 1; cả hai chưa đủ chứng minh migration thành công.
- `Readme.md` còn mô tả backend Laravel; dùng source hiện tại làm căn cứ.

## Điều chưa xác minh

Đã đọc Aiven Console và kết nối SQL chỉ đọc để kiểm kê schema, số hàng, dung lượng metadata, collation, timezone, định danh, index, khóa ngoại, trigger/routine và lịch sử Flyway (chi tiết bên dưới). Chưa kiểm tra Render live hoặc triển khai/đo dung lượng PostgreSQL đích. Chưa xác minh consumer ngoài codebase và mức tương thích collation trên target.

GitNexus hiện không có index JotDown; khảo sát dựa trên source và tìm kiếm cục bộ. Hai file `frontend-spring-connection.md` và `migration-context.md` đã ở trạng thái bị xóa trước task, được giữ nguyên.

## Quyết định đã chốt — vòng 1

Người dùng chọn 1B, 2A, 3A, 4A, 5A:

1. Bắt buộc dùng Aiven PostgreSQL miễn phí. Nếu dữ liệu không phù hợp giới hạn free thì dừng và trình bày vướng mắc, không tự nâng plan hay bỏ dữ liệu.
2. Cho phép cửa sổ bảo trì dừng backend và các nguồn ghi; thời lượng dựa trên diễn tập.
3. Sao lưu toàn bộ database, gồm schema, bảng cũ và dữ liệu soft-delete. Không tải bản sao ảnh Cloudinary; giữ dịch vụ và kiểm tra liên kết.
4. Lưu một bản backup local ngoài repository và một bản tại nơi lưu trữ riêng của người dùng. Đường dẫn/dịch vụ cụ thể chưa chốt.
5. PostgreSQL cho local và production. MySQL chỉ giữ tạm để đối chiếu/phục hồi, không duy trì hỗ trợ hai engine lâu dài.
6. Theo yêu cầu bổ sung, xóa các bản backup của đợt migration sau khi migration thành công. Tiêu chí thành công và mốc xóa đang chờ chốt; trước đó không xóa backup. Yêu cầu này không mặc nhiên bao gồm xóa instance MySQL nguồn, backup tự động do nhà cung cấp quản lý hay backup không thuộc task.

## Quyết định đã chốt — vòng 2

Người dùng chọn 6A, 7A, 8A, 9A:

1. Tạo migration Flyway cho PostgreSQL từ schema MySQL thực tế; Hibernate chỉ validate. Không sửa lịch sử migration MySQL đã triển khai.
2. Chỉ xem migration thành công khi đã thử khôi phục backup; đối chiếu dữ liệu, ID, quan hệ và timestamp; kiểm tra đăng nhập, notes, labels, chia sẻ, ảnh, offline sync và realtime trên PostgreSQL; và người dùng xác nhận nghiệm thu.
3. Xóa ngay cả hai bản backup của đợt migration sau khi đủ điều kiện nghiệm thu trên, không có thời gian giữ thêm 24 giờ hoặc 7 ngày.
4. Nếu PostgreSQL đã nhận ghi mới rồi phát hiện lỗi, dừng ghi và bảo toàn/đối soát phần mới trước khi quyết định sửa tiếp hoặc quay về MySQL; chấp nhận bảo trì thêm. Không tự quay về MySQL cũ làm mất phần ghi mới.
5. Bản backup thứ hai nằm trên Google Drive riêng. Thư mục cụ thể chưa được chọn; chưa upload dữ liệu.

## Trình tự dự kiến, chưa phải lệnh triển khai

1. Kiểm kê MySQL ở chế độ chỉ đọc: schema, đối tượng DB, dữ liệu tổng hợp, dung lượng, collation/timezone và Flyway history. Kiểm tra khả năng đáp ứng plan free.
2. Chốt mapping và cách chuyển dữ liệu theo inventory; thiết kế migration PostgreSQL và kế hoạch kiểm chứng để người dùng xác nhận trước khi sửa ứng dụng.
3. Khi được bắt đầu triển khai: chuẩn bị ứng dụng, môi trường PostgreSQL local và công cụ backup/chuyển dữ liệu; diễn tập khôi phục và chuyển đổi cục bộ trước cutover thật.
4. Trong bảo trì: dừng toàn bộ nguồn ghi, chụp backup cuối nhất quán, lưu hai bản, dựng schema PostgreSQL và nhập dữ liệu, bảo toàn định danh và các trạng thái nghiệp vụ; kiểm tra sequence sau import.
5. Đối chiếu dữ liệu và kiểm tra ứng dụng với PostgreSQL, sau đó chuyển kết nối backend production và kiểm chứng. Không lấy health check đơn thuần làm tiêu chí thành công.
6. Người dùng nghiệm thu; xóa đúng hai bản backup và các bản sao dữ liệu tạm thuộc đợt migration đã được xác định. Không mặc nhiên xóa MySQL nguồn, volume có sẵn hoặc backup khác.

## Quyết định đã chốt — vòng 3

Người dùng chọn 11A, 12A, 13A:

1. Giữ toàn bộ dữ liệu nguồn. Bảy bảng nghiệp vụ tiếp tục hoạt động; các bảng Laravel cũ và history MySQL được giữ riêng để lưu trữ. Flyway PostgreSQL có history mới. Không chạy lại jobs hoặc phục hồi các session/token Laravel thành cơ chế đăng nhập của Spring.
2. Port cả 4 trigger và 21 routine sang PostgreSQL, kiểm chứng hành vi; chưa chuyển quyền quản lý nghiệp vụ từ DB sang Spring. Việc lưu riêng bảng hạ tầng cũ không đổi bảng tham chiếu của các routine nghiệp vụ.
3. Giữ hành vi so sánh chuỗi đã quan sát, không đổi dữ liệu gốc; kiểm chứng Unicode/dấu cách và dừng nếu còn sai khác chưa thống nhất.
4. Sau khi bước grill hoàn tất phải thông báo rõ cho người dùng. Hoàn tất grill không đồng nghĩa được bắt đầu sửa ứng dụng hoặc cutover production.

## Điều kiện để tiếp tục khảo sát

Người dùng chọn 10B: sử dụng Aiven Console qua phiên trình duyệt đang đăng nhập để khảo sát.

### Kết quả Aiven Console — 2026-12-10

- Service `jot-down`: MySQL 8.4.13, overview hiển thị Running, một node, plan Free-1-1gb, 1 CPU / 1 GB RAM / 1 GB storage. Danh sách project có lúc hiển thị Rebalancing; chưa kết luận về độ ổn định từ trạng thái nhất thời này.
- Cloud DigitalOcean, region blr (India).
- Storage used: 30.4% của 1 GB; memory used (60min): 83%. Đây là metric toàn service, không phải kích thước logical data của ứng dụng hoặc dự báo kích thước PostgreSQL.
- Danh sách database gồm `defaultdb` và `jotdown`. Chưa biết backend production đang trỏ database nào; không lấy `defaultdb` trong connection mẫu làm bằng chứng.
- Danh sách service của project chỉ hiển thị MySQL `jot-down`; chưa có PostgreSQL trong project này. Chưa kiểm tra các project khác của organization.
- Backup nhà cung cấp hiển thị tổng 842 MB, mới nhất 9 giờ trước, cũ nhất 2 ngày trước tại thời điểm quan sát. Đây không phải bản backup độc lập của task.
- Connection information yêu cầu SSL. Không reveal/copy password, không reset credential, không thay đổi allowlist hoặc cấu hình.
- Mục Databases chỉ hiển thị tên DB và thao tác quản lý; Quick connect hướng dẫn dùng mysql client. Các màn hình đã kiểm tra không cung cấp trình xem schema hay SQL editor để lấy DDL.

Console đã giúp xác minh dịch vụ và footprint nhưng chưa thay thế được kết nối SQL chỉ đọc để kiểm kê schema.

Không tìm thấy file `.env*` ở root/backend; các biến kết nối DB trong process cũng chưa có. Docker đã cài nhưng lệnh kiểm tra không trả về trong khoảng thời gian chờ nên chưa xác định daemon/container. Không thử kết nối production bằng các giá trị mặc định dev.

Điều kiện kết nối SQL đã được giải quyết: người dùng điền file kết nối riêng và cho phép khảo sát tiếp. Không gửi credential trong chat, source, log hoặc truy vấn tài liệu.

## Quyết định đã chốt — vòng cuối

Người dùng chọn 14A, 15A, 16A:

1. Giữ nghiệp vụ, tham số và dữ liệu trả về của 21 routine; dùng function/procedure native PostgreSQL phù hợp và ghi rõ cách gọi mới. Không cần lớp giả lập cú pháp MySQL.
2. Chấp thuận mysqldump → restore MySQL cách ly → Flyway dựng schema → công cụ JDBC tạm chuyển dữ liệu có mapping tường minh. Khi bắt đầu triển khai được thay MySQL JDBC/Flyway MySQL bằng PostgreSQL JDBC/Flyway PostgreSQL; không nâng Spring Boot hoặc dependency ngoài phạm vi.
3. Diễn tập local cách ly trước, sau đó tạo dữ liệu test nhận diện rõ trên PostgreSQL đích trước go-live và dọn đúng dữ liệu test. Không chạy thao tác ghi trên MySQL production để thử routine hoặc gửi email/realtime đến người dùng thật trong diễn tập.
4. Grill đã hoàn tất; thông báo cho người dùng và dừng trước triển khai. Các kiểm tra về version/quyền/ICU/dung lượng target, Render, Docker, vị trí Drive và thời lượng bảo trì là gate thực thi được mô tả trong kế hoạch, chưa phải kết quả đã đạt.

## Kiểm kê SQL chỉ đọc — 2026-12-10

Kết nối bằng MySQL Connector/J 9.1.0 đã có trong Maven cache, không thêm dependency. File credential và công cụ khảo sát nằm ngoài repository tại `C:\Users\Phu\JotDown-private`. Không đọc credential ra output. Session xác nhận `transaction_read_only=1`, TLS cipher `TLS_AES_256_GCM_SHA384`; dùng mức SSL REQUIRED tương ứng cấu hình nguồn hiện có. Chưa kiểm chứng danh tính server bằng CA trong công cụ khảo sát; không dùng kết nối không mã hóa.

Đã đọc information_schema, SHOW CREATE TABLE, định nghĩa trigger/routine, lịch sử Flyway, COUNT và một số thống kê tổng hợp; không lấy nội dung note, email, password hash, session payload hoặc job payload. Kết thúc transaction bằng rollback. Inventory này không phải backup dữ liệu và không thay thế bước export/restore đã thống nhất.

### Phạm vi và số lượng tại thời điểm khảo sát

`defaultdb` không có bảng. `jotdown` có 17 bảng InnoDB, 10 khóa ngoại với ON DELETE CASCADE, 4 trigger, 21 routine (18 procedure, 3 function), không có view hoặc scheduled event được nhìn thấy bằng tài khoản khảo sát.

| Bảng | Số hàng chính xác |
| --- | ---: |
| users | 10 |
| notes | 17 |
| labels | 9 |
| note_labels | 5 |
| note_shares | 10 |
| note_attachments | 5 |
| sync_queue | 0 |
| cache | 0 |
| cache_locks | 0 |
| failed_jobs | 0 |
| job_batches | 0 |
| jobs | 46 |
| migrations | 17 |
| password_reset_tokens | 0 |
| personal_access_tokens | 8 |
| sessions | 92 |
| flyway_schema_history | 3 |

Tổng DATA_LENGTH + INDEX_LENGTH theo metadata là 655.360 bytes (640 KiB). Đây là thống kê cấp phát bảng/index theo MySQL, không phải kích thước dump, toàn service hay kích thước PostgreSQL sau restore. Với lượng hàng nhỏ hiện tại, free plan có triển vọng đáp ứng, nhưng vẫn cần đo dung lượng target trong diễn tập và chừa tài nguyên vận hành.

Flyway nguồn đã ghi baseline 0, V1 và V2 thành công. Target phải có lịch sử PostgreSQL riêng; không nhập bảng lịch sử MySQL vào history đang hoạt động của PostgreSQL.

### Kiểu dữ liệu và tính toàn vẹn

- Cột thời gian nghiệp vụ thực tế là MySQL `timestamp` precision 0, không phải `datetime`. Session/global timezone SYSTEM và system timezone UTC. Mapping PostgreSQL phải xác định UTC, precision và hợp đồng Java LocalDateTime; không tự suy ra từ tên kiểu.
- IDs/FKs là bigint unsigned. Max ID hiện có rất nhỏ, phù hợp Java Long và PostgreSQL bigint; vẫn giữ next auto-increment của nguồn thay vì chỉ lấy MAX(id)+1 nếu muốn tránh tái dùng ID đã xóa. `sync_queue` rỗng nhưng next ID là 50.
- `version` và `file_size` là int unsigned; cần mapping phù hợp range và annotation JDBC đang ép INTEGER trên `fileSize`. Max file_size quan sát là 117.448 bytes; note version nằm trong 1–59.
- MySQL enum thực tế: permission READ/EDIT; attachment_kind IMAGE/FILE, dù ứng dụng hiện chỉ tạo IMAGE và dữ liệu hiện chỉ có IMAGE. Không tự thu hẹp miền enum khi chuyển.
- users.preferences và sync_queue.payload là JSON; giữ ngữ nghĩa SQL NULL/JSON và nội dung logic khi chuyển.
- Cả notes, shares và attachments hiện không có bản ghi soft-delete. Không thấy cờ boolean ngoài 0/1, note được khóa thiếu password, self-share hoặc orphan trong hai phép kiểm tra notes và note_labels. Đây là các kiểm tra cục bộ, chưa phải đối chiếu đầy đủ mọi ràng buộc.
- Dữ liệu jobs mới nhất là tháng 5/2026, sessions mới nhất là tháng 6/2026. Chưa có bằng chứng các consumer Laravel cũ còn hoạt động; dữ liệu cũ không chứng minh không tồn tại consumer ngoài repo.

### Hành vi ẩn trong trigger

1. `tr_Notes_BeforeUpdate`: chặn khóa note thiếu password; xóa password khi bỏ khóa; cập nhật updated_at; đặt/xóa pinned_at khi đổi trạng thái ghim; gán version = OLD.version + 1 khi title/content khác theo collation MySQL.
2. `tr_PreventSelfSharing` và `tr_PreventSelfSharing_Update`: chặn sender = receiver ở INSERT/UPDATE.
3. `tr_AfterNoteDelete_Clean`: chạy sau physical DELETE note để soft-delete share/attachment còn lại. Khóa ngoại cascade cũng tồn tại; cần kiểm tra tương tác thực tế, không tự diễn giải trigger này thành cascade của soft-delete.

Spring `NoteService.updateNote` và `SyncApplyService.applyUpdate` cũng cập nhật version/pin/time. Trigger nguồn gán lại OLD.version+1, không đơn giản cộng thêm một lần nữa. Không được kết luận hiện tại double-increment nếu chưa tái hiện. Việc chuyển toàn bộ quyền quản lý các trường này về Spring là thay đổi kiến trúc riêng, chưa được chốt.

21 routine không có caller trực tiếp trong source Java đã khảo sát. Người dùng đã chọn port đầy đủ bằng function/procedure native PostgreSQL phù hợp, giữ nghiệp vụ, tham số và dữ liệu trả về; không giữ lớp giả lập cú pháp CALL hoặc giao thức client MySQL. Các routine trả result set và có START TRANSACTION/COMMIT phải có kiểm chứng tương đương trong diễn tập.

### So sánh chuỗi

Các cột text nghiệp vụ dùng `utf8mb4_unicode_ci`. SELECT với chuỗi kiểm thử xác nhận A=a, học=hoc, x='x ', ß=ss. Có 6/9 tên nhãn chứa ký tự ngoài ASCII; không thấy email ngoài ASCII hoặc email/tên nhãn có dấu cách cuối.

Đổi sang equality mặc định của PostgreSQL sẽ làm thay đổi tra cứu email và kiểm tra trùng nhãn. `lower()`/citext chỉ xử lý hoa thường không đủ thay thế hành vi bỏ dấu. ICU nondeterministic collation là ứng viên cần kiểm chứng trên PostgreSQL đích, không bảo đảm tương đương tuyệt đối MySQL UCA cũ hoặc quy tắc dấu cách cuối. Không tự đổi tên, gộp hoặc bỏ dữ liệu để xử lý collision.

Tham khảo: [PostgreSQL collation](https://www.postgresql.org/docs/17/collation.html), [MySQL Unicode collations](https://dev.mysql.com/doc/refman/8.0/en/charset-unicode-sets.html). Người dùng đã chốt giữ hành vi đã quan sát và dừng khi còn sai khác chưa thống nhất; phép kiểm chứng trên PostgreSQL chưa chạy.

## Nguồn chính thức đã đối chiếu

- [Aiven MySQL free tier migration options](https://aiven.io/docs/products/mysql/howto/mysql-free-tier-migration-options): ngày 21/12/2026 tắt dịch vụ free còn lại và xóa dữ liệu cùng backup.
- [Aiven PostgreSQL free tier](https://aiven.io/docs/products/postgresql/concepts/pg-free-tier): 1 GB disk, 20 kết nối tối đa, không có connection pooling của dịch vụ, không fork vào free plan.
- [Flyway baseline](https://documentation.red-gate.com/flyway/reference/commands/baseline): baseline không dựng schema; các migration có version lớn hơn baseline vẫn có thể được chạy. Comment trong V1 nói không chạy script không đủ bảo đảm an toàn.

## Kiểm tra

Đã đọc source/cấu hình/tài liệu chính thức, kiểm tra Aiven Console, chạy SELECT/SHOW metadata và thống kê trên MySQL trong session chỉ đọc. Đã đọc lại diff tài liệu. Chưa build, chạy test ứng dụng, khởi động backend, kiểm thử PostgreSQL, export/restore dữ liệu hoặc chạy migration. Không có thay đổi dữ liệu nguồn.
