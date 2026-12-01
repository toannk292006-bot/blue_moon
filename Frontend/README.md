# Frontend — BlueMoon

React/Vite, Node.js 22.12 trở lên.

Chạy trong thư mục `Frontend`:

```powershell
npm ci
npm run dev
```

Mở `http://127.0.0.1:5173`. Chạy backend ở cổng 8080 trước khi đăng nhập.
Vite chuyển `/api` đến backend; giao diện dùng đường dẫn API tương đối.

Đóng gói và xem thử:

```powershell
npm run build
npm run preview
```

Bản build nằm trong `dist/`, không ghi vào thư mục backend.
Thư viện npm nằm trong `node_modules/` của thư mục này.

Dockerfile build giao diện và phục vụ bằng Nginx. `nginx.conf` chuyển `/api/`
đến dịch vụ `backend:8080` trong Docker Compose ở thư mục dự án.
