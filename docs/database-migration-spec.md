# Đặc tả: chuyển JotDown từ MySQL sang Aiven PostgreSQL

Trạng thái: đặc tả tổng hợp từ các quyết định 1–16 đã thống nhất ngày 10/12/2026. Không phải lệnh bắt đầu triển khai. Thuật ngữ tuân theo glossary JotDown; các quyết định kiến trúc tuân theo hai ADR về lựa chọn PostgreSQL free và bảo toàn dữ liệu/hành vi database.

## Problem Statement

Aiven MySQL free sẽ kết thúc ngày 21/12/2026, kéo theo việc mất dịch vụ và dữ liệu/backup do nhà cung cấp quản lý. Chủ hệ thống cần giữ JotDown hoạt động trên Aiven với chi phí bằng 0, chuyển toàn bộ dữ liệu hiện có sang PostgreSQL và có bản sao phục hồi trong quá trình chuyển đổi. Người dùng hiện tại phải tiếp tục sử dụng Ghi chú, Nhãn, Quyền chia sẻ, Tệp đính kèm và đồng bộ offline theo hành vi đã có.

## Solution

Dùng Aiven PostgreSQL free cho production và PostgreSQL cùng major cho local, giữ backend Spring Boot hiện tại và contract API. Chụp backup MySQL nhất quán, lưu local ngoài repository và Google Drive riêng, kiểm chứng khả năng khôi phục, rồi chuyển dữ liệu từ snapshot đã restore vào schema PostgreSQL do Flyway quản lý. Chuyển cả trigger và routine sang cách biểu diễn native PostgreSQL. Diễn tập và nghiệm thu trước khi xác nhận thành công; xóa ngay backup của đợt migration sau xác nhận nghiệm thu của người dùng.

Cho phép bảo trì dừng mọi nguồn ghi. Khi đã có ghi mới trên PostgreSQL, lỗi phải được xử lý bằng dừng ghi và đối soát trước khi sửa tiếp hoặc quay về MySQL, không làm mất phần ghi mới.

## User Stories

1. As a chủ hệ thống, I want chuyển database sang Aiven PostgreSQL free, so that JotDown tiếp tục hoạt động không phát sinh chi phí.
2. As a người vận hành, I want dùng cùng engine và major version ở local/production, so that diễn tập phản ánh môi trường đích.
3. As a chủ hệ thống, I want chuyển toàn bộ dữ liệu nguồn, so that không mất dữ liệu ngoài các bảng ứng dụng đang ánh xạ.
4. As a người vận hành, I want giữ riêng bảng hạ tầng Laravel cũ, so that giữ được lịch sử mà không kích hoạt lại jobs/session/token cũ.
5. As a Người dùng, I want đăng nhập bằng tài khoản và mật khẩu hiện có, so that không phải tạo tài khoản hoặc đặt lại mật khẩu vì đổi database.
6. As a Người dùng, I want Ghi chú giữ nguyên nội dung, chủ sở hữu và trạng thái, so that công việc không bị thay đổi sau migration.
7. As a Người dùng, I want Nhãn và các liên kết phân loại cá nhân được giữ nguyên, so that không mất cách tổ chức Ghi chú.
8. As a Người dùng, I want Quyền chia sẻ tiếp tục cho phép đọc/chỉnh sửa đúng người, so that quyền truy cập không bị thay đổi.
9. As a Người dùng, I want Tệp đính kèm tiếp tục truy cập được qua Cloudinary, so that ảnh trong Ghi chú không bị mất liên kết.
10. As a Người dùng, I want trạng thái bảo vệ và mật khẩu Ghi chú được giữ nguyên, so that nội dung tiếp tục được bảo vệ theo hành vi hiện tại.
11. As a Người dùng, I want trạng thái ghim và thời gian liên quan được giữ nguyên, so that cách trình bày Ghi chú không thay đổi do migration.
12. As a Người dùng, I want Phiên bản ghi chú được bảo toàn, so that phát hiện xung đột vẫn hoạt động.
13. As a Người dùng có dữ liệu offline, I want hàng đợi và cursor hiện có tiếp tục đồng bộ, so that không phải xóa dữ liệu trình duyệt để sử dụng lại.
14. As a Người dùng, I want thay đổi và chia sẻ tiếp tục cập nhật realtime, so that cộng tác không bị gián đoạn sau cutover.
15. As a Người dùng, I want tra cứu email và kiểm tra trùng Nhãn giữ quy tắc chữ đã quan sát, so that đổi engine không âm thầm đổi kết quả nghiệp vụ.
16. As a người vận hành, I want ID, quan hệ và giá trị sinh ID tiếp theo được bảo toàn, so that dữ liệu mới không xung đột hoặc tái dùng ID đã tiêu thụ.
17. As a người sử dụng routine database, I want 21 routine giữ tham số, nghiệp vụ và dữ liệu trả về với cách gọi PostgreSQL được mô tả, so that khả năng nghiệp vụ hiện có không bị bỏ đi.
18. As a người vận hành, I want bốn trigger tiếp tục bảo vệ dữ liệu, so that quy tắc database không bị mất khi chuyển đổi.
19. As a người vận hành, I want hai bản backup nhất quán và đã thử restore, so that có thể phục hồi khi migration chưa đạt.
20. As a người vận hành, I want diễn tập cách ly và kiểm tra có kiểm soát trên target, so that có bằng chứng trước khi mở lại dịch vụ.
21. As a chủ hệ thống, I want chỉ xác nhận thành công sau đối chiếu dữ liệu và kiểm tra nghiệp vụ, so that health check đơn thuần không bị coi là nghiệm thu.
22. As a chủ hệ thống, I want bảo toàn phần ghi mới khi có lỗi sau cutover, so that rollback không gây mất dữ liệu.
23. As a chủ hệ thống, I want xóa backup migration ngay sau nghiệm thu, so that không lưu các bản sao dữ liệu đó lâu hơn yêu cầu.

## Implementation Decisions

### Phạm vi ứng dụng và dữ liệu

- Kiến trúc hiện tại: Java 21, Spring Boot 3.4.1, JPA/Hibernate, Flyway; frontend React có IndexedDB và offline sync; Cloudinary lưu nội dung ảnh. Cấu hình repository triển khai backend Docker trên Render, chưa xác minh deployment live.
- Điều chỉnh lớp persistence, JDBC/type mappings liên quan, migration schema, cấu hình datasource/local Docker và cấu hình triển khai cần thiết cho PostgreSQL. Bổ sung công cụ migration tạm và tài liệu vận hành trong đúng phạm vi chuyển đổi.
- Giữ nguyên endpoint, request/response, status code và hành vi caller API hiện tại. Không thêm API hoặc trường sản phẩm.
- Bảy bảng nghiệp vụ hoạt động: users, notes, labels, note_labels, note_shares, note_attachments, sync_queue.
- Bảo toàn dữ liệu mười bảng còn lại trong vùng lưu trữ riêng: cache, cache_locks, failed_jobs, job_batches, jobs, migrations, password_reset_tokens, personal_access_tokens, sessions và history Flyway MySQL. Không đưa history MySQL vào history Flyway đang hoạt động của PostgreSQL.
- Giữ toàn bộ giá trị nghiệp vụ và trạng thái, kể cả soft-delete nếu có tại snapshot cuối. Không chỉ chuyển dữ liệu được JPA trả về. Không tự lọc hàng cũ, gộp bản ghi hoặc chuẩn hóa chuỗi.
- Giữ ảnh trên Cloudinary; chỉ chuyển metadata/URL trong DB. Dữ liệu offline chưa lên server không thuộc dump DB và không được xóa/reset để vượt qua kiểm thử.

### Schema và hành vi database

- Flyway dùng migration PostgreSQL riêng dựng đầy đủ schema mới, history mới và không tự baseline schema target không xác định. Hibernate tiếp tục validate, không tự create/update schema.
- Dữ liệu ID dùng bigint/identity phù hợp Java Long; nhập ID gốc và bảo toàn giá trị sinh tiếp theo không thấp hơn AUTO_INCREMENT tại snapshot. Composite key note_labels giữ đủ note, label và user.
- Giữ PK, FK, uniqueness, nullability, default và ON DELETE CASCADE tương ứng. Mapping unsigned phải kiểm tra range, không âm thầm làm tràn hoặc thu hẹp miền đã thống nhất.
- Chuyển cờ 0/1 sang boolean sau kiểm tra. Enum chuyển sang varchar/CHECK giữ đủ READ/EDIT và IMAGE/FILE, không thu hẹp theo dữ liệu hiện thấy.
- JSON giữ giá trị logic, phân biệt SQL NULL/JSON null; hướng ưu tiên là json phù hợp mapping hiện có. Chỉ dùng jsonb khi cần cho routine và đã kiểm chứng bảo toàn giá trị logic, không tự thêm index JSON.
- Dùng quy ước UTC trong JVM/session/export/import; hướng mapping timestamp without time zone phù hợp LocalDateTime. Nguồn có precision 0; bảo toàn thời gian khi import và kiểm chứng quy tắc precision của ghi mới trước chốt SQL cụ thể.
- Port bốn trigger: quy tắc khóa/bỏ khóa, updated_at, pin/unpin, version khi đổi title/content; chặn self-share ở insert/update; hành vi cleanup sau physical DELETE note. Không diễn giải physical-delete trigger thành trigger soft-delete mới.
- Giữ tương tác hiện tại giữa Spring và trigger. Trigger gán OLD.version+1, không được mặc định coi là tăng thêm một lần để tự refactor logic.
- Port đủ 18 procedure và ba function thành function/procedure PostgreSQL phù hợp; giữ nghiệp vụ, tham số, kết quả và tính nguyên tử. Ghi rõ cách gọi mới, không giả lập giao thức/cú pháp MySQL hoặc chép START TRANSACTION/COMMIT máy móc.
- Giữ hành vi so sánh chữ đã quan sát: case, accent, Unicode và dấu cách cuối, trong lookup, uniqueness và điều kiện trigger/routine liên quan. ICU là ứng viên phải kiểm chứng; không coi ICU hoặc citext mặc nhiên tương đương MySQL. Mismatch chưa thống nhất là điều kiện dừng.

### Công cụ và vận hành

- Thay runtime MySQL JDBC/Flyway MySQL bằng PostgreSQL JDBC và Flyway PostgreSQL đã được chấp thuận; không nâng Spring Boot/dependency ngoài phạm vi. Version phải tương thích kiến trúc hiện tại.
- Đường chuyển: mysqldump tương thích MySQL 8.4 → backup nhất quán → restore MySQL cách ly → Flyway dựng PostgreSQL → JDBC importer tạm với mapping tường minh và thứ tự phụ thuộc.
- Backup gồm schema, toàn bộ dữ liệu ứng dụng/hạ tầng, trigger và routine; không dump credential/user hệ thống Aiven hoặc schema hệ thống. defaultdb rỗng được ghi nhận trong inventory.
- Mỗi snapshot có manifest phạm vi và SHA-256. Lưu hai bản giống nhau: local ngoài repo và Google Drive riêng, không chia sẻ công khai. Phải xác minh quyền upload/xóa trước bước backup.
- TLS target xác minh CA/hostname. Giữ Hikari production tối đa 5; tính cả kết nối migration/Flyway/kiểm chứng trong giới hạn free đã kiểm tra.
- Chọn major PostgreSQL Aiven free hỗ trợ và phù hợp dependency hiện tại, dùng cùng major local. Nếu giới hạn free/quyền/collation không đáp ứng thì dừng, không tự trả phí hoặc bỏ dữ liệu.
- Cửa sổ bảo trì dừng backend, sync, scheduler và mọi nguồn ghi khác; không thay DDL khi chụp snapshot. Thời lượng dựa trên diễn tập, chưa cam kết số phút.
- Trước ghi mới trên PostgreSQL có thể quay về MySQL nguyên trạng nếu kiểm tra thất bại. Sau ghi mới phải dừng ghi, bảo toàn và đối soát phần mới trước quyết định tiếp; không tự rollback mất dữ liệu.
- Thành công cần người dùng xác nhận nghiệm thu. Sau đó xóa ngay backup local/Drive và các bản sao dữ liệu diễn tập/tạm đã liệt kê, chỉ giữ báo cáo không chứa dữ liệu riêng tư và tài liệu/source schema cần vận hành. Không mặc nhiên xóa MySQL nguồn, volume có sẵn hoặc backup nhà cung cấp.

## Testing Decisions

Ưu tiên ranh giới quan sát cao nhất đã có: luồng frontend → API → PostgreSQL, cùng kiểm chứng toàn bộ snapshot sau import. Dùng ranh giới SQL hiện hữu để kiểm tra trigger/routine vì chúng có thể được gọi độc lập. Không tạo endpoint/test hook mới; không test cách chia helper hoặc số lần gọi nội bộ.

Các ranh giới này đã phù hợp lựa chọn 7A, 12A và 16A: kiểm tra luồng nghiệp vụ, đủ đối tượng DB, local cách ly trước và ghi kiểm thử có kiểm soát trên target. Không cần mở vòng phỏng vấn lại.

Prior art hiện có gồm Spring application context test, các controller/service/repository và luồng API/frontend đang hoạt động. Chưa xác lập bộ hồi quy migration hoặc harness kiểm thử routine đầy đủ; không được coi context test hay SELECT 1 là bằng chứng nghiệp vụ đã đạt.

### Acceptance criteria

| ID | Tiêu chí kiểm chứng | Bằng chứng bắt buộc |
| --- | --- | --- |
| AC01 | Local và Aiven target dùng PostgreSQL cùng major, free plan không phát sinh phí; version/module tương thích | Cấu hình version/plan và khởi động thành công; không nâng dependency ngoài phạm vi |
| AC02 | Flyway dựng được DB target mới đầy đủ, Hibernate validate đạt, history PostgreSQL độc lập | Kết quả migration và validate; history MySQL chỉ ở vùng lưu trữ |
| AC03 | Snapshot cuối chỉ chụp sau khi mọi nguồn ghi/DDL đã dừng; hai bản backup cùng snapshot | Nhật ký thời điểm dừng/chụp và manifest/hash local/Drive |
| AC04 | Backup phục hồi được vào MySQL cách ly, gồm dữ liệu và đối tượng DB trong phạm vi | Restore thành công và kiểm kê sau restore; không chỉ kiểm tra file tồn tại |
| AC05 | Toàn bộ 17 bảng nguồn được đối chiếu với bảng hoạt động/lưu trữ tương ứng | Số hàng và so sánh từng giá trị logic theo khóa trên cùng snapshot; không có hàng/cột bị bỏ không giải trình |
| AC06 | ID, composite key, NULL, JSON, hash, timestamp, soft-delete, version và metadata ảnh được giữ | Báo cáo so sánh đầy đủ, không in giá trị riêng tư; mọi sai khác phải được giải quyết trước nghiệm thu |
| AC07 | FK/unique/check/default và cascade đúng; lần tạo mới không trùng hoặc tái dùng ID đã tiêu thụ | Kiểm tra ràng buộc và sequence theo next AUTO_INCREMENT nguồn, kể cả bảng rỗng |
| AC08 | Đủ bốn trigger và 21 routine có hành vi tương đương | Ma trận từng đối tượng: trường hợp thành công/lỗi áp dụng, kết quả, trạng thái persisted và rollback/atomicity trên fixture cách ly |
| AC09 | Quy tắc so sánh đã chọn đúng trên dữ liệu và chuỗi biên | Ma trận MySQL/PostgreSQL về case/accent, Unicode normalization, ß/ss và dấu cách cuối; không có collision hoặc mismatch chưa thống nhất |
| AC10 | Đăng nhập bằng tài khoản/hash đã chuyển; Ghi chú/Nhãn hoạt động như trước | Kiểm thử API/frontend đọc/tạo/sửa/xóa, gắn/gỡ Nhãn và quyền sở hữu; contract không đổi |
| AC11 | Quyền chia sẻ READ/EDIT, đổi quyền, thu hồi và chặn self-share đúng | Kết quả luồng nhiều tài khoản, quyền truy cập và dữ liệu persisted |
| AC12 | Bảo vệ Ghi chú, pin/unpin, version và thời gian đúng | Kiểm tra response sau cập nhật và bản ghi persisted; từ chối thao tác không hợp lệ như hành vi đã có |
| AC13 | Ảnh tiếp tục truy cập qua metadata đã chuyển; không đổi dịch vụ lưu ảnh | Kiểm tra liên kết và hành vi che nội dung/ảnh theo quyền/bảo vệ hiện tại |
| AC14 | Offline push/pull, cursor cũ, conflict và realtime hoạt động | Kịch bản thay đổi chờ đồng bộ và xung đột; không reset IndexedDB hoặc bỏ hàng đợi người dùng |
| AC15 | Cleanup/cascade không làm sai dữ liệu hoặc lỗi FK sau chuyển | Fixture soft-delete/physical-delete và kiểm tra phạm vi dữ liệu bị tác động |
| AC16 | Test trên target trước go-live dùng dữ liệu nhận diện rõ và dọn đúng phạm vi | Danh mục dữ liệu test/kết quả; không sửa MySQL production hay gửi email/realtime tới người dùng thật trong diễn tập |
| AC17 | Target đáp ứng quyền, TLS, collation, dung lượng và budget kết nối free | Kết quả trực tiếp trên target; đo dung lượng sau restore, cấu hình pool và kiểm tra kết nối |
| AC18 | Cutover chỉ mở ghi sau các kiểm tra trước mở dịch vụ đạt; rollback phân biệt trước/sau ghi mới | Checklist cutover và kịch bản diễn tập phục hồi/đối soát, không thử gây mất dữ liệu trên production |
| AC19 | Người dùng xác nhận nghiệm thu sau restore, đối chiếu và kiểm thử đạt | Báo cáo đạt/chưa đạt theo từng AC và xác nhận nghiệm thu; health check không thay thế |
| AC20 | Sau AC19, backup migration và bản sao tạm đã xác định được xóa ngay | Danh mục file/bản sao và xác nhận xóa local/Drive/môi trường diễn tập theo đúng phạm vi đã xác định; không xóa tài sản ngoài phạm vi |

Số lượng trong inventory ngày khảo sát là baseline tham khảo, không phải số hàng cố định để ép khớp. Đối chiếu cuối phải dùng snapshot tại thời điểm bảo trì. Trường hợp không có dữ liệu biên trong snapshot phải được kiểm tra bằng fixture, không tạo dữ liệu thử trên MySQL live.

AC01–AC18 và các kiểm tra luồng sau cutover phải đạt để đề nghị AC19. AC20 chỉ thực hiện sau xác nhận AC19; không xóa backup khi còn kiểm tra thất bại hoặc chưa xác minh. Không đưa secret, nội dung Ghi chú, email, hash hoặc session/job payload vào báo cáo.

## Out of Scope

- Thêm tính năng, API, trường sản phẩm; đổi frontend, contract hoặc quy tắc nghiệp vụ ngoài chuyển engine.
- Nâng framework hoặc dependency không cần thiết; chuyển nhà cung cấp, trả phí hoặc duy trì runtime hai engine lâu dài.
- Dọn bỏ dữ liệu Laravel cũ; kích hoạt lại jobs/session/token Laravel; refactor logic trigger sang Spring.
- Lớp giả lập MySQL, giữ nguyên cú pháp CALL/giao thức client MySQL.
- Sao lưu nội dung ảnh Cloudinary, reset cache/offline queue, gộp/chuẩn hóa dữ liệu để che mismatch.
- Xóa MySQL nguồn, volume dữ liệu có sẵn, backup nhà cung cấp hoặc backup không thuộc đợt chuyển đổi.
- Backup định kỳ, monitoring thường trực, HA, SLA mới hoặc thời lượng bảo trì cam kết chưa được thống nhất.

## Further Notes

- Execution addendum 2026-12-11: the user approved the narrowly scoped bulk-sync action collation correction after isolated source error 1267, preserving arguments/results and whole-call atomicity. The user also approved sending existing frontend queue actions individually and removing only an acknowledged successful ID; failed/conflicted actions stay queued, the existing conflict display remains, and pending work has an accurate reconnect notice. No API/IndexedDB contract, reset or new resolution feature is authorized by this exception. See `postgresql-sync-evidence.md`.

- Execution addendum2026-12-10: isolated restoration reproduced MySQL1267 from the user email functions' unicode_ci-column/0900_ai_ci-parameter comparison. The user authorized the narrowly scoped PostgreSQL email comparison correction while preserving parameters, numeric0/1 results and all other behavior. Evidence and the bounded regression matrix are in `postgresql-login-evidence.md`; this does not authorize unrelated source fixes.

- Đã kiểm kê MySQL chỉ đọc: jotdown có 17 bảng InnoDB, 10 FK cascade, bốn trigger, 21 routine; defaultdb không có bảng. Metadata DATA_LENGTH + INDEX_LENGTH là 640 KiB, không phải kích thước PostgreSQL hoặc cam kết đủ storage.
- Source timestamp precision 0, system timezone UTC; collation nghiệp vụ utf8mb4_unicode_ci. Các chi tiết này là đầu vào cho kiểm chứng, không chứng minh target đã tương thích.
- Chưa tạo Aiven PostgreSQL, kiểm tra ICU/quyền target hoặc Render live; chưa xác minh Docker daemon, thư mục Drive hay thời lượng diễn tập. Java trên PATH khi khảo sát là 17, project yêu cầu 21; dùng toolchain phù hợp, không tự hạ version project.
- Các giá trị version đích, đường dẫn lưu trữ, quyền truy cập và thời lượng được xác minh lúc thực thi trong ràng buộc đã chốt. Nếu kết quả buộc thay đổi đáng kể thiết kế, dừng và thống nhất lại; không suy diễn thành quyết định mới.
- Spec này tổng hợp quyết định, không xác nhận AC đã đạt và không cho phép tự bắt đầu backup, sửa ứng dụng hoặc deploy.
- Chưa có cấu hình issue tracker và triage vocabulary được cung cấp. Bản đặc tả được lưu trong repository, chưa publish issue. Theo skill to-spec, cần chạy `/setup-matt-pocock-skills` để cấu hình bước publish và nhãn ready-for-agent.
