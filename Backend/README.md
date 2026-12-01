# Backend — BlueMoon API

Backend dùng Spring Boot và Java 17 trở lên.

## Chạy trực tiếp trên Windows

Mở PowerShell trong thư mục `Backend`:

```powershell
.\mvnw.cmd spring-boot:run
```

API chạy tại `http://127.0.0.1:8080/api`. Mặc định ứng dụng dùng H2 và lưu dữ liệu
trong `Backend/data/`. Để kết nối MySQL, đặt `DB_URL`, `DB_USER` và `DB_PASSWORD`
trước khi chạy.

Chạy kiểm thử và đóng gói:

```powershell
.\mvnw.cmd clean verify
```

## Chạy bằng Docker

Để chạy cả frontend, backend và MySQL, mở PowerShell tại thư mục gốc của project
(thư mục chứa `docker-compose.yml`), sau đó chạy:

```powershell
docker compose up -d --build
docker compose ps
```

Mở `http://127.0.0.1:8080`. Backend chỉ được expose trong mạng Docker; frontend
chuyển tiếp các yêu cầu `/api` đến backend. Chi tiết cấu hình và lưu dữ liệu xem
README ở thư mục gốc.

Nếu Docker báo không kết nối được tới Docker API hoặc `dockerDesktopLinuxEngine`,
hãy mở Docker Desktop, chờ engine chạy xong rồi kiểm tra:

```powershell
docker info
```

Trên Windows, Docker Desktop cần chạy Linux containers cho cấu hình hiện tại.
Chỉ chạy lại `docker compose up -d --build` khi `docker info` trả về thông tin
server. Lỗi kết nối Docker Engine xảy ra trước bước build, không phải lỗi biên
dịch của ứng dụng.
