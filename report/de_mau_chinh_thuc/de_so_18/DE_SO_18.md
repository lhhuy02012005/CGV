# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 18 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: AuthenticationServiceImpl (đăng ký OTP), Redis, Kafka, VnpayPayment.callback và VnpayConfig.hashAllFields được rút gọn thành hàm tĩnh/lớp giả; HMAC-SHA512 dùng `javax.crypto` có sẵn trong JDK. Chạy `javac -encoding UTF-8 RegisterOtpExam.java && java RegisterOtpExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện **đăng ký tài khoản bằng OTP** của IdentityService:
- `initiateRegistration` chặn email/số điện thoại trùng, lưu OTP vào Redis với TTL 5 phút (key `OTP:<email>`), rồi gửi sự kiện tới Kafka topic `notification.send` để NotificationService gửi email.
- `verifyAndRegister` kiểm tra OTP.
- **Bổ sung** so với source: khóa OTP sau **5 lần nhập sai** (chống dò mã 6 chữ số).

1. **TODO 1 – initiateRegistration:**
   - Email đã có → 400; số điện thoại (nếu có) đã có → 400.
   - Lưu OTP với TTL, xóa bộ đếm sai cũ, gửi sự kiện Kafka.
2. **TODO 2 – verifyAndRegister:**
   - Không có OTP hoặc đã hết hạn → 400.
   - Sai → tăng bộ đếm: lần thứ 5 → xóa OTP, trả **429 `TOO_MANY_REQUESTS`**; các lần trước → 400.
   - Đúng → tạo tài khoản, xóa OTP và bộ đếm.
3. **TODO 3 – toResponse:** `BusinessException` → mã HTTP của `ErrorCode`; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 12 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

- Đã có tài khoản `old@cgv.vn`, số điện thoại `0901234567`.
- Thứ tự OTP sinh ra: `482915`, `730264`, `115908`. Thay cho `SecureRandom` để kết quả cố định.

**Chỉ viết các hàm TODO.**

```java
import java.util.*;

public class RegisterOtpExam {
    // ----- giả lập các lớp của IdentityService / CommonDTO (đã viết sẵn) -----
    enum ErrorCode {
        BAD_REQUEST(400), TOO_MANY_REQUESTS(429);
        final int status; ErrorCode(int s) { status = s; }
    }
    static class BusinessException extends RuntimeException {
        final ErrorCode errorCode;
        BusinessException(ErrorCode c, String m) { super(m); errorCode = c; }
    }
    record UserRegistrationRequest(String email, String phone, String fullName) { }
    record NotificationEvent(String email, String otp) { }
    record UserResponse(String email, String fullName) { }
    record ApiError(int status, String errorCode, String message) {
        @Override public String toString() { return "HTTP " + status + " {errorCode=" + errorCode + ", message=" + message + "}"; }
    }
    static long now = 0;                                              // đồng hồ giả (giây)
    static class FakeRedis {                                          // value + hạn
        final Map<String, String> v = new HashMap<>(); final Map<String, Long> exp = new HashMap<>();
        String get(String k) { Long e = exp.get(k); if (e != null && e <= now) { v.remove(k); exp.remove(k); } return v.get(k); }
        void set(String k, String val, long ttl) { v.put(k, val); exp.put(k, now + ttl); }
        long incr(String k) { long n = Long.parseLong(v.getOrDefault(k, "0")) + 1; v.put(k, String.valueOf(n)); return n; }
        void delete(String k) { v.remove(k); exp.remove(k); }
    }
    static final FakeRedis redis = new FakeRedis();
    static final Set<String> emails = new LinkedHashSet<>(), phones = new HashSet<>(); // UserRepository.existsByEmail / existsByPhone
    static final Map<String, String> pendingNames = new HashMap<>();
    static final List<NotificationEvent> kafka = new ArrayList<>();                    // topic "notification.send"
    static final Deque<String> otpSource = new ArrayDeque<>(List.of("482915", "730264", "115908")); // thay SecureRandom để đề cho ra kết quả cố định
    static final String OTP_KEY_PREFIX = "OTP:", ATTEMPT_KEY_PREFIX = "OTP_ATTEMPT:";
    static final long OTP_TTL = 300; static final int MAX_ATTEMPTS = 5;

    // TODO 1 : AuthenticationServiceImpl.initiateRegistration(request)
    // - email đã có -> BAD_REQUEST "Email đã tồn tại trong hệ thống!"
    // - phone khác null/rỗng và đã có -> BAD_REQUEST "Số điện thoại đã được đăng ký trong hệ thống!"
    // - otp = otpSource.removeFirst(); redis.set(OTP_KEY_PREFIX + email, otp, OTP_TTL); redis.delete(ATTEMPT_KEY_PREFIX + email)
    // - pendingNames.put(email, fullName); kafka.add(new NotificationEvent(email, otp))
    static void initiateRegistration(UserRegistrationRequest r) { }

    // TODO 2 : verifyAndRegister(email, otp) – source + BỔ SUNG giới hạn số lần nhập sai
    // - stored = redis.get(OTP_KEY_PREFIX + email); null -> BAD_REQUEST "Mã OTP đã hết hạn hoặc không tồn tại!"
    // - otp khác stored: n = redis.incr(ATTEMPT_KEY_PREFIX + email);
    //       n >= MAX_ATTEMPTS -> xóa OTP, ném TOO_MANY_REQUESTS "Nhập sai OTP quá 5 lần, vui lòng yêu cầu mã mới!"
    //       ngược lại       -> BAD_REQUEST "Mã OTP không chính xác!"
    // - đúng: emails.add(email); xóa OTP và bộ đếm; trả new UserResponse(email, pendingNames.get(email))
    static UserResponse verifyAndRegister(String email, String otp) { return null; }

    // TODO 3 : toResponse – BusinessException -> errorCode.status, errorCode.name(), message; còn lại -> 500 "INTERNAL_ERROR" "Lỗi hệ thống"
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r + " | kafka=" + kafka.size()); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t) + " | kafka=" + kafka.size()); }
    }
    public static void main(String[] args) {
        emails.add("old@cgv.vn"); phones.add("0901234567");
        show("1 đăng ký email đã có", () -> { initiateRegistration(new UserRegistrationRequest("old@cgv.vn", null, "A")); return "OTP sent"; });
        show("2 đăng ký trùng số điện thoại", () -> { initiateRegistration(new UserRegistrationRequest("khanh@cgv.vn", "0901234567", "Khanh")); return "OTP sent"; });
        show("3 khanh@ đăng ký (phone rỗng)", () -> { initiateRegistration(new UserRegistrationRequest("khanh@cgv.vn", " ", "Nguyễn Văn Khanh")); return "OTP sent"; });
        show("4 khanh@ nhập sai OTP", () -> verifyAndRegister("khanh@cgv.vn", "000000"));
        show("5 khanh@ nhập đúng 482915", () -> verifyAndRegister("khanh@cgv.vn", "482915"));
        show("6 khanh@ dùng lại OTP cũ", () -> verifyAndRegister("khanh@cgv.vn", "482915"));
        show("7 huy@ đăng ký", () -> { initiateRegistration(new UserRegistrationRequest("huy@cgv.vn", "0911111111", "Lê Hữu Huy")); return "OTP sent"; });
        now += 301;
        show("8 huy@ nhập đúng nhưng sau 301 giây", () -> verifyAndRegister("huy@cgv.vn", "730264"));
        show("9 vinh@ đăng ký", () -> { initiateRegistration(new UserRegistrationRequest("vinh@cgv.vn", null, "Vũ Hồng Vĩnh Khang")); return "OTP sent"; });
        for (int i = 1; i <= 4; i++) { try { verifyAndRegister("vinh@cgv.vn", "99999" + i); } catch (BusinessException ignored) { } }
        show("10 vinh@ nhập sai lần thứ 5", () -> verifyAndRegister("vinh@cgv.vn", "999995"));
        show("11 vinh@ nhập đúng sau khi bị khóa", () -> verifyAndRegister("vinh@cgv.vn", "115908"));
        show("12 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("keycloak admin token expired at http://keycloak:8080"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 đăng ký email đã có -> HTTP 400 {errorCode=BAD_REQUEST, message=Email đã tồn tại trong hệ thống!} | kafka=0
2 đăng ký trùng số điện thoại -> HTTP 400 {errorCode=BAD_REQUEST, message=Số điện thoại đã được đăng ký trong hệ thống!} | kafka=0
3 khanh@ đăng ký (phone rỗng) -> HTTP 200 OTP sent | kafka=1
4 khanh@ nhập sai OTP -> HTTP 400 {errorCode=BAD_REQUEST, message=Mã OTP không chính xác!} | kafka=1
5 khanh@ nhập đúng 482915 -> HTTP 200 UserResponse[email=khanh@cgv.vn, fullName=Nguyễn Văn Khanh] | kafka=1
6 khanh@ dùng lại OTP cũ -> HTTP 400 {errorCode=BAD_REQUEST, message=Mã OTP đã hết hạn hoặc không tồn tại!} | kafka=1
7 huy@ đăng ký -> HTTP 200 OTP sent | kafka=2
8 huy@ nhập đúng nhưng sau 301 giây -> HTTP 400 {errorCode=BAD_REQUEST, message=Mã OTP đã hết hạn hoặc không tồn tại!} | kafka=2
9 vinh@ đăng ký -> HTTP 200 OTP sent | kafka=3
10 vinh@ nhập sai lần thứ 5 -> HTTP 429 {errorCode=TOO_MANY_REQUESTS, message=Nhập sai OTP quá 5 lần, vui lòng yêu cầu mã mới!} | kafka=3
11 vinh@ nhập đúng sau khi bị khóa -> HTTP 400 {errorCode=BAD_REQUEST, message=Mã OTP đã hết hạn hoặc không tồn tại!} | kafka=3
12 lỗi bất ngờ (NullPointerException) -> HTTP 500 {errorCode=INTERNAL_ERROR, message=Lỗi hệ thống} | kafka=3
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** tích hợp bên thứ ba qua webhook, gồm xác thực chữ ký và xử lý trùng lặp. Cụ thể là IPN của VNPay.

Báo cáo (Mục 7.3) ghi: *"Payment kiểm chữ ký và dữ liệu callback VNPay, ghi sự kiện Outbox"*. README ghi: *"Return URL không thay thế IPN"*.

Theo đặc tả IPN của VNPay, server phải trả `RspCode`:

| RspCode | Ý nghĩa |
|---|---|
| `00` | Đã nhận |
| `01` | Không tìm thấy đơn |
| `02` | Đơn đã xác nhận |
| `04` | Sai số tiền |
| `97` | Sai chữ ký |

Hãy viết:
- **`buildHashData`**: chuỗi dữ liệu để ký, như `VnpayConfig.hashAllFields`. Bỏ trường rỗng, sắp tên trường tăng dần, URL-encode giá trị, nối bằng `&`.
- **`handleIpn`**, kiểm tra theo thứ tự:
  1. Chữ ký HMAC-SHA512, so **hằng thời gian**.
  2. Merchant (`vnp_TmnCode`).
  3. Giao dịch có tồn tại.
  4. Số tiền (VNPay gửi **× 100**).
  5. **Đã xử lý thì trả `02`**, không xử lý lại.
  6. Ghi trạng thái và sự kiện Outbox.

Chữ ký trong harness do "VNPay" tính sẵn (`VNPAY_SIG`). Nếu `buildHashData` sai, mọi IPN đều bị `97`.

Lưu ý: `SECRET` là khóa giả cho bài tập, không phải khóa thật.

```java
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class VnpayIpnExam {
    // ----- giả lập PaymentService (đã viết sẵn) -----
    static final String SECRET = "DEMO_HASH_SECRET_KHONG_PHAI_KHOA_THAT";
    static final String TMN_CODE = "CGVDEMO1";
    static class Payment { final String txnRef, bookingId; final long amount; String status = "PENDING"; Payment(String t, String b, long a) { txnRef = t; bookingId = b; amount = a; } }
    static final Map<String, Payment> payments = new HashMap<>();   // findByTransactionIdForUpdate
    static final List<String> outbox = new ArrayList<>();           // outbox_payment_events (event_type:aggregate)

    // VnpayConfig.hmacSHA512 (đã viết sẵn)
    static String hmacSHA512(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            StringBuilder sb = new StringBuilder();
            for (byte b : mac.doFinal(data.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    // TODO (Phần B) 1 : buildHashData(fields) – chuỗi dữ liệu để ký, như VnpayConfig.hashAllFields
    // - BỎ các trường có giá trị null hoặc rỗng
    // - sắp tên trường tăng dần (thứ tự chữ cái)
    // - mỗi cặp "ten=" + URLEncoder.encode(giaTri, UTF_8), nối bằng "&"
    static String buildHashData(Map<String, String> fields) { return null; }

    // TODO (Phần B) 2 : handleIpn(params) – trả RspCode theo đặc tả IPN của VNPay
    // 1. bỏ vnp_SecureHash, vnp_SecureHashType khỏi bản sao params; sign = hmacSHA512(SECRET, buildHashData(bản sao));
    //    so với vnp_SecureHash bằng MessageDigest.isEqual (so hằng thời gian); sai hoặc thiếu -> "97"
    // 2. vnp_TmnCode khác TMN_CODE -> "97"
    // 3. không có payment theo vnp_TxnRef -> "01"
    // 4. vnp_Amount khác String.valueOf(amount * 100) -> "04"   (VNPay gửi số tiền × 100)
    // 5. payment.status khác "PENDING" -> "02"   (đã xử lý; IPN gửi lại KHÔNG được xử lý lần 2)
    // 6. vnp_ResponseCode = "00" và vnp_TransactionStatus = "00" -> status "SUCCESS", outbox.add("PaymentCompletedEvent:" + bookingId)
    //    ngược lại -> status "FAILED", outbox.add("PaymentFailedEvent:" + bookingId)
    //    cả hai trường hợp trả "00" (đã nhận IPN thành công)
    static String handleIpn(Map<String, String> params) { return null; }

    static final Map<String, String> MESSAGE = Map.of("00", "Confirm Success", "01", "Order not found", "02", "Order already confirmed",
            "04", "Invalid amount", "97", "Invalid signature");
    static Map<String, String> ipn(String txnRef, long vnpAmount, String responseCode, String txnStatus) {
        Map<String, String> m = new HashMap<>();
        m.put("vnp_TmnCode", TMN_CODE); m.put("vnp_TxnRef", txnRef); m.put("vnp_Amount", String.valueOf(vnpAmount));
        m.put("vnp_ResponseCode", responseCode); m.put("vnp_TransactionStatus", txnStatus);
        m.put("vnp_OrderInfo", "Thanh toan ve CGV " + txnRef); m.put("vnp_BankCode", "NCB"); m.put("vnp_CardType", "");
        m.put("vnp_SecureHash", VNPAY_SIG.get(txnRef + "|" + vnpAmount + "|" + responseCode + "|" + txnStatus)); // chữ ký do VNPay tính sẵn
        return m;
    }
    // Chữ ký HMAC-SHA512 mà VNPay gửi kèm cho từng IPN của đề (VNPay tự tính ở phía họ, cùng SECRET)
    static final Map<String, String> VNPAY_SIG = Map.of(
            "TX1|18000000|00|00", "bd5429e28b5b1d8c7cffe82cd8adf6c9257901e5099e3a8126fc878e3406d600ce513eb4ab3eae5728a5f3da86d054afcbd203dcbfad67d6be180f933ac5e4da",
            "TX2|9000000|00|00", "b56869c3900063dbcdb6e648790753ed7a01ef8f61c761598f7b77705d41ed2d17d69bad4ca6526420a1e9880188dafc3dface78dd01600f07d82860599aea59",
            "TX2|100|00|00", "02139aa7c347eafa5d6e9ab0fb539c228fa93b8728bd6c63729c3c9af5176731e8bbdb1d9a1f4dba9504e82a597516b25b02043e248d7d8e3c1eaf2aedbec223",
            "TX9|100|00|00", "03e439d15b0010a15d9a6500b463bdc24e42b9e0a5f492c308303436e56f1e82c0f94dfd14849d1a409308264de7ac84a716309da356575a073345e9efbf047f",
            "TX2|9000000|24|02", "bfdc0338a71180f6028a404a5b7fcc66b1511b5776263177776ff1f054d803c0a79dee16987b852beeafe546471750ad4e98aa241511b71e2cdd72d6d755520c");
    static void show(String label, Map<String, String> params) {
        String code;
        try { code = handleIpn(params); } catch (RuntimeException e) { code = "99"; }
        Payment p = payments.get(params.get("vnp_TxnRef"));
        System.out.println(label + " -> {\"RspCode\":\"" + code + "\",\"Message\":\"" + (code == null ? "Unknown error" : MESSAGE.getOrDefault(code, "Unknown error")) + "\"}"
                + " | payment=" + (p == null ? "-" : p.status) + ", outbox=" + outbox);
    }
    public static void main(String[] args) {
        payments.put("TX1", new Payment("TX1", "BK1", 180000));
        payments.put("TX2", new Payment("TX2", "BK2", 90000));
        Map<String, String> sample = new HashMap<>(Map.of("vnp_TxnRef", "TX1", "vnp_Amount", "18000000", "vnp_OrderInfo", "Thanh toan ve CGV", "vnp_BankCode", ""));
        System.out.println("0 buildHashData -> " + buildHashData(sample));
        show("1 IPN TX1 thanh toán thành công", ipn("TX1", 18000000, "00", "00"));
        show("2 VNPay gửi lại IPN TX1", ipn("TX1", 18000000, "00", "00"));
        Map<String, String> tampered = ipn("TX2", 9000000, "00", "00"); tampered.put("vnp_Amount", "100");
        show("3 kẻ gian sửa vnp_Amount, giữ chữ ký cũ", tampered);
        show("4 chữ ký đúng nhưng số tiền lệch", ipn("TX2", 100, "00", "00"));
        show("5 TX9 không tồn tại", ipn("TX9", 100, "00", "00"));
        Map<String, String> otherShop = ipn("TX2", 9000000, "00", "00"); otherShop.put("vnp_TmnCode", "SHOPKHAC");
        show("6 IPN của merchant khác", otherShop);
        show("7 TX2 khách hủy thanh toán (mã 24)", ipn("TX2", 9000000, "24", "02"));
    }
}
```

**Kết quả cần thấy:** 8 dòng.
- Dòng 0 là chuỗi ký đã sắp xếp, đã bỏ `vnp_BankCode` rỗng.
- IPN hợp lệ → `00`, ghi `PaymentCompletedEvent`.
- IPN gửi lại → `02`, **không** ghi sự kiện thứ hai.
- Sửa số tiền mà giữ chữ ký cũ → `97`.
- Ký đúng nhưng số tiền lệch → `04`.
- Giao dịch không tồn tại → `01`.
- Merchant khác → `97`.
- Khách hủy → `00`, ghi `PaymentFailedEvent`.

```text
0 buildHashData -> vnp_Amount=18000000&vnp_OrderInfo=Thanh+toan+ve+CGV&vnp_TxnRef=TX1
1 IPN TX1 thanh toán thành công -> {"RspCode":"00","Message":"Confirm Success"} | payment=SUCCESS, outbox=[PaymentCompletedEvent:BK1]
2 VNPay gửi lại IPN TX1 -> {"RspCode":"02","Message":"Order already confirmed"} | payment=SUCCESS, outbox=[PaymentCompletedEvent:BK1]
3 kẻ gian sửa vnp_Amount, giữ chữ ký cũ -> {"RspCode":"97","Message":"Invalid signature"} | payment=PENDING, outbox=[PaymentCompletedEvent:BK1]
4 chữ ký đúng nhưng số tiền lệch -> {"RspCode":"04","Message":"Invalid amount"} | payment=PENDING, outbox=[PaymentCompletedEvent:BK1]
5 TX9 không tồn tại -> {"RspCode":"01","Message":"Order not found"} | payment=-, outbox=[PaymentCompletedEvent:BK1]
6 IPN của merchant khác -> {"RspCode":"97","Message":"Invalid signature"} | payment=PENDING, outbox=[PaymentCompletedEvent:BK1]
7 TX2 khách hủy thanh toán (mã 24) -> {"RspCode":"00","Message":"Confirm Success"} | payment=FAILED, outbox=[PaymentCompletedEvent:BK1, PaymentFailedEvent:BK2]
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
