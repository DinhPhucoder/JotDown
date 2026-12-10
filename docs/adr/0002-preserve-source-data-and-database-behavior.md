# Bảo toàn dữ liệu và hành vi database khi đổi engine

Inventory MySQL cho thấy 17 bảng, bốn trigger và 21 routine, trong khi Spring chỉ ánh xạ bảy bảng nghiệp vụ. Người dùng chọn chuyển toàn bộ dữ liệu, giữ các bảng hạ tầng Laravel cũ trong schema lưu trữ riêng và tạo history Flyway PostgreSQL mới, thay vì chỉ chuyển các bảng JPA rồi để phần còn lại mất theo backup bị xóa sau nghiệm thu.

Port toàn bộ bốn trigger và 21 routine; chưa refactor quyền quản lý version, pin hoặc timestamp từ DB sang Spring trong cùng đợt chuyển đổi. Giữ quy tắc so sánh chuỗi đã quan sát từ MySQL, kiểm chứng các trường hợp Unicode/dấu cách trên target và dừng khi có khác biệt chưa được thống nhất, thay vì âm thầm đổi hành vi tra cứu hoặc gộp dữ liệu.

Các quyết định này ưu tiên tính đầy đủ của dữ liệu và nghiệp vụ hơn việc dọn bỏ đối tượng cũ chưa thấy caller trong Java. Người dùng đã chốt giữ nghiệp vụ, tham số và dữ liệu trả về của routine bằng function/procedure native PostgreSQL, ghi rõ cách gọi mới thay vì tạo lớp giả lập cú pháp CALL MySQL. Kiểm chứng tính nguyên tử và kết quả trên môi trường cách ly trước khi dùng target.

Chuyển dữ liệu theo đường mysqldump → restore MySQL cách ly → Flyway dựng schema đã review → JDBC importer có mapping tường minh, thay vì giao việc chuyển schema/hành vi cho bộ chuyển tự động. Cách này cho phép lặp lại từ cùng snapshot và kiểm soát riêng phần port trigger/routine/collation. Hai dependency runtime PostgreSQL JDBC và Flyway PostgreSQL được chấp thuận cho giai đoạn triển khai; không nâng framework ngoài phạm vi.
