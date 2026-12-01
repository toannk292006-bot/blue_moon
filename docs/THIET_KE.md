# Thiết kế và đối chiếu yêu cầu — BlueMoon

## 1. Mục tiêu và phạm vi

BlueMoon là ứng dụng web hỗ trợ ban quản lý chung cư quản lý căn hộ, nhân khẩu và thu phí. Bản triển khai gồm giao diện React/Vite, API Spring Boot chạy Java 17 trở lên và cơ sở dữ liệu H2 hoặc MySQL. Mặc định máy chủ chỉ lắng nghe trên `127.0.0.1` để chạy và trình diễn trên máy cá nhân.

Các quy định mức phí trong dữ liệu mẫu chỉ phục vụ minh họa bài tập. Người quản lý có thể tạo hoặc sửa danh mục phí theo bài toán thực tế. Phí dịch vụ và quản lý tính theo diện tích; phí phương tiện tính theo số xe đã đăng ký; khoản thu hộ và đóng góp tự nguyện nhập số tiền.

## 2. Đối chiếu yêu cầu

| Nhóm yêu cầu | Cách thực hiện trong ứng dụng | Cách kiểm tra |
| --- | --- | --- |
| Quản lý căn hộ | Danh mục căn hộ, mã, tầng, diện tích, chủ hộ, liên hệ, trạng thái | Thêm/sửa, tìm kiếm; thử mã căn hộ trùng hoặc diện tích không hợp lệ |
| Quản lý nhân khẩu | Hồ sơ cư dân liên kết với căn hộ; họ tên, ngày sinh, giấy tờ, giới tính, quan hệ với chủ hộ, điện thoại | Thêm/sửa cư dân; thử số giấy tờ trùng |
| Tạm trú/tạm vắng | Hồ sơ biến động theo cư dân, loại, thời gian và ghi chú | Tạo hồ sơ; thử ngày kết thúc trước ngày bắt đầu |
| Danh mục khoản thu | Tên, nhóm bắt buộc/tự nguyện/thu hộ, cách tính, đơn giá | Thêm hoặc sửa phí; kiểm tra cách tính và giá trị không âm |
| Phí dịch vụ và quản lý | Đơn giá nhân diện tích căn hộ | Tạo đợt thu và đối chiếu với diện tích |
| Thu tiền | Khoản phải thu theo kỳ; ghi nhận người nộp, số tiền, phương thức, người thu và thời điểm | Thu một phần, thu đủ; thử thu vượt dư nợ |
| Khoản đóng góp tự nguyện | Ghi nhận đóng góp theo hộ và khoản đóng góp | Ghi nhận số tiền tự nguyện, kiểm tra thống kê |
| Thống kê, tìm kiếm | Tổng quan thu phí, số đã thu/còn phải thu, tra cứu danh sách | Tìm theo thông tin hồ sơ, đối chiếu lịch sử thu với tổng tiền |
| Quản lý phương tiện mở rộng | Đăng ký xe theo căn hộ; xe máy hoặc ô tô | Thêm xe, thử biển số trùng |
| Phí gửi xe mở rộng | Dữ liệu mẫu 70.000 đ/xe máy/tháng và 1.200.000 đ/ô tô/tháng | Tạo đợt thu theo số lượng xe mỗi căn hộ |
| Điện/nước/internet mở rộng | Khoản thu hộ nhập số tiền theo từng căn hộ | Lập khoản thu hộ và ghi nhận thanh toán |
| Tài khoản | Đăng nhập, đăng xuất, cập nhật thông tin/mật khẩu, cấp tài khoản khi đã đăng nhập | Sai mật khẩu; truy cập API khi chưa đăng nhập; đổi mật khẩu |

Chức năng tìm kiếm và tổng hợp phục vụ tập dữ liệu bài tập; chưa có phân trang hay truy vấn phân tích chuyên biệt ở cơ sở dữ liệu. Không coi mục mở rộng là kết nối tự động với ngân hàng hoặc đơn vị cung cấp dịch vụ.

## 3. Kiến trúc

```mermaid
flowchart LR
    User[Ban quản lý] --> Browser[Trình duyệt / React]
    Browser -->|JSON / HTTP + phiên đăng nhập| Api[Spring Boot API]
    Api --> Validation[Kiểm tra dữ liệu và nghiệp vụ]
    Validation --> Jdbc[JdbcTemplate + giao dịch]
    Jdbc --> H2[(H2 tệp: bản demo)]
    Jdbc --> Mysql[(MySQL: cấu hình tùy chọn)]
```

Chỉ một cấu hình cơ sở dữ liệu hoạt động tại một thời điểm. Khi phát triển, trình duyệt mở cổng 5173 và Vite chuyển `/api` sang cổng 8080. Khi đóng gói, giao diện nằm trong Frontend/dist và API nằm trong JAR riêng. Docker chạy Nginx phục vụ giao diện và chuyển /api/ sang container backend; trình duyệt truy cập một cổng frontend.

```mermaid
sequenceDiagram
    actor Manager as Người quản lý
    participant UI as Giao diện
    participant API as API
    participant DB as Cơ sở dữ liệu
    Manager->>UI: Chọn khoản phải thu và nhập tiền
    UI->>API: POST /api/payments
    API->>API: Kiểm tra phiên và dữ liệu
    API->>DB: Giữ khóa nghiệp vụ trong giao dịch
    DB-->>API: Số tiền, số đã thu hiện tại
    API->>API: Kiểm tra tiền thu không vượt dư nợ
    API->>DB: Ghi phiếu thu và cập nhật số đã thu
    DB-->>API: Hoàn tất giao dịch
    API-->>UI: Trả phiếu thu
    UI-->>Manager: Cập nhật lịch sử và công nợ
```

## 4. Mô hình dữ liệu đang sử dụng

### Bảng vật lý

| Bảng | Cột | Ý nghĩa |
| --- | --- | --- |
| `accounts` | `username` PK, `full_name`, `salt`, `password_hash` | Tài khoản ban quản lý; lưu mật khẩu đã băm cùng salt |
| `records` | `id` PK, `kind`, `payload` | Bản ghi nghiệp vụ; `payload` chứa JSON, `kind` phân biệt loại bản ghi |
| `app_lock` | `id` PK | Một dòng khóa để tuần tự hóa các thao tác ghi có ràng buộc nghiệp vụ |

Khóa `records.id` là duy nhất trên toàn bảng. `kind` nhận một trong các giá trị `apartments`, `residents`, `fees`, `invoices`, `payments`, `vehicles`, `movements`. Backend tạo bảng khi ứng dụng khởi động.

### Các cấu trúc JSON chính

| Loại | Trường nghiệp vụ chính | Liên kết logic |
| --- | --- | --- |
| `apartments` | `id`, `code`, `floor`, `area`, `owner`, `phone`, `status` | Căn hộ |
| `residents` | `id`, `name`, `dob`, `identity`, `gender`, `relation`, `phone`, `apartmentId` | Thuộc căn hộ |
| `vehicles` | `id`, `plate`, `type`, `apartmentId` | Thuộc căn hộ |
| `movements` | `id`, `residentId`, `type`, `from`, `to`, `note` | Hồ sơ tạm trú/tạm vắng của cư dân |
| `fees` | `id`, `name`, `type`, `unit`, `rate` | Danh mục khoản thu |
| `invoices` | `id`, `apartmentId`, `feeId`, `name`, `type`, `month`, `amount`, `paid`, `dueDate`, `voluntary` nếu là đóng góp | Khoản phải thu theo hộ/kỳ hoặc bản ghi khoản đóng góp đã thu |
| `payments` | `id`, `invoiceId`, `apartmentId`, `amount`, `payer`, `method`, `date`, `createdAt`, `collector` | Phiếu thu cho khoản phải thu |

Đây là các liên kết trong JSON, chưa phải khóa ngoại của cơ sở dữ liệu. Backend kiểm tra sự tồn tại của đối tượng liên quan và ngăn xóa dữ liệu đang được dùng. Giá trị tên phí, nhóm phí và số tiền được lưu vào khoản phải thu tại lúc lập; sửa đơn giá danh mục không tự tính lại khoản đã tạo.

### Mô hình quan hệ đề xuất cho lần phát triển tiếp theo

Sơ đồ dưới đây là **đề xuất chuẩn hóa**, chưa phải các bảng đang tồn tại trong bản triển khai:

```mermaid
erDiagram
    APARTMENT ||--o{ RESIDENT : contains
    APARTMENT ||--o{ VEHICLE : registers
    RESIDENT ||--o{ RESIDENCE_MOVEMENT : has
    APARTMENT ||--o{ INVOICE : owes
    FEE ||--o{ INVOICE : defines
    INVOICE ||--o{ PAYMENT : receives
    ACCOUNT ||--o{ PAYMENT : records
```

Khi chuyển sang mô hình này cần migration dữ liệu JSON, khóa ngoại, chỉ mục tìm kiếm, ràng buộc duy nhất và kiểu `DECIMAL` cho số tiền. Không chỉ đổi hình vẽ mà giữ nguyên cách lưu hiện tại rồi gọi đó là mô hình quan hệ chuẩn hóa.

## 5. Quy tắc nghiệp vụ

- Mã căn hộ, số giấy tờ cư dân và biển số xe được kiểm tra trùng.
- Diện tích phải lớn hơn 0, tối đa 10.000 m² và có tối đa hai chữ số thập phân; tầng là số nguyên từ 1 đến 30.
- Không xóa căn hộ/cư dân/khoản thu đang có dữ liệu tham chiếu; không xóa trực tiếp chứng từ thu qua API CRUD.
- Cách tính `area`: diện tích × đơn giá; `flat`: mức cố định cho một căn hộ; `motorbike`/`car`: số xe tương ứng × đơn giá; `manual`: nhập số tiền.
- Mỗi đợt lập thu theo danh mục phí, căn hộ và kỳ tránh tạo trùng cùng một khoản phải thu.
- Đóng góp tự nguyện ghi nhận trực tiếp: số đã thu bằng số đóng góp và không sinh công nợ. API lập đợt thu từ chối khoản có loại `Tự nguyện`.
- Số thu phải dương, không lớn hơn dư nợ. Có thể thu nhiều lần; số đã thu tăng sau mỗi phiếu thu.
- Số tiền nhập là số nguyên đồng, tối đa 1.000 tỷ đồng; đơn giá được phép bằng 0. Tính phí theo diện tích dùng `BigDecimal` và làm tròn đến đồng theo `HALF_UP`.
- Thu tiền cập nhật phiếu thu và khoản phải thu trong cùng giao dịch. Backend dùng khóa trong bảng `app_lock` để tránh các thao tác đồng thời tạo trùng hoặc thu vượt dư nợ.
- Phương thức thanh toán nhận `Tiền mặt` hoặc `Chuyển khoản`; ngày và kỳ thu được kiểm tra bằng kiểu ngày tháng.
- Hồ sơ tạm trú/tạm vắng phải có cư dân, loại, thời gian và ghi chú; ngày kết thúc không được trước ngày bắt đầu.
- Tiền điện/nước/internet là thu hộ theo số tiền đã biết, chưa tính từ chỉ số công tơ.

## 6. API

Các API nghiệp vụ cần phiên đăng nhập; trình duyệt tự gửi cookie phiên. Các ví dụ dưới đây dùng đường dẫn tương đối cùng máy chủ. Lỗi dữ liệu trả về 400, chưa đăng nhập 401, không tìm thấy 404.

| Phương thức | Đường dẫn | Nội dung |
| --- | --- | --- |
| `POST` | `/api/login` | `username`, `password`; tạo phiên đăng nhập |
| `GET` | `/api/me` | Thông tin tài khoản đang đăng nhập |
| `POST` | `/api/logout` | Hủy phiên |
| `POST` | `/api/register` | `username`, `fullName`, `password`; cần đăng nhập trước |
| `POST` | `/api/profile` | `fullName`; đổi mật khẩu với `oldPassword`, `password` |
| `GET` | `/api/data` | Toàn bộ danh sách nghiệp vụ theo từng `kind` |
| `POST` | `/api/records/{kind}` | Thêm/sửa căn hộ, cư dân, phí, xe, hồ sơ tạm trú/tạm vắng; có `id` để sửa |
| `DELETE` | `/api/records/{kind}/{id}` | Xóa đối tượng khi chưa có tham chiếu |
| `POST` | `/api/invoices/generate` | `feeId`, `month`, `dueDate`; tùy chọn `apartmentId`, `amount` cho khoản nhập tay |
| `POST` | `/api/payments` | `invoiceId`, `amount`, `payer`, `method`; ghi phiếu thu |
| `POST` | `/api/contributions` | `feeId`, `apartmentId`, `amount`, `payer`, `method`, tùy chọn `month`; trả `{invoice, payment}`, không tạo công nợ |

Ví dụ lập đợt thu cho một căn hộ:

```json
{
  "feeId": "service",
  "apartmentId": "a0",
  "month": "2026-10",
  "dueDate": "2026-10-28"
}
```

Ví dụ ghi nhận thanh toán:

```json
{
  "invoiceId": "inv-service-a0-2026-10",
  "amount": 100000,
  "payer": "Nguyễn Văn An",
  "method": "Chuyển khoản"
}
```

Mã ví dụ có thể đã được thanh toán trong dữ liệu mẫu; khi thử hãy chọn một khoản còn dư nợ hoặc lập kỳ mới.

Ví dụ đóng góp tự nguyện:

```json
{
  "feeId": "charity",
  "apartmentId": "a0",
  "amount": 200000,
  "payer": "Nguyễn Văn An",
  "method": "Tiền mặt",
  "month": "2026-10"
}
```

## 7. Kiểm thử nghiệm thu thủ công

| Tình huống | Kết quả cần đạt |
| --- | --- |
| Truy cập `/api/data` khi chưa đăng nhập | Bị từ chối |
| Đăng nhập đúng/sai mật khẩu | Chỉ thông tin đúng tạo được phiên |
| Thêm căn hộ/cư dân/xe hợp lệ | Dữ liệu xuất hiện sau tải lại trang |
| Thêm mã căn hộ/giấy tờ/biển số trùng | Hiển thị lỗi và không tạo bản ghi trùng |
| Tạo đợt thu diện tích | Số tiền bằng diện tích × đơn giá |
| Tạo lại cùng phí, căn hộ, kỳ | Không phát sinh khoản thu trùng |
| Tạo đợt thu gửi xe | Số tiền đúng theo số xe từng loại |
| Thu một phần và thu phần còn lại | Số đã thu/còn nợ cập nhật đúng |
| Thu vượt dư nợ hoặc thu số âm | Bị từ chối |
| Ghi nhận đóng góp tự nguyện | Có phiếu thu, số đã thu bằng số đóng góp, không tăng công nợ |
| Xóa căn hộ đã có cư dân/chứng từ | Bị từ chối |
| Hồ sơ tạm vắng kết thúc trước bắt đầu | Bị từ chối |
| Đổi mật khẩu bằng mật khẩu cũ sai | Bị từ chối |
| Dừng và chạy lại cùng thư mục/cơ sở dữ liệu | Dữ liệu đã nhập vẫn còn |

## 8. Giới hạn và hướng phát triển

- Chưa phân quyền theo vai trò; mọi tài khoản được cấp là người quản lý có cùng quyền. Chưa có tài khoản cư dân, duyệt yêu cầu hay gửi thông báo.
- Lưu nghiệp vụ dạng JSON giúp bản demo gọn nhưng giảm khả năng ràng buộc, truy vấn và mở rộng; cần chuẩn hóa như đề xuất ở trên khi phát triển tiếp.
- Chưa có phân trang, nhật ký chỉnh sửa chi tiết, quy trình hủy/hoàn tiền, hóa đơn điện tử hoặc đối soát ngân hàng.
- Chưa tự đồng bộ đơn vị điện/nước/internet; số thu hộ do người dùng nhập.
- Số tiền được tính bằng `BigDecimal` và kiểm tra là số nguyên đồng ở máy chủ, nhưng vẫn lưu trong JSON; khi chuẩn hóa nên dùng cột `DECIMAL` và thêm ràng buộc trực tiếp ở cơ sở dữ liệu.
- Chạy mặc định trên máy cá nhân. Triển khai nhiều người dùng cần bổ sung HTTPS, quản lý bí mật, bảo vệ yêu cầu giả mạo, sao lưu và phân quyền phù hợp.
- Dữ liệu khởi tạo là dữ liệu giả để trình diễn. Tài khoản khởi tạo chỉ được tạo khi bảng tài khoản còn trống.

Tài liệu này mô tả bản triển khai và phần đề xuất riêng biệt. Nhóm nên bổ sung phân công thành viên, ảnh chụp màn hình thực tế, kết quả kiểm thử và các mục báo cáo mà giảng viên yêu cầu trước khi nộp.

