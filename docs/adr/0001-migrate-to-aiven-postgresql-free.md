# Chuyển JotDown sang Aiven PostgreSQL free

Aiven MySQL free sẽ bị ngừng ngày 21/12/2026. Người dùng chọn chuyển sang Aiven PostgreSQL free, bắt buộc không phát sinh chi phí, thay vì giữ MySQL bằng plan trả phí hoặc đổi nhà cung cấp. Quyết định áp dụng cho cả local và production; không duy trì ứng dụng hỗ trợ hai engine lâu dài.

Cho phép một cửa sổ bảo trì có thời lượng xác định qua diễn tập để chuyển dữ liệu. Sao lưu toàn bộ DB ra local ngoài repository và Google Drive riêng trước khi chuyển; Cloudinary tiếp tục lưu ảnh. Xóa ngay hai bản backup của đợt chuyển đổi sau khi đã thử khôi phục, đối chiếu dữ liệu, kiểm tra các luồng ứng dụng và được người dùng xác nhận nghiệm thu. Đây là lựa chọn giữ backup tạm cho quá trình chuyển đổi, thay vì lưu trữ backup migration dài hạn.

Flyway quản lý schema PostgreSQL dựa trên schema MySQL thực tế; Hibernate chỉ validate và lịch sử migration MySQL giữ nguyên. Nếu PostgreSQL đã nhận dữ liệu mới rồi phát hiện lỗi, dừng ghi để bảo toàn/đối soát trước khi sửa tiếp hoặc quay về MySQL; chấp nhận bảo trì thêm thay vì tự quay lại bản MySQL thiếu phần ghi mới.

Giữ toàn bộ dữ liệu: bảy bảng nghiệp vụ hoạt động, các bảng Laravel cũ và history MySQL lưu riêng; history Flyway PostgreSQL bắt đầu mới. Port bốn trigger và 21 routine thay vì bỏ các đối tượng không có caller trong Java, để bảo toàn khả năng nghiệp vụ của database hiện có. Giữ quy tắc so sánh chuỗi đã quan sát; không tự chuẩn hóa hoặc gộp dữ liệu khi có khác biệt Unicode.

Nếu inventory hoặc diễn tập cho thấy giới hạn free không đáp ứng được, dừng để làm rõ phương án với người dùng; không tự nâng plan hoặc cắt giảm dữ liệu. Đã kiểm kê MySQL chỉ đọc; chưa triển khai hoặc thay đổi dữ liệu. Thông báo rõ khi hoàn thành grill và chờ người dùng chốt bắt đầu triển khai.
