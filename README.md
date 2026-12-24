# RescueNow — server

REST API của RescueNow, hệ thống hỗ trợ sự cố xe trên đường: kết nối người gặp sự cố với công ty cứu hộ, có trợ lý AI
phân loại sự cố, hướng dẫn an toàn (RAG) và ghép nối đơn vị cứu hộ.

App Android: <https://github.com/leehhieu/rescuenow-android>

Công nghệ: Java 21, Spring Boot 4.1, Spring Security (JWT), JPA, MySQL (H2 khi test), Gemini API.

## Chạy

Cần JDK 21 và MySQL 8+.

1. Tạo database (đổi `<mật_khẩu>`):
   ```sql
   CREATE DATABASE IF NOT EXISTS rescuenow CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   CREATE USER IF NOT EXISTS 'rescuenow'@'localhost' IDENTIFIED BY '<mật_khẩu>';
   GRANT ALL PRIVILEGES ON rescuenow.* TO 'rescuenow'@'localhost';
   ```
2. Tạo `.env` từ file mẫu rồi điền `DB_PASSWORD` và `JWT_SECRET` (tạo bằng `openssl rand -base64 48`):
   ```bash
   cp .env.example .env
   ```
3. Chạy trong thư mục này (`.env` được nạp theo đường dẫn tương đối):
   ```bash
   ./mvnw spring-boot:run
   ```

Swagger: <http://localhost:8080/swagger-ui.html>.

## AI

- Để trống `AI_API_KEY`: trợ lý chạy "chế độ cơ bản" bằng luật từ khoá, mọi chức năng vẫn dùng được.
- Dùng Gemini: điền cả `AI_API_KEY` và `AI_MODEL`. Có khoá mà thiếu `AI_MODEL` thì server cố ý dừng khởi động.
- Kho kiến thức ở `src/main/resources/knowledge/` do AI soạn từ khuyến cáo công khai, chỉ mang tính tham khảo; tình huống
  nguy hiểm luôn được nhắc gọi 113 / 114 / 115 trước.

## Dữ liệu demo

Server tự tạo dữ liệu mẫu khi bảng còn trống. Tất cả là dữ liệu giả lập, chỉ dùng để chạy cục bộ; **đặt
`app.seed.enabled=false` nếu triển khai thật**. Mật khẩu chung: `Demo@123`.

| Vai trò | SĐT đăng nhập |
|---|---|
| Quản trị viên | `0900000001` |
| Người dùng | `0911111111` |
| Công ty (Cứu hộ Thanh Xuân) | `0922222203` |

Các công ty còn lại dùng số `0922222201` đến `0922222210`.

## Kiểm thử

```bash
./mvnw test
```

Test dùng H2 nên không cần MySQL. Bộ đánh giá AI (`-Peval`) cần thư mục dữ liệu `../ai-eval` của repo phát triển gốc,
không nằm trong repo này; chú thích trong mã nhắc `Plan/`, `docs/` cũng trỏ tới repo đó.
