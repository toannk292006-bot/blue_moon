# Báo cáo Thành viên 2 — Quản lý Căn hộ, Nhân khẩu, Tạm trú/Tạm vắng & Phương tiện

> **Phạm vi phụ trách:** Nghiệp vụ cư dân (v1.0) & Phương tiện (v2.0) — Dự án **BlueMoon (Quản lý chung cư)**

---

## 1. Phân tích yêu cầu bài toán BlueMoon

### 1.1. Bối cảnh và mục tiêu bài toán
Chung cư BlueMoon (Văn Phú, Hà Nội) có nhu cầu xây dựng một ứng dụng web tiếng Việt hỗ trợ **Ban quản trị / Ban quản lý chung cư** số hóa công tác vận hành hằng ngày. Trước đây, việc lưu trữ danh sách căn hộ, nhân khẩu, hồ sơ tạm trú/tạm vắng, phương tiện và theo dõi thu phí dễ rời rạc, khó tra cứu và dễ sai sót khi tính công nợ.

Mục tiêu của hệ thống là cung cấp một không gian làm việc tập trung giúp Ban quản trị:
- Quản lý hồ sơ **căn hộ**, **nhân khẩu (cư dân)**, **biến động cư trú (tạm trú/tạm vắng)** và **phương tiện** theo từng hộ gia đình.
- Thiết lập danh mục **khoản thu**, tự động tính phí theo diện tích hoặc số lượng xe, theo dõi **công nợ**, ghi nhận **đóng góp tự nguyện** và **thống kê / xuất báo cáo**.
- Lưu trữ dữ liệu bền vững trong cơ sở dữ liệu (H2 hoặc MySQL) để sử dụng liên tục qua nhiều phiên làm việc.

### 1.2. Tác nhân sử dụng (Actors)
- **Ban quản trị / Người quản lý**: Là tác nhân duy nhất tương tác với hệ thống sau khi đăng nhập. Hiện tại các tài khoản quản trị có quyền nghiệp vụ ngang nhau (hệ thống chưa tách cổng riêng cho cư dân hay phân quyền chi tiết theo vai trò).

### 1.3. Yêu cầu chức năng tổng quát
Phạm vi phụ trách của phân hệ **Cư dân & Phương tiện** gồm 4 chức năng chính:
1. **Quản lý Căn hộ (v1.0)**: Thêm, sửa, xóa, tìm kiếm căn hộ; xem chi tiết thông tin tổng hợp của căn hộ (thành viên, phương tiện, khoản thu).
2. **Quản lý Nhân khẩu / Cư dân (v1.0)**: Thêm, sửa, xóa, tìm kiếm cư dân; liên kết mỗi cư dân với một căn hộ cụ thể.
3. **Quản lý Tạm trú / Tạm vắng — Biến động cư dân (v1.0)**: Ghi nhận, theo dõi, cập nhật và xóa hồ sơ biến động cư trú gắn với từng cư dân.
4. **Quản lý Phương tiện (v2.0)**: Đăng ký, chỉnh sửa, xóa và tra cứu xe máy/ô tô theo căn hộ, làm căn cứ tự động tính phí gửi xe hằng tháng.

*(Các phân hệ liên quan khác trong hệ thống: Quản lý tài khoản quản trị, Danh mục khoản thu, Lập phiếu thu & Thu tiền/Công nợ, Ghi nhận đóng góp tự nguyện, Báo cáo thống kê & Xuất CSV).*

### 1.4. Yêu cầu phi chức năng
- **An toàn & Xác thực**: Mật khẩu tài khoản quản trị được băm bằng `PBKDF2WithHmacSHA256` (120.000 vòng lặp, salt ngẫu nhiên 16 byte). Phiên đăng nhập sử dụng cookie `HttpOnly`, `SameSite=Strict` (hết hạn sau 30 phút); các yêu cầu ghi dữ liệu qua API được kiểm tra cùng nguồn gốc (same-origin) để phòng chống CSRF.
- **Toàn vẹn dữ liệu & Xử lý đồng thời**: Các thao tác ghi dữ liệu thực hiện trong giao dịch (`@Transactional`) kết hợp khóa tuần tự (`app_lock` với `SELECT ... FOR UPDATE`) nhằm tránh tạo trùng mã hoặc xóa nhầm dữ liệu đang được tham chiếu.
- **Khả năng sử dụng**: Giao diện web tiếng Việt phản hồi nhanh (React + Vite), hỗ trợ tìm kiếm tức thời không phân biệt hoa/thường theo chuẩn tiếng Việt và tương thích cả màn hình máy tính lẫn thiết bị di động.

---

## 2. Đặc tả chức năng chi tiết

### 2.1. Chức năng Quản lý Căn hộ (`apartments`)
- **Mục đích**: Quản lý danh mục căn hộ trong tòa nhà và thông tin chủ hộ tương ứng.
- **Dữ liệu đầu vào**:
  - `code` (Mã căn hộ, ví dụ `BM-901`): Bắt buộc, tối đa 200 ký tự, duy nhất toàn hệ thống (không phân biệt chữ hoa/thường).
  - `floor` (Tầng): Bắt buộc, số nguyên từ `1` đến `30`.
  - `area` (Diện tích, m²): Bắt buộc, số thực `> 0` và `<= 10.000`, tối đa 2 chữ số thập phân.
  - `owner` (Chủ hộ): Bắt buộc, tối đa 200 ký tự.
  - `phone` (Số điện thoại): Bắt buộc trên giao diện nhập liệu, tối đa 200 ký tự.
  - `status` (Trạng thái): Chọn một trong hai giá trị `Đang sử dụng` hoặc `Để trống`.
- **Luồng xử lý & Ràng buộc nghiệp vụ**:
  - **Xem & Tìm kiếm**: Hiển thị bảng danh sách căn hộ (mã căn hộ, chủ hộ, diện tích, tầng, điện thoại, trạng thái); hỗ trợ tìm kiếm theo từ khóa tiếng Việt.
  - **Thêm / Sửa (`POST /api/records/apartments`)**: Hệ thống kiểm tra đầy đủ trường bắt buộc, định dạng số tầng/diện tích, và gọi hàm `duplicate()` để từ chối nếu mã căn hộ trùng với căn hộ khác.
  - **Xem chi tiết căn hộ**: Khi người quản lý nhấn vào mã căn hộ trên bảng, hệ thống mở hộp thoại chi tiết liệt kê tự động: danh sách thành viên (`residents`), phương tiện đã đăng ký (`vehicles`) và các phiếu thu của căn hộ trong kỳ đang chọn (`invoices`).
  - **Xóa (`DELETE /api/records/apartments/{id}`)**: Kiểm tra toàn bộ dữ liệu liên quan (`residents`, `vehicles`, `invoices`, `payments`). Nếu căn hộ đang được tham chiếu bởi ít nhất một bản ghi khác, hệ thống chặn xóa và trả thông báo lỗi `"Dữ liệu đang được sử dụng, không thể xóa"`.

---

### 2.2. Chức năng Quản lý Nhân khẩu / Cư dân (`residents`)
- **Mục đích**: Lưu trữ hồ sơ nhân khẩu và gắn kết từng cư dân vào căn hộ đang sinh sống.
- **Dữ liệu đầu vào**:
  - `name` (Họ và tên): Bắt buộc, tối đa 200 ký tự.
  - `apartmentId` (Căn hộ): Bắt buộc, phải là căn hộ đang tồn tại trong hệ thống.
  - `dob` (Ngày sinh): Bắt buộc, định dạng ngày hợp lệ (`YYYY-MM-DD`) và không được lớn hơn ngày hiện tại.
  - `gender` (Giới tính): Chọn `Nam`, `Nữ` hoặc `Khác`.
  - `identity` (Số CCCD / Giấy khai sinh): Bắt buộc, tối đa 200 ký tự, duy nhất toàn hệ thống (không phân biệt chữ hoa/thường).
  - `phone` (Số điện thoại): Không bắt buộc, tối đa 200 ký tự.
  - `relation` (Quan hệ với chủ hộ): Chọn `Chủ hộ`, `Vợ / Chồng`, `Con`, `Cha / Mẹ`, `Anh / Chị / Em` hoặc `Khác`.
- **Luồng xử lý & Ràng buộc nghiệp vụ**:
  - **Xem & Tìm kiếm**: Hiển thị họ tên, số điện thoại, mã căn hộ, ngày sinh, giới tính, số giấy tờ, quan hệ với chủ hộ; hỗ trợ tìm kiếm theo thông tin cư dân hoặc mã căn hộ.
  - **Thêm / Sửa (`POST /api/records/residents`)**: Xác thực căn hộ liên kết tồn tại (`get("apartments", apartmentId)`), kiểm tra ngày sinh hợp lệ và kiểm tra không trùng số giấy tờ (`identity`).
  - **Xóa (`DELETE /api/records/residents/{id}`)**: Chặn xóa nếu cư dân đang có hồ sơ biến động (`movements`) tham chiếu tới.

---

### 2.3. Chức năng Quản lý Tạm trú / Tạm vắng — Biến động cư dân (`movements`)
- **Mục đích**: Ghi nhận và theo dõi lịch sử tạm trú, tạm vắng và các biến động nhân khẩu của cư dân.
- **Dữ liệu đầu vào**:
  - `residentId` (Cư dân): Bắt buộc, phải là cư dân đang tồn tại trong hệ thống (giao diện hiển thị kèm mã căn hộ để dễ chọn).
  - `type` (Loại biến động): Bắt buộc, thuộc một trong các giá trị: `Tạm trú`, `Tạm vắng`, `Chuyển đến`, `Chuyển đi`, `Khai sinh`, `Khai tử`.
  - `from` (Ngày bắt đầu): Bắt buộc, định dạng ngày hợp lệ.
  - `to` (Ngày kết thúc / xác nhận): Bắt buộc, định dạng ngày hợp lệ và phải lớn hơn hoặc bằng ngày bắt đầu (`to >= from`).
  - `note` (Địa chỉ / Lý do / Ghi chú): Bắt buộc.
- **Luồng xử lý & Ràng buộc nghiệp vụ**:
  - **Xem & Tìm kiếm**: Hiển thị tên cư dân, mã căn hộ, loại biến động (gắn nhãn màu phân biệt), từ ngày, đến ngày và ghi chú; hỗ trợ tìm kiếm theo tên cư dân, mã căn hộ hoặc nội dung ghi chú.
  - **Thêm / Sửa (`POST /api/records/movements`)**: Kiểm tra cư dân tồn tại (`get("residents", residentId)`), kiểm tra loại biến động hợp lệ và từ chối lưu nếu ngày kết thúc trước ngày bắt đầu (`"Ngày kết thúc phải sau hoặc bằng ngày bắt đầu"`).
  - **Xóa (`DELETE /api/records/movements/{id}`)**: Cho phép xóa hồ sơ biến động khi không còn nhu cầu lưu trữ.

---

### 2.4. Chức năng Quản lý Phương tiện (`vehicles` — v2.0)
- **Mục đích**: Quản lý danh sách xe máy, ô tô đăng ký theo từng căn hộ và cung cấp số lượng xe chính xác để lập phiếu thu phí gửi xe hằng tháng.
- **Dữ liệu đầu vào**:
  - `plate` (Biển số xe): Bắt buộc, tối đa 200 ký tự, duy nhất toàn hệ thống (không phân biệt chữ hoa/thường).
  - `type` (Loại phương tiện): Bắt buộc, nhận giá trị `motorbike` (Xe máy) hoặc `car` (Ô tô).
  - `apartmentId` (Căn hộ): Bắt buộc, phải là căn hộ đang tồn tại trong hệ thống.
- **Luồng xử lý & Ràng buộc nghiệp vụ**:
  - **Xem & Tìm kiếm**: Hiển thị biển số, loại xe, mã căn hộ, tên chủ hộ và mức phí gửi xe/tháng tham chiếu từ danh mục khoản thu (`fees`). Hỗ trợ tìm kiếm nhanh theo biển số, mã căn hộ hoặc tên chủ hộ.
  - **Thêm / Sửa (`POST /api/records/vehicles`)**: Xác thực căn hộ tồn tại, kiểm tra loại xe hợp lệ và kiểm tra trùng biển số (`duplicate()`).
  - **Xóa (`DELETE /api/records/vehicles/{id}`)**: Xóa đăng ký phương tiện khỏi căn hộ.

---

### 2.5. Tổng hợp API phục vụ 4 chức năng

| Phương thức | Đường dẫn | Chức năng |
| :--- | :--- | :--- |
| `GET` | `/api/data` | Tải toàn bộ danh sách `apartments`, `residents`, `vehicles`, `movements` (và các nhóm dữ liệu khác) sau khi đăng nhập |
| `POST` | `/api/records/{kind}` | Thêm mới hoặc cập nhật bản ghi (`kind` thuộc `apartments`, `residents`, `vehicles`, `movements`); có `id` để cập nhật |
| `DELETE` | `/api/records/{kind}/{id}` | Xóa bản ghi theo `id`; tự động từ chối (`400`) nếu đang có dữ liệu khác tham chiếu |

---

## 3. Dữ liệu thử nghiệm & Minh họa (Chèn ảnh chụp màn hình tại đây)

- **Căn hộ mới**: Mã `BM-901`, Tầng `9`, Diện tích `75` m², Chủ hộ `...`, Trạng thái `Đang sử dụng`.
- **Cư dân mới**: Liên kết căn hộ `BM-901`, kiểm tra modal chi tiết căn hộ.
- **Hồ sơ tạm trú / tạm vắng**: Gắn với cư dân mới, kiểm tra ràng buộc ngày kết thúc `>=` ngày bắt đầu.
- **Phương tiện mới**: 1 xe máy + 1 ô tô gắn với căn hộ `BM-901`, kiểm tra trùng biển số và tìm kiếm nhanh.
