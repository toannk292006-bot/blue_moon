# 01. Thuyết minh các loại phí BlueMoon

Số liệu và ví dụ lấy từ dữ liệu mẫu (seed) của project. Mức phí chính thức do Ban quản lý chung cư quyết định.

## 1. Nguyên tắc chung

Ban quản lý chung cư BlueMoon thu hai nhóm tiền: các khoản **phải nộp theo kỳ** (phí dịch vụ, phí quản lý, phí gửi xe, và các khoản thu hộ) và các khoản **tự nguyện theo đợt**. Hệ thống tính tiền theo **tháng** (kỳ dạng `yyyy-MM`), bằng **đồng, số nguyên**. Với mỗi cặp (khoản thu, căn hộ, kỳ), hệ thống lập đúng một phiếu thu; mỗi phiếu có thể được thu một lần hoặc nhiều lần cho đến khi đủ.

Một khoản thu được mô tả bởi ba thuộc tính: **tên**, **loại** (Bắt buộc, Tự nguyện, Thu hộ) và **cách tính** (theo diện tích, cố định, theo số xe máy, theo số ô tô, hoặc nhập theo thông báo), cùng **đơn giá**.

## 2. Các khoản thu trong dữ liệu mẫu

| Mã | Tên khoản thu | Loại | Cách tính | Đơn giá |
| --- | --- | --- | --- | --- |
| service | Phí dịch vụ chung cư | Bắt buộc | Theo diện tích | 5.000 đ/m² |
| management | Phí quản lý chung cư | Bắt buộc | Theo diện tích | 7.000 đ/m² |
| motorbike | Phí gửi xe máy | Bắt buộc | Theo số xe máy | 70.000 đ/xe |
| car | Phí gửi ô tô | Bắt buộc | Theo số ô tô | 1.200.000 đ/xe |
| charity | Quỹ vì người nghèo | Tự nguyện | Nhập theo thông báo | 0 (nhập khi đóng) |
| electricity | Thu hộ tiền điện | Thu hộ | Nhập theo thông báo | 0 (nhập khi lập) |
| water | Thu hộ tiền nước | Thu hộ | Nhập theo thông báo | 0 (nhập khi lập) |
| internet | Thu hộ internet | Thu hộ | Nhập theo thông báo | 0 (nhập khi lập) |

## 3. Phí dịch vụ và phí quản lý (tính theo diện tích)

**Số tiền = diện tích (m²) × đơn giá (đ/m²)**, làm tròn đến đồng.

Ví dụ căn 75 m²: phí dịch vụ 75 × 5.000 = 375.000 đồng; phí quản lý 75 × 7.000 = 525.000 đồng; cộng 900.000 đồng một tháng. Với 8 căn mẫu có tổng diện tích 707 m², hai khoản này cho tổng phải thu 707 × 12.000 = 8.484.000 đồng mỗi kỳ.

Đề bài nêu phí dịch vụ trong khoảng **2.500 đến 16.500 đ/m²** và phí quản lý **từ 7.000 đ/m²**, nhưng không nói quy tắc căn nào áp mức nào. Hệ thống hiện chỉ có một đơn giá cho mỗi khoản thu. Có ba cách xử lý, nhóm nên chọn và ghi rõ trong báo cáo:

| Cách | Làm thế nào | Đánh đổi |
| --- | --- | --- |
| A. Một mức đại diện | Giữ một đơn giá cho mỗi khoản, như dữ liệu mẫu | Đơn giản, nhưng không thể hiện được "khoảng" của đề |
| B. Nhiều khoản theo mức | Tạo vài khoản như "Phí dịch vụ mức 1", "mức 2", lập phiếu riêng cho từng căn | Không sửa code, nhưng phải chọn căn thủ công, dễ nhầm |
| C. Mở rộng hệ thống | Thêm mức theo tầng hoặc theo loại căn vào mô hình | Đúng đề nhất, cần sửa code và test |

Nên hỏi giảng viên quy tắc phân mức trước khi chọn.

## 4. Phí gửi xe (tính theo số xe)

Phí gửi xe máy là **70.000 đồng một xe mỗi tháng**; phí gửi ô tô là **1.200.000 đồng một xe mỗi tháng**. Số tiền bằng số xe cùng loại đã đăng ký cho căn hộ nhân với đơn giá.

Ví dụ căn có 2 xe máy và 1 ô tô: 2 × 70.000 + 1 × 1.200.000 = 1.340.000 đồng. Căn chưa đăng ký xe thuộc loại đó thì không có phiếu cho khoản này.

Đề viết giá ô tô là "1.200.000 nghìn đồng"; đây là lỗi chữ, hệ thống dùng 1.200.000 đồng. Số xe được lấy tại thời điểm lập phiếu.

## 5. Khoản thu hộ (điện, nước, internet)

Đây là các khoản Ban quản lý **thu giúp** công ty điện, nước, internet. Công ty gửi thông báo số tiền của từng hộ; Ban quản lý nhập số tiền đó khi lập phiếu (cách tính "Nhập theo thông báo", đơn giá khoản thu để 0), rồi thu như một phiếu thường, có thể thu nhiều lần.

Vì mỗi hộ một số tiền khác nhau nên phải lập theo **từng căn hộ**, không lập cả tòa một lần. Hệ thống chưa tính tiền từ chỉ số công tơ, và chưa theo dõi việc Ban quản lý chuyển tiền lại cho công ty. Đó là hạn chế nên nêu ở phần hướng phát triển.

## 6. Quỹ tự nguyện

Quỹ tự nguyện (ví dụ "Quỹ vì người nghèo") do cư dân đóng theo từng đợt, **không có mức bắt buộc và không tạo công nợ**. Khi nhận tiền, Ban quản lý chọn quỹ, căn hộ, người nộp, số tiền và hình thức; hệ thống tự tạo một phiếu đã thu đủ cùng phiếu thu, kỳ mặc định là tháng hiện tại. Vì vậy khoản tự nguyện bị chặn trong chức năng lập đợt thu, và khoản tự nguyện bắt buộc dùng cách tính nhập tay. Tổng đóng góp được thống kê riêng, không lẫn vào số còn nợ.

## 7. Làm tròn và giới hạn

Tiền dùng kiểu `BigDecimal` và làm tròn theo `HALF_UP` (từ 0,5 trở lên thì làm tròn lên). Ví dụ căn 68,55 m² với đơn giá 2.501 đ/m²: 68,55 × 2.501 = 171.443,55, được làm tròn thành 171.444 đồng. Mọi số tiền nhập vào phải là số nguyên đồng, tối đa 1.000 tỷ đồng; diện tích căn hộ tối đa 10.000 m² và tối đa hai chữ số thập phân.

## 8. Đối chiếu với kết quả kiểm thử (báo cáo kiểm thử, `docs/kiem-thu`)

Các quy tắc ở trên đã được kiểm thử trên ứng dụng chạy thật, đều đạt:

| Quy tắc trong thuyết minh | Kịch bản kiểm thử | Kết quả ghi nhận |
| --- | --- | --- |
| Phí theo diện tích = diện tích × đơn giá | TC05 | Phí quản lý 7.000 đ/m², căn BM-901 (75 m²): 525.000 đ |
| Không lập trùng (phí, căn hộ, kỳ) | TC06 | "Đã tạo 0 phiếu thu. Phiếu đã tồn tại được bỏ qua." |
| Phí gửi xe theo số xe từng loại | TC07 | 1 xe máy (70.000 đ) + 1 ô tô (1.200.000 đ): tổng tăng 1.270.000 đ |
| Quỹ tự nguyện không tạo công nợ | TC10 | Đóng góp 200.000 đ; Tổng phải thu, Đã thanh toán, Còn phải thu không đổi |
| Không thu vượt dư nợ, không thu số âm | TC09 | Bị từ chối (Backend được kiểm chứng bằng bộ 9 bài kiểm thử tự động) |

Đơn giá trong báo cáo kiểm thử (7.000; 70.000; 1.200.000) trùng với thuyết minh. Ví dụ 525.000 đ của căn 75 m² cùng cách tính ở mục 3 là một. Dữ liệu kiểm thử dùng căn BM-901, khác với căn mẫu BM-601 đến BM-608, nên số tổng trên Dashboard (ví dụ 10,28 triệu đồng) không so trực tiếp với ví dụ 8.484.000 đ ở mục 3.
