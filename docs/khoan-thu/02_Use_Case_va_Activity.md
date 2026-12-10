# 02. Use Case và Activity Diagram cho Luồng 2

Luồng 2 gồm hai phần: **tạo khoản thu** (định nghĩa loại phí) và **lập đợt thu** (sinh phiếu cho từng căn theo kỳ). Các hình vẽ theo đúng `Application.java` (hàm `save` nhánh `fees`, hàm `generate`, hàm `delete`) và `main.jsx` (biểu mẫu `fields.fees`, hộp thoại `generate`).

Mỗi sơ đồ có ba dạng trong thư mục `diagrams/`: mã nguồn Mermaid (`.mmd`, GitHub tự hiển thị mã trong khối bên dưới), ảnh `.png` để chèn vào báo cáo Word. Nếu muốn chỉnh, sửa file `.mmd` rồi dựng lại bằng `mmdc -i file.mmd -o file.png -s 2 -b white`.

## 1. Use Case Diagram

```mermaid
flowchart LR
  BQT["Ban quản trị"]
  CT["Công ty điện, nước, internet"]
  subgraph HT["Hệ thống quản lý thu phí BlueMoon"]
    UC1(["Thêm khoản thu"])
    UC2(["Sửa khoản thu"])
    UC3(["Xóa khoản thu chưa dùng"])
    UC4(["Lập phiếu thu theo kỳ"])
    V(["Kiểm tra dữ liệu khoản thu"])
    C(["Tính tiền theo cách tính"])
    S(["Bỏ qua phiếu đã có trong kỳ"])
    M(["Nhập số tiền thu hộ"])
  end
  BQT --- UC1
  BQT --- UC2
  BQT --- UC3
  BQT --- UC4
  UC1 -.->|include| V
  UC2 -.->|include| V
  UC4 -.->|include| C
  UC4 -.->|include| S
  M -.->|extend| UC4
  CT --- M
```

Ảnh: `diagrams/uc_luong2.png`.

Giải thích:
- Mọi use case đều yêu cầu đã đăng nhập (UC01), nên không vẽ thêm.
- *Kiểm tra dữ liệu khoản thu* chạy mỗi khi thêm hoặc sửa khoản thu.
- *Nhập số tiền thu hộ* chỉ xảy ra với khoản có cách tính "Nhập theo thông báo". Số tiền lấy từ thông báo của công ty điện, nước, internet (tác nhân ngoài hệ thống).
- *Xóa khoản thu* bị từ chối nếu đã có phiếu thu dùng khoản đó.

## 2. Activity Diagram: Tạo khoản thu

```mermaid
flowchart TD
  start((" ")) --> A1
  subgraph L1["Ban quản trị"]
    A1["Bấm Thêm khoản thu"]
    A2["Điền tên, loại, cách tính, đơn giá rồi bấm Lưu"]
    A4["Thấy khoản thu mới trong bảng"]
  end
  subgraph L2["Giao diện (React)"]
    G1["Mở hộp thoại biểu mẫu sinh từ cấu hình fields.fees"]
    G2["Gửi POST /api/records/fees"]
    G3["Nhận lỗi 400, hiện thông báo của máy chủ"]
    G4["Đóng hộp thoại, tải lại danh sách"]
  end
  subgraph L3["Máy chủ (Spring Boot)"]
    M1["Kiểm tra đăng nhập, độ dài dữ liệu; lấy khóa toàn cục"]
    D1{"Dữ liệu hợp lệ?"}
    M2["Lưu vào bảng records (kind = fees)"]
  end
  A1 --> G1 --> A2 --> G2 --> M1 --> D1
  D1 -- sai --> G3 -- sửa rồi gửi lại --> A2
  D1 -- hợp lệ --> M2 --> G4 --> A4 --> fin(((" ")))
```

Ảnh: `diagrams/activity_tao_khoan_thu.png`.

Quyết định "Dữ liệu hợp lệ?" gồm các kiểm tra theo thứ tự trong code: đủ các trường tên, loại, đơn giá, cách tính; loại thuộc {Bắt buộc, Tự nguyện, Thu hộ}; cách tính thuộc {theo diện tích, cố định, theo xe máy, theo ô tô, nhập theo thông báo}; khoản Tự nguyện bắt buộc dùng cách nhập tay; đơn giá là số nguyên không âm, tối đa 1.000 tỷ đồng; tên không trùng (không phân biệt hoa thường). Sửa khoản thu đi cùng đường này, chỉ khác là gửi kèm `id` đã có. Xóa là yêu cầu `DELETE` riêng.

## 3. Activity Diagram: Lập đợt thu

```mermaid
flowchart TD
  start((" ")) --> A1
  subgraph L1["Ban quản trị"]
    A1["Bấm Lập phiếu thu"]
    A2["Chọn khoản thu, kỳ, hạn nộp; để trống căn hộ = cả tòa nhà"]
    A3["Xem các phiếu thu vừa được lập"]
  end
  subgraph L2["Giao diện (React)"]
    G1["Mở hộp thoại lập phiếu (khoản thu, căn hộ, kỳ, hạn)"]
    G2["Gửi POST /api/invoices/generate"]
    G3["Tải lại dữ liệu, báo đã tạo N phiếu"]
    GE["Hiện lỗi: hãy dùng chức năng ghi nhận đóng góp"]
  end
  subgraph L3["Máy chủ (Spring Boot)"]
    M1["Kiểm tra đăng nhập, kỳ yyyy-MM, hạn nộp; lấy khóa toàn cục"]
    D1{"Khoản tự nguyện?"}
    M2["Lấy danh sách căn hộ (một căn hoặc tất cả)"]
    M3["Tính số tiền theo cách tính của khoản thu"]
    D2{"Đã có phiếu hoặc số tiền bằng 0?"}
    M4["Tạo phiếu thu mới (đã thu bằng 0)"]
    J(( ))
    D4{"Còn căn hộ nữa?"}
    M5["Trả về số phiếu đã tạo (count)"]
  end
  A1 --> G1 --> A2 --> G2 --> M1 --> D1
  D1 -- có --> GE -- chọn khoản khác --> A2
  D1 -- không --> M2 --> M3 --> D2
  D2 -- không --> M4 --> J
  D2 -- có, bỏ qua --> J
  J --> D4
  D4 -- còn --> M3
  D4 -- hết --> M5 --> G3 --> A3 --> fin(((" ")))
```

Ảnh: `diagrams/activity_lap_dot_thu.png`.

Điểm cần nói khi trình bày:
- Vòng lặp theo căn hộ chạy trong **một giao dịch có khóa**, nên hai người bấm lập cùng lúc không tạo phiếu trùng.
- Căn đã có phiếu cùng (khoản, căn, kỳ) hoặc tính ra 0 đồng đều bị bỏ qua lặng lẽ; kết quả chỉ cho biết số phiếu đã tạo.
- Khoản thu hộ: chọn từng căn hộ và nhập số tiền. Nếu để trống căn hộ, cùng một số tiền sẽ được lập cho mọi căn.
- Phiếu mới luôn có số đã thu bằng 0; thu tiền là chức năng riêng (`POST /api/payments`).

Lưu ý khi xem trên GitHub: Mermaid không có làn bơi (swimlane) thật, nên các làn được vẽ bằng nhóm (subgraph) và thứ tự các làn do phần mềm tự xếp. Nếu cần hình có làn đúng thứ tự Ban quản trị, Giao diện, Máy chủ để in báo cáo, dùng bản vẽ trong tài liệu "BlueMoon - Giải thích mã nguồn", Phần IX.3.
