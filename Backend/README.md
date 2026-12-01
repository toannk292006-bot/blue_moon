# Backend — BlueMoon API

Spring Boot, Java 17 trở lên, Maven Wrapper.

Chạy trong thư mục `Backend`:

```powershell
.\mvnw.cmd spring-boot:run
```

API chạy tại `http://127.0.0.1:8080/api`. Mặc định dùng H2 và lưu dữ liệu trong `data/`.
Để dùng MySQL, đặt các biến `DB_URL`, `DB_USER`, `DB_PASSWORD` trước khi chạy.

Kiểm thử và đóng gói:

```powershell
.\mvnw.cmd clean verify
java -jar .\target\bluemoon-1.0.0.jar
```

Backend không chứa giao diện. Chạy frontend riêng theo `../Frontend/README.md`.
Dockerfile trong thư mục này chỉ build API; dùng `docker compose up -d --build`
từ thư mục dự án để chạy cả frontend, backend và MySQL.
