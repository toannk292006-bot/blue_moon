package vn.bluemoon;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:bluemoon-tests;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password="
})
class ApplicationIntegrationTest {
    @Value("${local.server.port}") int port;
    @Autowired JdbcTemplate db;
    @Autowired Application application;
    final ObjectMapper json = new ObjectMapper();
    HttpClient client;

    @BeforeEach
    void reset() {
        db.update("DELETE FROM records");
        db.update("DELETE FROM accounts WHERE username <> 'admin'");
        application.seed();
        client = newClient();
    }

    HttpClient newClient() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).connectTimeout(Duration.ofSeconds(5)).build();
    }

    HttpRequest request(String method, String path, Map<String, Object> body) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
    }

    HttpResponse<String> call(String method, String path, Map<String, Object> body) throws Exception {
        return client.send(request(method, path, body), HttpResponse.BodyHandlers.ofString());
    }

    @SuppressWarnings("unchecked")
    Map<String, Object> body(HttpResponse<String> response) { return json.readValue(response.body(), Map.class); }

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> records(String kind) throws Exception {
        return (List<Map<String, Object>>) body(call("GET", "/api/data", null)).get(kind);
    }

    void login() throws Exception {
        var response = call("POST", "/api/login", Map.of("username", "admin", "password", "BlueMoon@123"));
        assertEquals(200, response.statusCode(), response.body());
    }

    Map<String, Object> apartment(String code) throws Exception {
        var response = call("POST", "/api/records/apartments", Map.of("code", code, "owner", "Nguyễn Kiểm Thử", "area", 80.5, "floor", 7));
        assertEquals(200, response.statusCode(), response.body());
        return body(response);
    }

    Map<String, Object> generate(String fee, String apartment, String period, Object amount) {
        return Map.of("feeId", fee, "apartmentId", apartment, "month", period, "dueDate", period + "-28", "amount", amount);
    }

    @Test
    void authenticationRegistrationPasswordChangeAndLogout() throws Exception {
        assertEquals(401, call("GET", "/api/data", null).statusCode());
        assertEquals(401, call("POST", "/api/register", Map.of("username", "tester", "fullName", "Kiểm thử", "password", "Password123")).statusCode());
        assertEquals(401, call("POST", "/api/login", Map.of("username", "admin", "password", "wrong")).statusCode());
        login();
        assertEquals("admin", body(call("GET", "/api/me", null)).get("username"));
        assertEquals(200, call("POST", "/api/register", Map.of("username", "tester", "fullName", "Kiểm thử", "password", "Password123")).statusCode());
        assertEquals(400, call("POST", "/api/register", Map.of("username", "TESTER", "fullName", "Trùng", "password", "Password123")).statusCode());
        assertEquals(200, call("POST", "/api/logout", Map.of()).statusCode());
        assertEquals(401, call("GET", "/api/me", null).statusCode());
        assertEquals(200, call("POST", "/api/login", Map.of("username", "tester", "password", "Password123")).statusCode());
        assertEquals(400, call("POST", "/api/profile", Map.of("fullName", "Mới", "oldPassword", "wrong", "password", "Changed123")).statusCode());
        assertEquals(200, call("POST", "/api/profile", Map.of("fullName", "Tên mới", "oldPassword", "Password123", "password", "Changed123")).statusCode());
        call("POST", "/api/logout", Map.of());
        assertEquals(401, call("POST", "/api/login", Map.of("username", "tester", "password", "Password123")).statusCode());
        assertEquals(200, call("POST", "/api/login", Map.of("username", "tester", "password", "Changed123")).statusCode());
        assertEquals("Tên mới", body(call("GET", "/api/me", null)).get("fullName"));
    }

    @Test
    void apartmentCrudRejectsDuplicatesAndProtectedDeletes() throws Exception {
        login();
        var created = apartment("TEST-701");
        String id = created.get("id").toString();
        assertEquals(400, call("POST", "/api/records/apartments", Map.of("code", "test-701", "owner", "Trùng", "area", 50, "floor", 5)).statusCode());
        created.put("owner", "Chủ hộ mới");
        assertEquals(200, call("POST", "/api/records/apartments", created).statusCode());
        assertTrue(records("apartments").stream().anyMatch(row -> id.equals(row.get("id")) && "Chủ hộ mới".equals(row.get("owner"))));
        assertEquals(200, call("DELETE", "/api/records/apartments/" + id, null).statusCode());
        assertEquals(404, call("DELETE", "/api/records/apartments/" + id, null).statusCode());
        assertEquals(400, call("DELETE", "/api/records/apartments/a0", null).statusCode());
        assertEquals(400, call("DELETE", "/api/records/fees/service", null).statusCode());
        assertEquals(400, call("POST", "/api/records/invoices", Map.of()).statusCode());
        assertEquals(400, call("DELETE", "/api/records/payments/x", null).statusCode());
    }

    @Test
    void residentsVehiclesAndTemporaryMovementsHaveValidatedReferences() throws Exception {
        login();
        String aid = apartment("TEST-702").get("id").toString();
        var resident = Map.<String, Object>of("name", "Cư dân thử", "apartmentId", aid, "dob", "2000-02-29", "identity", "123456789012");
        var created = call("POST", "/api/records/residents", resident);
        assertEquals(200, created.statusCode(), created.body());
        String rid = body(created).get("id").toString();
        assertEquals(400, call("POST", "/api/records/residents", resident).statusCode());
        var movement = call("POST", "/api/records/movements", Map.of("residentId", rid, "type", "Tạm vắng", "from", "2026-10-01", "to", "2026-11-01", "note", "Đi công tác"));
        assertEquals(200, movement.statusCode(), movement.body());
        assertEquals(400, call("DELETE", "/api/records/residents/" + rid, null).statusCode());
        assertEquals(200, call("DELETE", "/api/records/movements/" + body(movement).get("id"), null).statusCode());
        var vehicle = call("POST", "/api/records/vehicles", Map.of("apartmentId", aid, "plate", "29A-999.99", "type", "car"));
        assertEquals(200, vehicle.statusCode());
        assertEquals(400, call("POST", "/api/records/vehicles", Map.of("apartmentId", aid, "plate", "29a-999.99", "type", "car")).statusCode());
        assertEquals(200, call("DELETE", "/api/records/vehicles/" + body(vehicle).get("id"), null).statusCode());
        assertEquals(200, call("DELETE", "/api/records/residents/" + rid, null).statusCode());
        assertEquals(200, call("DELETE", "/api/records/apartments/" + aid, null).statusCode());
    }

    @Test
    void invalidNumericDateAndEnumInputsReturnBadRequest() throws Exception {
        login();
        for (Object value : List.of("NaN", "abc", -1, 0))
            assertEquals(400, call("POST", "/api/records/apartments", Map.of("code", "INVALID", "owner", "Test", "area", value, "floor", 5)).statusCode());
        assertEquals(400, call("POST", "/api/records/apartments", Map.of("code", "INVALID", "owner", "Test", "area", 50, "floor", 1.5)).statusCode());
        assertEquals(400, call("POST", "/api/records/residents", Map.of("name", "Test", "apartmentId", "a0", "dob", "2026-02-30", "identity", "INVALID")).statusCode());
        assertEquals(400, call("POST", "/api/records/fees", Map.of("name", "Test", "type", "Unknown", "unit", "flat", "rate", 1)).statusCode());
        assertEquals(400, call("POST", "/api/records/movements", Map.of("residentId", "r0", "type", "Tạm trú", "from", "2026-11-01", "to", "2026-10-01", "note", "Test")).statusCode());
        assertEquals(400, call("POST", "/api/invoices/generate", Map.of("feeId", "service", "month", "2026-13", "dueDate", "2026-12-28")).statusCode());
        assertEquals(404, call("POST", "/api/invoices/generate", generate("service", "missing", "2030-01", 0)).statusCode());
        assertEquals(400, call("POST", "/api/invoices/generate", generate("water", "a0", "2030-01", "bad")).statusCode());
    }

    @Test
    void invoiceGenerationUsesAreaVehicleCountsAndNoDuplicates() throws Exception {
        login();
        String aid = apartment("TEST-703").get("id").toString();
        assertEquals(1, body(call("POST", "/api/invoices/generate", generate("service", aid, "2030-01", 0))).get("count"));
        assertEquals(0, body(call("POST", "/api/invoices/generate", generate("service", aid, "2030-01", 0))).get("count"));
        var invoice = records("invoices").stream().filter(row -> aid.equals(row.get("apartmentId"))).findFirst().orElseThrow();
        assertEquals(402500, ((Number) invoice.get("amount")).intValue());
        assertEquals(0, body(call("POST", "/api/invoices/generate", generate("car", aid, "2030-01", 0))).get("count"));
        call("POST", "/api/records/vehicles", Map.of("apartmentId", aid, "type", "car", "plate", "TEST-01"));
        call("POST", "/api/records/vehicles", Map.of("apartmentId", aid, "type", "car", "plate", "TEST-02"));
        assertEquals(1, body(call("POST", "/api/invoices/generate", generate("car", aid, "2030-01", 0))).get("count"));
        var parking = records("invoices").stream().filter(row -> aid.equals(row.get("apartmentId")) && "car".equals(row.get("feeId"))).findFirst().orElseThrow();
        assertEquals(2400000, ((Number) parking.get("amount")).intValue());
    }

    @Test
    void partialPaymentAndOverpaymentMaintainExactBalances() throws Exception {
        login();
        call("POST", "/api/invoices/generate", generate("water", "a0", "2031-01", 123456));
        var invoice = records("invoices").stream().filter(row -> "2031-01".equals(row.get("month"))).findFirst().orElseThrow();
        var payment = new HashMap<String, Object>(Map.of("invoiceId", invoice.get("id"), "amount", 23456, "payer", "Nguyễn Văn An", "method", "Tiền mặt"));
        assertEquals(200, call("POST", "/api/payments", payment).statusCode());
        payment.put("amount", 100001);
        assertEquals(400, call("POST", "/api/payments", payment).statusCode());
        for (Object amount : List.of(0, -1, "NaN", 0.5)) {
            payment.put("amount", amount);
            assertEquals(400, call("POST", "/api/payments", payment).statusCode());
        }
        payment.put("amount", 100000);
        assertEquals(200, call("POST", "/api/payments", payment).statusCode());
        assertEquals(400, call("POST", "/api/payments", payment).statusCode());
        var updated = records("invoices").stream().filter(row -> invoice.get("id").equals(row.get("id"))).findFirst().orElseThrow();
        assertEquals(123456, ((Number) updated.get("paid")).intValue());
        assertEquals(2, records("payments").stream().filter(row -> invoice.get("id").equals(row.get("invoiceId"))).count());
    }

    @Test
    void concurrentGenerationAndPaymentsCannotDuplicateOrOverpay() throws Exception {
        login();
        var generate = request("POST", "/api/invoices/generate", generate("water", "a0", "2032-01", 100000));
        var first = client.sendAsync(generate, HttpResponse.BodyHandlers.ofString());
        var second = client.sendAsync(generate, HttpResponse.BodyHandlers.ofString());
        CompletableFuture.allOf(first, second).join();
        assertEquals(200, first.join().statusCode()); assertEquals(200, second.join().statusCode());
        assertEquals(1, ((Number) body(first.join()).get("count")).intValue() + ((Number) body(second.join()).get("count")).intValue());
        var invoices = records("invoices").stream().filter(row -> "2032-01".equals(row.get("month"))).toList();
        assertEquals(1, invoices.size());
        var pay = request("POST", "/api/payments", Map.of("invoiceId", invoices.get(0).get("id"), "amount", 75000, "payer", "Test", "method", "Chuyển khoản"));
        var payment1 = client.sendAsync(pay, HttpResponse.BodyHandlers.ofString());
        var payment2 = client.sendAsync(pay, HttpResponse.BodyHandlers.ofString());
        CompletableFuture.allOf(payment1, payment2).join();
        assertEquals(Set.of(200, 400), Set.of(payment1.join().statusCode(), payment2.join().statusCode()));
        var invoice = records("invoices").stream().filter(row -> invoices.get(0).get("id").equals(row.get("id"))).findFirst().orElseThrow();
        assertEquals(75000, ((Number) invoice.get("paid")).intValue());
    }

    @Test
    void voluntaryContributionsRecordReceiptsWithoutDebt() throws Exception {
        login();
        assertEquals(400, call("POST", "/api/invoices/generate", generate("charity", "a0", "2030-01", 50000)).statusCode());
        var contribution = new HashMap<String, Object>(Map.of("feeId", "charity", "apartmentId", "a0", "amount", 50000, "payer", "Nguyễn Văn An", "method", "Tiền mặt", "month", "2030-01"));
        var first = call("POST", "/api/contributions", contribution);
        assertEquals(200, first.statusCode(), first.body());
        assertNotNull(body(first).get("payment"));
        contribution.put("amount", 25000);
        assertEquals(200, call("POST", "/api/contributions", contribution).statusCode());
        var voluntary = records("invoices").stream().filter(row -> "Tự nguyện".equals(row.get("type"))).toList();
        assertEquals(2, voluntary.size());
        for (var invoice : voluntary) assertEquals(invoice.get("amount"), invoice.get("paid"));
        contribution.put("feeId", "service");
        assertEquals(400, call("POST", "/api/contributions", contribution).statusCode());
    }

    @Test
    void crossOriginWritesAreRejectedAndSessionsHaveSafeCookies() throws Exception {
        var response = call("POST", "/api/login", Map.of("username", "admin", "password", "BlueMoon@123"));
        String cookie = response.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(cookie.contains("HttpOnly")); assertTrue(cookie.contains("SameSite=Strict"));
        var crossOrigin = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/logout")).header("Origin", "https://untrusted.example").POST(HttpRequest.BodyPublishers.noBody()).build();
        assertEquals(403, client.send(crossOrigin, HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(200, call("GET", "/api/me", null).statusCode());
    }
}
