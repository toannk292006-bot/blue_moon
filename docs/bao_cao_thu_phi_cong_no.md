# Báo cáo Thuyết minh Luồng Thu phí, Công nợ và Đóng góp Tự nguyện — Hệ thống Quản lý Chung cư BlueMoon

## 1. Tổng quan Kiến trúc và Định hướng Nghiệp vụ Tài chính

Trong công tác quản lý vận hành chung cư, phân hệ quản lý tài chính đóng vai trò trung tâm nhằm kiểm soát dòng tiền, đảm bảo tính công khai minh bạch và ghi nhận chính xác mọi nghĩa vụ thanh toán của các hộ cư dân. Hệ thống BlueMoon được kiến trúc theo mô hình Web Application hiện đại, tích hợp giao diện người dùng React/Vite với máy chủ API Spring Boot chạy trên nền tảng Java 17 trở lên, kết nối tới cơ sở dữ liệu H2 (dạng tệp cho bản trình diễn) hoặc MySQL (cho bản triển khai mở rộng). Phân hệ tài chính của BlueMoon quản lý khép kín bốn khối nghiệp vụ cốt lõi: khai báo danh mục khoản thu, phát hành đợt thu hóa đơn, ghi nhận thanh toán công nợ và tiếp nhận các khoản đóng góp tự nguyện.

Về phương thức lưu trữ, bản triển khai hiện tại của BlueMoon áp dụng mô hình lưu trữ đối tượng nghiệp vụ dưới dạng chuỗi JSON trong bảng vật lý `records(id, kind, payload)`, kết hợp cùng bảng `accounts` quản lý tài khoản người dùng Ban quản lý và bảng kỹ thuật `app_lock` để xử lý tranh chấp giao dịch đồng thời. Hệ thống đảm bảo toàn vẹn dữ liệu tài chính thông qua việc thực thi các kiểm tra ràng buộc chặt chẽ tại tầng ứng dụng Spring Boot và áp dụng cơ chế khóa giao dịch nguyên tử khi ghi nhận các phiếu thu tiền.

---

## 2. Thuyết minh Chi tiết Luồng Thu phí (Fee Collection)

Luồng thu phí quy định toàn bộ vòng đời của khoản thu, từ bước thiết lập danh mục chi phí, cấu hình công thức tính cho từng căn hộ cho đến bước phát hành các khoản phải thu theo từng kỳ kế toán.

### 2.1. Phân loại Danh mục và Phương pháp Tính phí

Hệ thống BlueMoon phân chia các khoản thu thành các nhóm quản lý rõ ràng nhằm phản ánh đúng bản chất của từng loại chi phí vận hành trong tòa nhà chung cư. Danh mục khoản thu (`fees`) lưu trữ các thuộc tính định danh bao gồm mã khoản thu (`id`), tên hiển thị (`name`), nhóm phí (`type`), đơn vị tính (`unit`) và đơn giá (`rate`). Máy chủ Spring Boot hỗ trợ bốn phương pháp tính phí chính:

| Phương pháp tính (`type`) | Cơ chế tính toán nghiệp vụ | Ví dụ minh họa / Ràng buộc dữ liệu |
| :--- | :--- | :--- |
| **Tính theo diện tích (`area`)** | Số tiền = Diện tích căn hộ × Đơn giá quy định. | Căn hộ diện tích 75 m² với đơn giá phí dịch vụ 5.000 đ/m² sinh khoản phải thu 375.000 đ. Diện tích yêu cầu lớn hơn 0 m², tối đa 10.000 m² và có tối đa 2 chữ số thập phân. |
| **Tính theo phương tiện (`motorbike` / `car`)** | Số tiền = Số lượng xe đã đăng ký của căn hộ × Đơn giá theo loại phương tiện. | Định mức xe máy 70.000 đ/xe/tháng; ô tô 1.200.000 đ/xe/tháng theo dữ liệu khởi tạo mặc định. |
| **Nhập thủ công (`manual`)** | Số tiền được nhập trực tiếp theo số liệu trên thông báo của đơn vị cung cấp dịch vụ ngoài. | Áp dụng cho các khoản thu hộ điện, nước, internet theo từng kỳ, không tính từ chỉ số công tơ trên hệ thống. |
| **Mức cố định (`flat`)** | Áp dụng một mức giá cố định đồng đều cho toàn bộ các căn hộ đăng ký nhận dịch vụ. | Phù hợp với các khoản phí an ninh hoặc vệ sinh thu theo định mức chung cho mỗi hộ gia đình. |

Tại máy chủ Backend, toàn bộ các phép tính toán số tiền được thực thi bằng kiểu dữ liệu `BigDecimal` với đơn vị tiền tệ là số nguyên đồng (VND), giới hạn giá trị tối đa là 1.000 tỷ đồng và tuân thủ quy tắc làm tròn `HALF_UP` đến đơn vị đồng. Hệ thống cho phép cấu hình đơn giá bằng 0 đ đối với các danh mục phí đặc thù.

### 2.2. Quy trình Lập Đợt thu Hóa đơn (Invoice Generation)

Đợt thu hóa đơn được Ban quản lý khởi tạo bằng cách gửi yêu cầu HTTP POST tới điểm truy cập `/api/invoices/generate`. Khi nhận được lệnh, máy chủ sẽ quét danh sách căn hộ và tự động khởi tạo các bản ghi hóa đơn (`invoices`).

Dữ liệu JSON của một bản ghi hóa đơn (`invoices`) bao gồm các thuộc tính nghiệp vụ chính:
- `id`: Mã hóa đơn định danh duy nhất (ví dụ: `inv-service-a0-2026-10`).
- `apartmentId`: Mã căn hộ chịu trách nhiệm thanh toán.
- `feeId`: Mã khoản thu tương ứng trong danh mục phí.
- `name` & `type`: Tên khoản thu và phương thức tính phí tại thời điểm lập đợt thu.
- `month`: Kỳ thu tiền (định dạng chuỗi `YYYY-MM`).
- `amount`: Tổng số tiền phải thu trong kỳ.
- `paid`: Số tiền đã thanh toán (khởi tạo bằng 0 đối với hóa đơn mới phát hành).
- `dueDate`: Hạn chót thanh toán theo quy định.

Hệ thống áp dụng nguyên tắc đóng băng dữ liệu tài chính: tên phí, nhóm phí và số tiền phải thu được ghi nhận cố định vào hóa đơn ngay tại thời điểm lập. Việc Ban quản lý điều chỉnh đơn giá trong danh mục `fees` ở thời điểm sau đó sẽ không làm thay đổi số tiền của các hóa đơn đã phát hành trước đó, giúp bảo toàn tính ổn định của sổ sách. Để ngăn ngừa sai sót, hệ thống kiểm tra ràng buộc chống trùng lặp, từ chối khởi tạo hóa đơn nếu đã tồn tại hóa đơn cùng khoản thu, cùng căn hộ trong cùng một kỳ. Các khoản thu mang tính chất "Tự nguyện" sẽ bị hệ thống tự động loại trừ khỏi tiến trình lập đợt thu tự động.

---

## 3. Thuyết minh Chi tiết Luồng Quản lý Công nợ và Thanh toán (Debt & Payment Management)

Công nợ phản ánh nghĩa vụ tài chính chưa hoàn thành của từng căn hộ đối với các hóa đơn đã được Ban quản lý phát hành. Luồng thanh toán cho phép ghi nhận các chứng từ thu tiền và cập nhật trạng thái dư nợ tức thì.

### 3.1. Cơ chế Quản lý Dư nợ và Quy tắc Ghi nhận Thu tiền

Nghĩa vụ công nợ (dư nợ còn lại) của một hóa đơn được xác định minh bạch theo công thức toán học:

$$\text{Dư nợ còn lại} = \text{amount} - \text{paid}$$

Trong đó `amount` là tổng tiền hóa đơn và `paid` là tổng số tiền đã nộp qua các phiếu thu trước đó. Quy trình thu tiền công nợ tuân thủ nghiêm ngặt ba quy tắc tài chính:
1. **Kiểm tra tính hợp lệ số tiền thu**: Số tiền thanh toán nhập vào hệ thống phải là số nguyên dương ($\text{amount}_{\text{payment}} > 0$) và không được vượt quá số dư nợ còn lại tại thời điểm thu ($\text{amount}_{\text{payment}} \le \text{amount} - \text{paid}$).
2. **Từ chối thu vượt dư nợ hoặc thu số âm**: Trong trường hợp người quản lý nhập số tiền nộp lớn hơn dư nợ còn lại hoặc nhập số tiền không hợp lệ ($\le 0$), API `/api/payments` sẽ lập tức chặn giao dịch và trả về mã lỗi HTTP `400 Bad Request`.
3. **Hỗ trợ thanh toán thành nhiều đợt**: Cư dân có thể nộp tiền công nợ thành nhiều lần cho cùng một hóa đơn. Sau mỗi lần ghi nhận thanh toán thành công, hệ thống sẽ sinh một bản ghi phiếu thu (`payments`) mới và cộng dồn số tiền nộp vào trường `paid` của hóa đơn tương ứng.

### 3.2. Quy trình Ghi nhận Thanh toán Nhiều lần và Ràng buộc Nghiệp vụ

Một phiếu thu (`payments`) được tạo lập thông qua API `POST /api/payments` chứa các trường thông tin chứng từ:
- `id`: Mã phiếu thu duy nhất do hệ thống tự động sinh.
- `invoiceId`: Mã hóa đơn gốc được thanh toán.
- `apartmentId`: Mã căn hộ thực hiện nộp tiền.
- `amount`: Số tiền nộp thực tế trong giao dịch này.
- `payer`: Họ tên người trực tiếp nộp tiền.
- `method`: Phương thức thanh toán được chấp nhận (`"Tiền mặt"` hoặc `"Chuyển khoản"`).
- `date` & `createdAt`: Thời điểm phát hành chứng từ thu.
- `collector`: Tài khoản Ban quản lý thực hiện ghi nhận phiếu thu.

Nhằm bảo đảm tính toàn vẹn và khả năng kiểm toán (audit trail), hệ thống tuyệt đối không cung cấp chức năng xóa trực tiếp các chứng từ thu tiền thông qua các API CRUD thông thường. Việc khởi tạo phiếu thu và cập nhật tăng giá trị `paid` của hóa đơn phải được đóng gói trong cùng một giao dịch cơ sở dữ liệu nguyên tử (atomic transaction).

---

## 4. Thuyết minh Chi tiết Luồng Đóng góp Tự nguyện (Voluntary Contributions)

Các khoản đóng góp tự nguyện (như quỹ từ thiện, tài trợ sự kiện, quỹ phong trào) có bản chất nghiệp vụ hoàn toàn khác với các khoản phí vận hành bắt buộc, đòi hỏi cơ chế xử lý riêng biệt để không làm sai lệch báo cáo công nợ chung.

### 4.1. Cơ chế Ghi nhận Trực tiếp không Phát sinh Công nợ

Khác với luồng thu phí thông thường phải qua bước lập hóa đơn trước rồi mới thu tiền sau, khoản đóng góp tự nguyện được tiếp nhận và quyết toán ngay tại thời điểm khai báo thông qua điểm truy cập API `POST /api/contributions`.

Dữ liệu yêu cầu gửi tới API đóng góp bao gồm: mã khoản đóng góp (`feeId`), mã căn hộ (`apartmentId`), số tiền đóng góp (`amount`), tên người đóng góp (`payer`), phương thức thanh toán (`method`) và kỳ đóng góp (`month` - tùy chọn). Khi tiếp nhận yêu cầu hợp lệ, hệ thống tự động thực thi các thao tác đồng bộ:
1. Tạo một bản ghi hóa đơn (`invoices`) mới với thuộc tính đánh dấu `voluntary: true`.
2. Khởi tạo giá trị `paid` bằng đúng giá trị `amount` ngay tại thời điểm tạo hóa đơn ($\text{paid} = \text{amount}$).
3. Tạo đồng thời bản ghi phiếu thu (`payments`) chứng nhận số tiền đã tiếp nhận.

API phản hồi về cho phía giao diện một cặp đối tượng hoàn chỉnh bao gồm `{invoice, payment}`. Vì số tiền đã nộp bằng đúng tổng số tiền hóa đơn ngay từ đầu, dư nợ của khoản đóng góp luôn bằng 0 và **tuyệt đối không làm phát sinh công nợ** trên sổ sách kế toán của căn hộ.

### 4.2. So sánh Đặc tính Nghiệp vụ giữa Thu phí Bắt buộc và Đóng góp Tự nguyện

| Tiêu chí so sánh | Luồng Thu phí Bắt buộc (Dịch vụ, Gửi xe, Quản lý) | Luồng Đóng góp Tự nguyện (Từ thiện, Vận động) |
| :--- | :--- | :--- |
| **Điểm truy cập API** | `POST /api/invoices/generate` (Lập đợt thu kỳ) | `POST /api/contributions` (Ghi nhận tức thì) |
| **Trạng thái công nợ** | Phát sinh công nợ ban đầu (`paid = 0`, dư nợ = `amount`). | Không phát sinh công nợ (`paid = amount`, dư nợ = 0). |
| **Tiến trình xử lý** | Qua 2 bước độc lập: Lập hóa đơn $\rightarrow$ Thu tiền qua `/api/payments`. | Gộp 1 bước duy nhất: Tạo hóa đơn và phiếu thu đồng thời. |
| **Xử lý đợt thu tự động** | Được hệ thống quét và tính toán tự động theo diện tích/xe. | Bị hệ thống từ chối nếu đưa vào danh sách lập đợt thu kỳ. |
| **Linh hoạt thanh toán** | Hỗ trợ chia nhỏ nộp thành nhiều lần cho tới khi hết dư nợ. | Quyết toán 100% giá trị đóng góp ngay tại thời điểm nhập. |

---

## 5. Phân tích Chi tiết Sơ đồ Tuần tự (Sequence Diagram) POST /api/payments

Giao dịch nộp tiền công nợ qua API `POST /api/payments` là một trong những tiến trình quan trọng nhất của hệ thống. Sơ đồ tuần tự thể hiện sự phối hợp chặt chẽ giữa 4 thành phần chính nhằm đảm bảo tính chính xác và an toàn cho dữ liệu tài chính.

### 5.1. Phân tích Các Thành phần Tham gia (Participants)

- **`Manager` (Người quản lý)**: Tác nhân nhân viên Ban quản lý trực tiếp thao tác trên giao diện để ghi nhận tiền thu từ cư dân.
- **`UI` (Trình duyệt / React Frontend)**: Tầng giao diện chạy tại trình duyệt người dùng, chịu trách nhiệm thu thập thông tin, kiểm tra sơ bộ định dạng và gửi yêu cầu HTTP POST.
- **`API` (Spring Boot API Backend)**: Tầng máy chủ nghiệp vụ, chịu trách nhiệm xác thực phiên làm việc, kiểm tra quy tắc công nợ và quản lý giao dịch.
- **`DB` (Cơ sở dữ liệu H2 / MySQL)**: Tầng lưu trữ dữ liệu tập trung, thực thi truy vấn thông qua `JdbcTemplate` và áp dụng khóa đồng thời.

### 5.2. Diễn giải Chi tiết Luồng Xử lý Theo Thời gian (Step-by-Step Sequence)

Tiến trình xử lý một giao dịch thanh toán `POST /api/payments` được thực thi nghiêm ngặt qua 10 bước theo trình tự thời gian:

| Bước xử lý | Luồng tương tác | Nội dung thao tác kỹ thuật và kiểm tra nghiệp vụ |
| :---: | :--- | :--- |
| **1** | `Manager` $\rightarrow$ `UI` | Người quản lý chọn hóa đơn còn dư nợ trên màn hình, nhập số tiền nộp, tên người nộp (`payer`) và phương thức (`Tiền mặt`/`Chuyển khoản`). |
| **2** | `UI` $\rightarrow$ `API` | Giao diện gửi yêu cầu HTTP POST tới `/api/payments` mang theo payload JSON chứng từ kèm cookie phiên đăng nhập (`session cookie`). |
| **3** | `API` $\rightarrow$ `API` | Backend xác thực cookie người dùng (nếu chưa đăng nhập sẽ trả về lỗi `401 Unauthorized`), sau đó validate định dạng số tiền nộp phải lớn hơn 0. |
| **4** | `API` $\rightarrow$ `DB` | Backend khởi tạo một giao dịch dữ liệu (`@Transactional`) và thực hiện câu lệnh truy vấn giữ khóa nghiệp vụ trên bảng `app_lock`. |
| **5** | `DB` $\rightarrow$ `API` | Cơ sở dữ liệu trả về thông tin bản ghi hóa đơn (`invoices`) hiện tại, bao gồm số tiền phải thu gốc (`amount`) và số tiền đã nộp trước đó (`paid`). |
| **6** | `API` $\rightarrow$ `API` | Backend tính toán dư nợ còn lại = `amount - paid`, sau đó so sánh với số tiền thu. Nếu số tiền thu vượt quá dư nợ, hệ thống lập tức rollback giao dịch và trả về lỗi `400 Bad Request`. |
| **7** | `API` $\rightarrow$ `DB` | Nếu hợp lệ, Backend ghi bản ghi phiếu thu mới (`payments`) vào bảng `records` và cập nhật dồn giá trị `paid = paid + amount_payment` cho hóa đơn (`invoices`). |
| **8** | `DB` $\rightarrow$ `API` | Cơ sở dữ liệu xác nhận commit giao dịch thành công, ghi nhận dữ liệu xuống đĩa cứng và giải phóng khóa giao dịch. |
| **9** | `API` $\rightarrow$ `UI` | Backend trả về phản hồi HTTP 200 OK kèm theo đối tượng phiếu thu (`payment`) vừa được tạo lập cho phía client. |
| **10** | `UI` $\rightarrow$ `Manager` | Giao diện React cập nhật lại danh sách lịch sử phiếu thu, tính lại số tiền công nợ còn thiếu của căn hộ và hiển thị thông báo thành công cho người quản lý. |

### 5.3. Cơ chế Khóa Giao dịch (Concurrency & Locking Mechanics)

Trong môi trường vận hành thực tế tại chung cư, nhiều nhân viên Ban quản lý có thể cùng truy cập hệ thống tại một thời điểm. Rủi ro tranh chấp dữ liệu (race condition) xảy ra khi hai nhân viên cùng thu tiền cho một hóa đơn có dư nợ 500.000 đ:
- Nhân viên A nhập nộp 300.000 đ.
- Nhân viên B nhập nộp 300.000 đ tại cùng một mili giây.

Nếu không có cơ chế khóa, cả hai luồng xử lý đều sẽ đọc ra số tiền `paid` ban đầu là 0 đ, xác định số tiền 300.000 đ $\le$ 500.000 đ là hợp lệ và ghi nhận cả hai phiếu thu. Hậu quả là hóa đơn bị ghi nhận đã thu 600.000 đ, vượt quá nghĩa vụ thực tế 100.000 đ.

Để loại bỏ hoàn toàn rủi ro này, BlueMoon sử dụng bảng kỹ thuật `app_lock` để thực hiện loại trừ tương hỗ (mutual exclusion):
- Ngay khi bắt đầu bước xử lý `POST /api/payments`, máy chủ Spring Boot thực thi truy vấn khóa dòng trên bảng `app_lock`.
- Cơ chế khóa này bắt buộc luồng xử lý của Nhân viên B phải tạm dừng (block) cho đến khi luồng của Nhân viên A hoàn tất giao dịch và giải phóng khóa.
- Sau khi Luồng A commit thành công, giá trị `paid` của hóa đơn tăng lên 300.000 đ (dư nợ còn 200.000 đ).
- Luồng B được giải phóng khóa, tiếp tục đọc lại dữ liệu hóa đơn mới nhất và phát hiện dư nợ hiện tại chỉ còn 200.000 đ. Phép kiểm tra số tiền thu 300.000 đ > 200.000 đ sẽ thất bại, hệ thống lập tức từ chối yêu cầu của Nhân viên B với lỗi 400. Nhờ đó, tính toàn vẹn dữ liệu công nợ được bảo vệ tuyệt đối.

---

## 6. Đánh giá Mô hình Dữ liệu Hiện tại và Đề xuất Chuẩn hóa Relational Schema

### 6.1. Thực trạng Lưu trữ JSON Document trong Bảng records

Bản triển khai hiện tại của BlueMoon lựa chọn giải pháp lưu trữ toàn bộ các thực thể nghiệp vụ dưới dạng văn bản JSON trong cột `payload` của duy nhất một bảng vật lý `records(id, kind, payload)`.

- **Ưu điểm**: Đạt tính linh hoạt tối đa cho giai đoạn phát triển mẫu (prototype), cho phép thay đổi cấu trúc dữ liệu căn hộ, cư dân, hóa đơn mà không phải viết các kịch bản DDL thay đổi schema cơ sở dữ liệu.
- **Hạn chế kỹ thuật**:
  - Thiếu ràng buộc khóa ngoại (Foreign Keys) ở cấp cơ sở dữ liệu để cưỡng chế mối quan hệ giữa hóa đơn (`invoices`), phiếu thu (`payments`) và căn hộ (`apartments`).
  - Không tận dụng được chỉ mục (Indexing) quan hệ chuẩn, dẫn đến hiệu năng giảm khi tập dữ liệu hóa đơn tăng lên hàng chục nghìn bản ghi.
  - Phụ thuộc hoàn toàn vào code kiểm tra của ứng dụng Java để duy trì tính nhất quán.

### 6.2. Mô hình Đề xuất Chuẩn hóa Hóa đơn — Phiếu thu

Nhằm nâng cấp hệ thống đáp ứng các dự án chung cư quy mô lớn, tài liệu thiết kế BlueMoon đã xây dựng mô hình quan hệ thực thể (ERD) chuẩn hóa sẵn sàng cho giai đoạn phát triển tiếp theo:

| Thực thể chuẩn hóa | Khóa chính / Khóa ngoại | Vai trò và Ràng buộc Dữ liệu Đề xuất |
| :--- | :--- | :--- |
| **`INVOICE` (Hóa đơn)** | `id` (PK)<br>`apartment_id` (FK)<br>`fee_id` (FK) | Lưu trữ các khoản phải thu. Bổ sung ràng buộc vật lý `CHECK (paid <= amount)` và kiểu dữ liệu `DECIMAL(15,2)` để kiểm soát chính xác dư nợ ở tầng DB. |
| **`PAYMENT` (Phiếu thu)** | `id` (PK)<br>`invoice_id` (FK)<br>`apartment_id` (FK)<br>`account_id` (FK) | Lưu trữ chi tiết các phiếu thu. Khóa ngoại `invoice_id` tham chiếu tới `INVOICE(id)` đảm bảo phiếu thu luôn phải thuộc về một hóa đơn hợp lệ. |
| **`FEE` (Danh mục khoản thu)** | `id` (PK) | Quản lý danh mục khoản phí và đơn giá. Thêm chỉ mục tra cứu theo loại phí (`type`). |
| **`ACCOUNT` (Tài khoản)** | `username` (PK) | Quản lý tài khoản Ban quản lý thực hiện lập chứng từ và ghi nhận thu tiền. |

Khi chuyển đổi từ kiến trúc JSON `records` sang mô hình quan hệ chuẩn hóa này, hệ thống sẽ thực hiện kịch bản nạp chuyển đổi dữ liệu (data migration), thiết lập chỉ mục kép trên `(apartment_id, month)` và áp dụng kiểu dữ liệu `DECIMAL` cho toàn bộ các trường tiền tệ, mang lại hiệu năng truy vấn báo cáo tài chính tối ưu và độ tin cậy tuyệt đối cho hệ thống.
