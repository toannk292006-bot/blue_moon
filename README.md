# BlueMoon — Quản lý chung cư

Ứng dụng web tiếng Việt cho bài tập lớn: quản lý căn hộ, cư dân, tạm trú/tạm vắng, phương tiện, khoản thu, công nợ và thu tiền. Giao diện React/Vite kết nối máy chủ Spring Boot; dữ liệu lưu trong cơ sở dữ liệu, dùng lại sau khi tắt và mở ứng dụng.

## Chạy nhanh trên Windows

1. Cài **JDK 17 trở lên** và **Node.js 22.12 trở lên**. Không cần cài Maven riêng vì có Maven Wrapper.
2. Nhấp đúp **`run-web.bat`** trong thư mục dự án. Lần chạy đầu cần Internet để tải thư viện; hai cửa sổ sẽ chạy backend và frontend riêng biệt; chờ backend khởi động xong.
3. Mở **http://127.0.0.1:5173** trong trình duyệt.
4. Đăng nhập tài khoản khởi tạo: **`admin` / `BlueMoon@123`**.

Giữ cả hai cửa sổ chạy ứng dụng mở. Nhấn `Ctrl+C` ở từng cửa sổ để dừng. Không chạy thêm một máy chủ khác trên cổng 8080 cùng lúc.

Bản chạy mặc định sử dụng **H2 dạng tệp**, không yêu cầu cài MySQL. Sau khi đã tải đủ thư viện, có thể chạy demo không có Internet. Dữ liệu được lưu tại `Backend/data/`. Đơn giá và cư dân có sẵn là **dữ liệu minh họa**; dữ liệu được khởi tạo khi cơ sở dữ liệu trống.

Script tự tìm JDK từ `JAVA_HOME`, `PATH` và một số vị trí cài đặt thông dụng. Nếu không tìm được, đặt `JAVA_HOME` đến thư mục JDK. Node.js phải có `npm`.

## Chạy cả web và MySQL bằng Docker

`Frontend/Dockerfile` build React và phục vụ giao diện bằng Nginx. `Backend/Dockerfile` kiểm thử/đóng gói API bằng Maven + **Java 17**. Hai phần chạy trong hai container riêng; Nginx chuyển `/api/` đến backend. Chỉ frontend mở cổng ra máy chủ.

Mở Docker Desktop với Linux containers, rồi chạy tại `D:\ktpm`:

```powershell
docker compose up -d --build
docker compose ps
```

Nếu lệnh báo không kết nối được Docker API hoặc `dockerDesktopLinuxEngine`,
mở Docker Desktop, đợi engine khởi động xong, rồi chạy `docker info` để xác nhận
phần Server đã sẵn sàng. Cấu hình hiện tại dành cho Linux containers. Nếu
`docker info` vẫn lỗi, Docker Engine chưa chạy nên Compose chưa thể bắt đầu build.

Truy cập **http://127.0.0.1:8080**, đăng nhập **admin / BlueMoon@123**. Lần build đầu cần Internet để tải image và thư viện. MySQL được kiểm tra sẵn sàng trước khi ứng dụng khởi động. Dữ liệu MySQL lưu trong volume `mysql_data`; cổng MySQL chỉ dùng trong mạng nội bộ Compose.

Nếu bản Java đang chạy chiếm cổng 8080, giữ nguyên bản đó và chạy Docker ở cổng khác:

```powershell
$env:APP_PORT = '8081'
docker compose up -d --build
```

Khi đó mở **http://127.0.0.1:8081**. Có thể sao chép `.env.example` thành `.env` và chỉnh cổng/mật khẩu ở đó. Tài khoản MySQL mẫu dùng cho máy phát triển. Đổi các biến mật khẩu sau khi MySQL đã khởi tạo sẽ không tự đổi mật khẩu trong cơ sở dữ liệu hiện có.

```powershell
# Xem nhật ký
docker compose logs -f frontend backend
# Dừng container; dữ liệu MySQL vẫn được giữ
docker compose down
# Kiểm tra cấu hình trước khi chạy
docker compose config --quiet
```

Docker dùng cơ sở dữ liệu riêng, không tự nhập dữ liệu H2 đang có trên máy. Thư mục `mysql/compose.yml` chỉ dành cho trường hợp chạy MySQL trong Docker nhưng chạy Java trên máy; không cần dùng nó khi chạy Compose ở thư mục gốc.

## Chạy để phát triển

Mở hai cửa sổ dòng lệnh tại thư mục dự án:

```powershell
# Cửa sổ 1: backend tại cổng 8080
.\run-backend.bat

# Cửa sổ 2: giao diện tại cổng 5173
.\run-frontend.bat
```

Mở **http://127.0.0.1:5173**. Vite chuyển các yêu cầu `/api` đến backend tại `127.0.0.1:8080`.

Các lệnh tương đương khi môi trường đã cài đầy đủ:

```powershell
cd Frontend
npm install
npm run dev
# Ở cửa sổ khác:
cd ..\Backend
.\mvnw.cmd spring-boot:run
```

## Đóng gói để nộp/chạy demo

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run.ps1 -Mode Build
```

Giao diện được tạo vào **`Frontend/dist/`**. Backend được đóng gói riêng tại **`Backend/target/bluemoon-1.0.0.jar`**, không chứa giao diện.

Chạy bản đã build bằng hai cửa sổ:

```powershell
# Cửa sổ 1
cd Backend
java -jar .\target\bluemoon-1.0.0.jar
# Cửa sổ 2 (từ thư mục dự án)
cd Frontend
npm run preview
```

Mở **http://127.0.0.1:5173**. `preview` dùng để xem thử bản build trên máy; khi triển khai dùng Docker/Nginx.

Lệnh chạy cần thực hiện từ thư mục `Backend` để dùng cùng tệp dữ liệu `Backend/data/bluemoon.mv.db`. Nếu đổi thư mục làm việc, H2 có thể tạo một tệp dữ liệu khác. Sao lưu dữ liệu bằng cách dừng ứng dụng rồi sao chép thư mục `Backend/data`.

## Sử dụng MySQL

Cần Docker Desktop đang chạy, hoặc một máy chủ MySQL có sẵn. Cấu hình Docker trong `mysql/compose.yml` dùng cơ sở dữ liệu `bluemoon_db`, tài khoản `bluemoon`, mật khẩu `bluemoon_local`; các thông tin này chỉ dành cho máy phát triển.

```powershell
docker compose -f .\mysql\compose.yml up -d
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run.ps1 -Mode Demo -Database MySQL
```

Lần đầu MySQL có thể cần một lúc để khởi tạo. Nếu backend báo chưa kết nối được, chờ MySQL sẵn sàng rồi chạy lại lệnh thứ hai. Muốn dùng máy chủ riêng, đặt biến môi trường trước khi chạy:

```powershell
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/bluemoon_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh'
$env:DB_USER = 'bluemoon'
$env:DB_PASSWORD = 'bluemoon_local'
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run.ps1 -Mode Demo -Database MySQL
```

H2 và MySQL là hai kho dữ liệu độc lập. Chuyển chế độ **không tự chuyển dữ liệu**. Máy chủ tự tạo bảng và dữ liệu mẫu nếu cơ sở dữ liệu đích còn trống. Docker giữ dữ liệu MySQL trong volume `bluemoon_data`.

## Luồng trình diễn đề xuất

1. Đăng nhập và xem số liệu tổng quan.
2. Thêm căn hộ có diện tích cụ thể, thêm cư dân và liên kết vào căn hộ đó.
3. Thêm hồ sơ tạm trú hoặc tạm vắng cho cư dân.
4. Thêm xe máy/ô tô cho căn hộ; kiểm tra danh sách và tìm kiếm.
5. Tạo đợt thu phí dịch vụ hoặc phí quản lý theo diện tích. Ví dụ căn hộ 75 m² với đơn giá 5.000 đ/m² có khoản phải thu 375.000 đ.
6. Tạo khoản thu gửi xe: xe máy 70.000 đ/xe/tháng, ô tô 1.200.000 đ/xe/tháng theo dữ liệu mẫu.
7. Ghi nhận thu một phần, sau đó phần còn lại; xem thay đổi số đã thu và công nợ. Thử nhập số tiền lớn hơn dư nợ để kiểm tra thông báo lỗi.
8. Thực hiện khoản đóng góp tự nguyện và khoản thu hộ điện/nước/internet; kiểm tra thống kê và lịch sử thu.
9. Đăng xuất, đăng nhập lại; dừng và mở lại ứng dụng để kiểm tra dữ liệu vẫn còn.

## Phạm vi và thiết kế

Tài khoản dùng cho ban quản lý chung cư. Tài khoản mới được cấp trong khi đã đăng nhập; hiện các tài khoản quản lý có cùng quyền nghiệp vụ. Chưa có cổng riêng cho cư dân hoặc phân quyền chi tiết theo vai trò.

Dữ liệu nghiệp vụ hiện lưu trong bảng **`records(id, kind, payload)`** với nội dung JSON và bảng **`accounts`** cho tài khoản; bảng kỹ thuật `app_lock` hỗ trợ xử lý các thao tác đồng thời. Đây là cách lưu trữ của bản triển khai hiện tại, **không phải mô hình quan hệ đã chuẩn hóa**. Các liên kết và ràng buộc nghiệp vụ được kiểm tra ở máy chủ; xem phân tích, sơ đồ và giới hạn trong [docs/THIET_KE.md](docs/THIET_KE.md).

Ứng dụng ghi nhận thu tiền do người quản lý nhập; chưa tích hợp ngân hàng, hóa đơn điện tử hoặc nhà cung cấp điện/nước. Các khoản thu hộ nhập số tiền theo thông báo của đơn vị cung cấp. Dữ liệu mẫu phải được thay bằng dữ liệu của nhóm trước khi sử dụng thực tế.

## Kiểm tra

```powershell
cd Frontend
npm run build
cd ..\Backend
.\mvnw.cmd test
```

Ngoài kiểm tra tự động, chạy các bước demo ở trên để kiểm tra đầy đủ giao diện và dữ liệu. Kết quả kiểm tra thực tế của phiên phát triển được ghi trong phần bàn giao; lệnh trên là hướng dẫn chạy lại.

## Cấu trúc chính

```text
Backend/          API Spring Boot, Maven Wrapper, dữ liệu H2 khi chạy
Frontend/         Giao diện React/Vite và cấu hình npm
Backend/Dockerfile   Build và chạy API Java
Frontend/Dockerfile  Build và phục vụ React bằng Nginx
docker-compose.yml  Chạy frontend, backend và MySQL riêng biệt
mysql/            Cấu hình MySQL Docker Compose
scripts/          Script PowerShell tìm JDK, cài thư viện, đóng gói/chạy
docs/             Tài liệu thiết kế và đối chiếu yêu cầu
run-web.bat       Chạy hai cửa sổ backend/frontend; mở cổng 5173
run-backend.bat   Chạy riêng backend
run-frontend.bat  Chạy riêng giao diện phát triển tại cổng 5173
```

Nếu cổng 8080/5173 đã được dùng, dừng phiên ứng dụng cũ trước khi chạy lại. Nếu quên mật khẩu sau khi đổi, không xóa dữ liệu để thử lại; giữ bản sao dữ liệu và xử lý khôi phục tài khoản riêng.
