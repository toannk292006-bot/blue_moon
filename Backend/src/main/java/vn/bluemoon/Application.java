package vn.bluemoon;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;

@SpringBootApplication
@RestController
public class Application {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal MAX_MONEY = new BigDecimal("1000000000000");
    private static final Set<String> KINDS = Set.of("apartments", "residents", "fees", "invoices", "payments", "vehicles", "movements");
    private static final Set<String> FEE_TYPES = Set.of("Bắt buộc", "Tự nguyện", "Thu hộ");
    private static final Set<String> METHODS = Set.of("Tiền mặt", "Chuyển khoản");
    private final JdbcTemplate db;
    private final ObjectMapper json = new ObjectMapper();

    public Application(JdbcTemplate db) { this.db = db; }
    public static void main(String[] args) { SpringApplication.run(Application.class, args); }

    @SuppressWarnings("unchecked")
    Map<String, Object> read(String value) { return json.readValue(value, Map.class); }
    String encode(Object value) { return json.writeValueAsString(value); }
    void fail(String message) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    String str(Map<String, Object> value, String key) { return Objects.toString(value.get(key), "").trim(); }
    String password(Map<String, Object> value, String key) { return Objects.toString(value.get(key), ""); }
    LocalDate today() { return LocalDate.now(ZONE); }

    void auth(HttpSession session) {
        if (session.getAttribute("user") == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập");
    }
    void required(Map<String, Object> value, String... keys) {
        for (String key : keys) if (str(value, key).isEmpty()) fail("Thiếu thông tin: " + key);
    }
    void textLimit(Map<String, Object> value, String key, int max) {
        if (str(value, key).length() > max) fail("Thông tin " + key + " tối đa " + max + " ký tự");
    }
    BigDecimal number(Map<String, Object> value, String key) {
        try { return new BigDecimal(str(value, key)); }
        catch (NumberFormatException exception) { fail("Giá trị số không hợp lệ: " + key); return BigDecimal.ZERO; }
    }
    BigDecimal money(Map<String, Object> value, String key, boolean allowZero) {
        BigDecimal amount = number(value, key);
        if (amount.signum() < 0 || (!allowZero && amount.signum() == 0) || amount.compareTo(MAX_MONEY) > 0 || amount.stripTrailingZeros().scale() > 0)
            fail("Số tiền phải là số nguyên " + (allowZero ? "không âm" : "lớn hơn 0") + " và không vượt quá 1.000 tỷ đồng");
        return amount.setScale(0);
    }
    LocalDate date(Map<String, Object> value, String key) {
        try { return LocalDate.parse(str(value, key)); }
        catch (DateTimeParseException exception) { fail("Ngày không hợp lệ: " + key); return null; }
    }
    String month(Map<String, Object> value) {
        try { return YearMonth.parse(str(value, "month")).toString(); }
        catch (DateTimeParseException exception) { fail("Kỳ thu không hợp lệ"); return ""; }
    }
    Map<String, Object> map(Object... fields) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < fields.length; index += 2) result.put(fields[index].toString(), fields[index + 1]);
        return result;
    }
    String hash(String value, String salt) {
        PBEKeySpec key = new PBEKeySpec(value.toCharArray(), Base64.getDecoder().decode(salt), 120000, 256);
        try { return Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(key).getEncoded()); }
        catch (Exception exception) { throw new IllegalStateException(exception); }
        finally { key.clearPassword(); }
    }
    boolean passwordMatches(String value, Map<String, Object> account) {
        return MessageDigest.isEqual(hash(value, account.get("salt").toString()).getBytes(StandardCharsets.UTF_8), account.get("password_hash").toString().getBytes(StandardCharsets.UTF_8));
    }
    void user(String username, String fullName, String value) {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        String salt = Base64.getEncoder().encodeToString(bytes);
        db.update("INSERT INTO accounts(username,full_name,salt,password_hash) VALUES(?,?,?,?)", username, fullName, salt, hash(value, salt));
    }

    @PostConstruct
    void init() {
        db.execute("CREATE TABLE IF NOT EXISTS records(id VARCHAR(64) PRIMARY KEY, kind VARCHAR(30) NOT NULL, payload TEXT NOT NULL)");
        db.execute("CREATE TABLE IF NOT EXISTS accounts(username VARCHAR(80) PRIMARY KEY, full_name VARCHAR(200), salt VARCHAR(100), password_hash VARCHAR(200))");
        db.execute("CREATE TABLE IF NOT EXISTS app_lock(id INTEGER PRIMARY KEY)");
        if (db.queryForObject("SELECT COUNT(*) FROM app_lock", Integer.class) == 0) db.update("INSERT INTO app_lock(id) VALUES(1)");
        if (db.queryForObject("SELECT COUNT(*) FROM accounts", Integer.class) == 0) user("admin", "Nguyễn Minh Anh", "BlueMoon@123");
        if (db.queryForObject("SELECT COUNT(*) FROM records", Integer.class) == 0) seed();
    }

    // A database lock makes duplicate checks and balance updates atomic across requests.
    void lock() { db.queryForList("SELECT id FROM app_lock WHERE id=1 FOR UPDATE"); }
    List<Map<String, Object>> list(String kind) {
        return db.query("SELECT payload FROM records WHERE kind=? ORDER BY id", (rs, row) -> read(rs.getString(1)), kind);
    }
    Map<String, Object> get(String kind, String id) {
        var rows = db.query("SELECT payload FROM records WHERE kind=? AND id=?", (rs, row) -> read(rs.getString(1)), kind, id);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu");
        return rows.get(0);
    }
    void put(String kind, Map<String, Object> value) {
        String id = str(value, "id");
        if (id.isEmpty()) { id = UUID.randomUUID().toString(); value.put("id", id); }
        int updated = db.update("UPDATE records SET payload=? WHERE id=? AND kind=?", encode(value), id, kind);
        if (updated == 0) db.update("INSERT INTO records(id,kind,payload) VALUES(?,?,?)", id, kind, encode(value));
    }

    @PostMapping("/api/login")
    public Map<String, Object> login(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        textLimit(body, "username", 80); textLimit(body, "password", 256);
        var rows = db.queryForList("SELECT * FROM accounts WHERE username=?", str(body, "username"));
        if (rows.isEmpty() || !passwordMatches(password(body, "password"), rows.get(0))) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Tên đăng nhập hoặc mật khẩu chưa đúng");
        HttpSession previous = request.getSession(false);
        if (previous != null) previous.invalidate();
        var user = map("username", str(body, "username"), "fullName", rows.get(0).get("full_name"));
        request.getSession(true).setAttribute("user", user);
        return user;
    }
    @PostMapping("/api/register")
    @Transactional
    public Object register(@RequestBody Map<String, Object> body, HttpSession session) {
        auth(session); required(body, "username", "fullName", "password"); textLimit(body, "fullName", 200);
        if (password(body, "password").length() < 8 || password(body, "password").length() > 256) fail("Mật khẩu gồm 8–256 ký tự");
        if (!str(body, "username").matches("[A-Za-z0-9_.-]{3,80}")) fail("Tên đăng nhập gồm 3–80 chữ, số hoặc _ . -");
        lock();
        if (db.queryForObject("SELECT COUNT(*) FROM accounts WHERE LOWER(username)=LOWER(?)", Integer.class, str(body, "username")) > 0) fail("Tên đăng nhập đã tồn tại");
        user(str(body, "username"), str(body, "fullName"), password(body, "password"));
        return map("ok", true);
    }
    @GetMapping("/api/me")
    public Object me(HttpSession session) { auth(session); return session.getAttribute("user"); }
    @PostMapping("/api/logout")
    public Object logout(HttpSession session) { session.invalidate(); return map("ok", true); }
    @PostMapping("/api/profile")
    @Transactional
    @SuppressWarnings("unchecked")
    public Object profile(@RequestBody Map<String, Object> body, HttpSession session) {
        auth(session);
        var user = (Map<String, Object>) session.getAttribute("user");
        required(body, "fullName"); textLimit(body, "fullName", 200);
        if (!password(body, "password").isEmpty()) {
            if (password(body, "password").length() < 8 || password(body, "password").length() > 256) fail("Mật khẩu gồm 8–256 ký tự");
            var account = db.queryForMap("SELECT * FROM accounts WHERE username=?", user.get("username"));
            if (!passwordMatches(password(body, "oldPassword"), account)) fail("Mật khẩu hiện tại chưa đúng");
            db.update("UPDATE accounts SET password_hash=? WHERE username=?", hash(password(body, "password"), account.get("salt").toString()), user.get("username"));
        }
        db.update("UPDATE accounts SET full_name=? WHERE username=?", str(body, "fullName"), user.get("username"));
        user.put("fullName", str(body, "fullName"));
        return user;
    }
    @GetMapping("/api/data")
    public Object data(HttpSession session) {
        auth(session);
        Map<String, Object> result = new LinkedHashMap<>();
        for (String kind : KINDS) result.put(kind, list(kind));
        return result;
    }

    @PostMapping("/api/records/{kind}")
    @Transactional
    public Object save(@PathVariable String kind, @RequestBody Map<String, Object> body, HttpSession session) {
        auth(session);
        if (!KINDS.contains(kind) || Set.of("payments", "invoices").contains(kind)) fail("Loại dữ liệu không hợp lệ");
        if (encode(body).length() > 16000) fail("Dữ liệu quá dài");
        textLimit(body, "id", 64);
        for (String field : List.of("code", "owner", "name", "plate", "identity", "phone")) textLimit(body, field, 200);
        lock();
        // Explicit ids must identify an existing record, preventing cross-kind overwrites.
        if (!str(body, "id").isEmpty()) get(kind, str(body, "id"));
        switch (kind) {
            case "apartments" -> {
                required(body, "code", "owner", "area", "floor");
                BigDecimal area = number(body, "area"); BigDecimal floor = number(body, "floor");
                if (area.signum() <= 0 || area.compareTo(new BigDecimal("10000")) > 0 || area.stripTrailingZeros().scale() > 2) fail("Diện tích phải lớn hơn 0, tối đa 10.000 m² và có tối đa 2 số thập phân");
                if (floor.compareTo(BigDecimal.ONE) < 0 || floor.compareTo(new BigDecimal("30")) > 0 || floor.stripTrailingZeros().scale() > 0) fail("Tầng phải là số nguyên từ 1 đến 30");
                if (duplicate(kind, body, "code")) fail("Mã căn hộ đã tồn tại");
                body.put("area", area); body.put("floor", floor.intValue());
            }
            case "residents" -> {
                required(body, "name", "apartmentId", "dob", "identity"); get("apartments", str(body, "apartmentId"));
                if (date(body, "dob").isAfter(today())) fail("Ngày sinh không được ở tương lai");
                if (duplicate(kind, body, "identity")) fail("Số giấy tờ đã tồn tại");
            }
            case "fees" -> {
                required(body, "name", "type", "rate", "unit");
                if (!FEE_TYPES.contains(str(body, "type"))) fail("Loại khoản thu không hợp lệ");
                if (!Set.of("area", "flat", "motorbike", "car", "manual").contains(str(body, "unit"))) fail("Cách tính không hợp lệ");
                if ("Tự nguyện".equals(str(body, "type")) && !"manual".equals(str(body, "unit"))) fail("Khoản tự nguyện cần nhập số tiền đóng góp");
                body.put("rate", money(body, "rate", true));
                if (duplicate(kind, body, "name")) fail("Tên khoản thu đã tồn tại");
            }
            case "vehicles" -> {
                required(body, "plate", "apartmentId", "type"); get("apartments", str(body, "apartmentId"));
                if (!Set.of("motorbike", "car").contains(str(body, "type"))) fail("Loại xe không hợp lệ");
                if (duplicate(kind, body, "plate")) fail("Biển số đã tồn tại");
            }
            case "movements" -> {
                required(body, "residentId", "type", "from", "to", "note"); get("residents", str(body, "residentId"));
                if (!Set.of("Tạm trú", "Tạm vắng", "Chuyển đến", "Chuyển đi", "Khai sinh", "Khai tử").contains(str(body, "type"))) fail("Loại biến động không hợp lệ");
                if (date(body, "from").isAfter(date(body, "to"))) fail("Ngày kết thúc phải sau hoặc bằng ngày bắt đầu");
            }
            default -> fail("Loại dữ liệu không hợp lệ");
        }
        for (var entry : body.entrySet()) if (entry.getValue() instanceof String value) entry.setValue(value.trim());
        put(kind, body);
        return body;
    }
    boolean duplicate(String kind, Map<String, Object> body, String field) {
        return list(kind).stream().anyMatch(row -> str(row, field).equalsIgnoreCase(str(body, field)) && !str(row, "id").equals(str(body, "id")));
    }
    @DeleteMapping("/api/records/{kind}/{id}")
    @Transactional
    public Object delete(@PathVariable String kind, @PathVariable String id, HttpSession session) {
        auth(session);
        if (!KINDS.contains(kind) || Set.of("payments", "invoices").contains(kind)) fail("Không thể xóa chứng từ thu tiền");
        lock(); get(kind, id);
        String foreignKey = switch (kind) { case "apartments" -> "apartmentId"; case "residents" -> "residentId"; case "fees" -> "feeId"; default -> "__none"; };
        for (String collection : KINDS) for (var row : list(collection)) if (id.equals(str(row, foreignKey))) fail("Dữ liệu đang được sử dụng, không thể xóa");
        db.update("DELETE FROM records WHERE kind=? AND id=?", kind, id);
        return map("ok", true);
    }

    @PostMapping("/api/invoices/generate")
    @Transactional
    public Object generate(@RequestBody Map<String, Object> body, HttpSession session) {
        auth(session); required(body, "feeId", "month", "dueDate");
        String period = month(body); date(body, "dueDate");
        lock(); var fee = get("fees", str(body, "feeId"));
        if ("Tự nguyện".equals(str(fee, "type"))) fail("Dùng chức năng ghi nhận đóng góp cho khoản thu tự nguyện");
        List<Map<String, Object>> apartments = str(body, "apartmentId").isEmpty() ? list("apartments") : List.of(get("apartments", str(body, "apartmentId")));
        String unit = str(fee, "unit");
        BigDecimal manualAmount = "manual".equals(unit) ? money(body, "amount", false) : BigDecimal.ZERO;
        var invoices = list("invoices"); var vehicles = list("vehicles");
        int count = 0;
        for (var apartment : apartments) {
            boolean exists = invoices.stream().anyMatch(invoice -> str(invoice, "feeId").equals(str(fee, "id")) && str(invoice, "apartmentId").equals(str(apartment, "id")) && str(invoice, "month").equals(period));
            if (exists) continue;
            BigDecimal quantity = switch (unit) {
                case "area" -> number(apartment, "area");
                case "motorbike", "car" -> BigDecimal.valueOf(vehicles.stream().filter(vehicle -> str(apartment, "id").equals(str(vehicle, "apartmentId")) && unit.equals(str(vehicle, "type"))).count());
                default -> BigDecimal.ONE;
            };
            BigDecimal amount = "manual".equals(unit) ? manualAmount : quantity.multiply(number(fee, "rate")).setScale(0, RoundingMode.HALF_UP);
            if (amount.signum() == 0) continue;
            if (amount.compareTo(MAX_MONEY) > 0) fail("Giá trị phiếu thu vượt quá giới hạn");
            put("invoices", map("apartmentId", apartment.get("id"), "feeId", fee.get("id"), "name", fee.get("name"), "type", fee.get("type"), "month", period, "amount", amount, "paid", 0, "dueDate", str(body, "dueDate")));
            count++;
        }
        return map("count", count);
    }
    @PostMapping("/api/payments")
    @Transactional
    public Object pay(@RequestBody Map<String, Object> body, HttpSession session) {
        auth(session); required(body, "invoiceId", "amount", "payer", "method");
        BigDecimal amount = money(body, "amount", false); validatePayer(body);
        lock(); var invoice = get("invoices", str(body, "invoiceId"));
        BigDecimal balance = number(invoice, "amount").subtract(number(invoice, "paid"));
        if (amount.compareTo(balance) > 0) fail("Số tiền không được vượt quá dư nợ");
        var payment = recordPayment(invoice, amount, body, session);
        invoice.put("paid", number(invoice, "paid").add(amount)); put("invoices", invoice);
        return payment;
    }
    void validatePayer(Map<String, Object> body) {
        required(body, "payer", "method"); textLimit(body, "payer", 200);
        if (!METHODS.contains(str(body, "method"))) fail("Phương thức thanh toán không hợp lệ");
    }
    Map<String, Object> recordPayment(Map<String, Object> invoice, BigDecimal amount, Map<String, Object> body, HttpSession session) {
        var payment = map("id", UUID.randomUUID().toString(), "invoiceId", invoice.get("id"), "apartmentId", invoice.get("apartmentId"), "amount", amount,
                "payer", str(body, "payer"), "method", str(body, "method"), "date", today().toString(), "createdAt", Instant.now().toString(), "collector", ((Map<?, ?>) session.getAttribute("user")).get("username"));
        put("payments", payment); return payment;
    }
    @PostMapping("/api/contributions")
    @Transactional
    public Object contribute(@RequestBody Map<String, Object> body, HttpSession session) {
        auth(session); required(body, "feeId", "apartmentId", "amount", "payer", "method"); validatePayer(body);
        BigDecimal amount = money(body, "amount", false);
        String period = str(body, "month").isEmpty() ? YearMonth.from(today()).toString() : month(body);
        lock(); var fee = get("fees", str(body, "feeId"));
        if (!"Tự nguyện".equals(str(fee, "type"))) fail("Khoản thu này không phải đóng góp tự nguyện");
        var apartment = get("apartments", str(body, "apartmentId"));
        var invoice = map("id", UUID.randomUUID().toString(), "apartmentId", apartment.get("id"), "feeId", fee.get("id"), "name", fee.get("name"), "type", fee.get("type"),
                "month", period, "amount", amount, "paid", amount, "dueDate", today().toString(), "voluntary", true);
        put("invoices", invoice);
        var payment = recordPayment(invoice, amount, body, session);
        return map("invoice", invoice, "payment", payment);
    }

    void seed() {
        String period = YearMonth.from(today()).toString();
        String[] names = {"Nguyễn Văn An", "Trần Thị Mai", "Lê Hoàng Nam", "Phạm Thu Hà", "Đặng Minh Đức", "Vũ Ngọc Linh", "Bùi Thanh Tùng", "Đỗ Phương Anh"};
        int[] areas = {75, 90, 68, 105, 82, 75, 92, 120};
        for (int index = 0; index < names.length; index++) {
            String id = "a" + index;
            put("apartments", map("id", id, "code", "BM-" + (601 + index), "floor", 6, "area", areas[index], "owner", names[index], "phone", "090123450" + index, "status", "Đang sử dụng"));
            put("residents", map("id", "r" + index, "name", names[index], "apartmentId", id, "dob", "1990-05-15", "identity", "00109000000" + index, "gender", index % 2 == 0 ? "Nam" : "Nữ", "relation", "Chủ hộ", "phone", "090123450" + index));
            put("vehicles", map("id", "v" + index, "apartmentId", id, "type", index % 3 == 0 ? "car" : "motorbike", "plate", "30A-123.0" + index));
        }
        put("fees", map("id", "service", "name", "Phí dịch vụ chung cư", "type", "Bắt buộc", "unit", "area", "rate", 5000));
        put("fees", map("id", "management", "name", "Phí quản lý chung cư", "type", "Bắt buộc", "unit", "area", "rate", 7000));
        put("fees", map("id", "motorbike", "name", "Phí gửi xe máy", "type", "Bắt buộc", "unit", "motorbike", "rate", 70000));
        put("fees", map("id", "car", "name", "Phí gửi ô tô", "type", "Bắt buộc", "unit", "car", "rate", 1200000));
        put("fees", map("id", "charity", "name", "Quỹ vì người nghèo", "type", "Tự nguyện", "unit", "manual", "rate", 0));
        put("fees", map("id", "electricity", "name", "Thu hộ tiền điện", "type", "Thu hộ", "unit", "manual", "rate", 0));
        put("fees", map("id", "water", "name", "Thu hộ tiền nước", "type", "Thu hộ", "unit", "manual", "rate", 0));
        put("fees", map("id", "internet", "name", "Thu hộ internet", "type", "Thu hộ", "unit", "manual", "rate", 0));
        for (var apartment : list("apartments")) for (String feeId : List.of("service", "management")) {
            var fee = get("fees", feeId);
            BigDecimal amount = number(apartment, "area").multiply(number(fee, "rate"));
            String id = "inv-" + feeId + "-" + apartment.get("id") + "-" + period;
            boolean paid = Integer.parseInt(str(apartment, "id").substring(1)) < 5;
            put("invoices", map("id", id, "apartmentId", apartment.get("id"), "feeId", feeId, "name", fee.get("name"), "type", "Bắt buộc", "month", period, "amount", amount, "paid", paid ? amount : 0, "dueDate", period + "-28"));
            if (paid) put("payments", map("id", "seed-" + id, "invoiceId", id, "apartmentId", apartment.get("id"), "amount", amount, "payer", apartment.get("owner"), "method", "Chuyển khoản", "date", today().toString(), "createdAt", Instant.now().toString(), "collector", "admin"));
        }
    }
}
