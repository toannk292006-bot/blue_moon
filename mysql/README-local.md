# Dùng MySQL cài trên máy cho BlueMoon

## 1. Khởi tạo bằng Workbench

1. Dừng backend nếu đang chạy.
2. Mở kết nối `Local instance MySQL80` bằng tài khoản `root`.
3. Chọn **File → Open SQL Script**, mở `D:\ktpm\mysql\setup-local.sql`.
4. Chạy toàn bộ script bằng **Ctrl+Shift+Enter**.
5. Kiểm tra kết quả có database `bluemoon_db` và ba bảng `accounts`, `records`, `app_lock`.

Script tạo tài khoản MySQL `bluemoon`, mật khẩu demo `bluemoon_local`, chỉ cho kết nối trên máy. Đây là tài khoản backend dùng để kết nối cơ sở dữ liệu, khác với tài khoản đăng nhập website.

Script không xóa dữ liệu. Chạy lại không đổi mật khẩu tài khoản đã tồn tại, không sửa cấu trúc bảng cũ và không tự chuyển dữ liệu H2 sang MySQL. Nếu đã có tài khoản khác mật khẩu, cần dùng thông tin kết nối đúng của tài khoản đó.

## 2. Chạy dự án với MySQL

Mở PowerShell tại `D:\ktpm` và chạy:

```powershell
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/bluemoon_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh'
$env:DB_USER = 'bluemoon'
$env:DB_PASSWORD = 'bluemoon_local'
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\run.ps1 -Mode Demo -Database MySQL
```

Mở **http://127.0.0.1:5173**. Khi các bảng tài khoản và nghiệp vụ còn trống, backend tự tạo tài khoản website **admin / BlueMoon@123** cùng dữ liệu mẫu. Mật khẩu website được backend băm bằng PBKDF2; file SQL không chèn mật khẩu dạng rõ vào bảng `accounts`.

Các file `run-web.bat` và `run-backend.bat` hiện mặc định dùng H2. Muốn dùng MySQL, chạy lệnh có `-Database MySQL` ở trên. Không cần Docker.

## 3. Kiểm tra sau khi backend khởi động

Chạy trong Workbench:

```sql
SELECT kind, COUNT(*) AS record_count
FROM bluemoon_db.records
GROUP BY kind
ORDER BY kind;

SELECT username, full_name FROM bluemoon_db.accounts;

SELECT COUNT(*) AS invalid_json_count
FROM bluemoon_db.records
WHERE NOT JSON_VALID(payload);
```

`invalid_json_count` cần bằng `0`. Sau lần khởi tạo mới, có tài khoản `admin` và các nhóm dữ liệu mẫu. Bảng `movements` không tồn tại riêng; biến động cư dân được lưu trong `records` với `kind = 'movements'` khi tạo hồ sơ đầu tiên. Các dữ liệu nghiệp vụ khác cũng được lưu dạng JSON theo thiết kế backend hiện tại.
