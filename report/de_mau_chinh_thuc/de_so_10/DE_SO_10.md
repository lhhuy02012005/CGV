# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 10 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis. PromotionCreateRequest (Bean Validation), PromotionServiceImpl, PromotionGrpcServiceImpl, GlobalExceptionHandler và Lua script voucher được rút gọn thành hàm tĩnh. Chạy `javac -encoding UTF-8 PromotionExam.java && java PromotionExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện chức năng **tạo mã khuyến mãi và tính tiền giảm** của MarketingService:
- `PromotionCreateRequest` kiểm dữ liệu theo các luật Bean Validation (gom **đủ** các lỗi, không dừng ở lỗi đầu tiên).
- `PromotionServiceImpl.createPromotion` chuẩn hóa mã và chặn mã trùng.
- Phép tính giảm giá trong `PromotionGrpcServiceImpl` dùng `BigDecimal`.
- `GlobalExceptionHandler` trả mã HTTP và errorCode thống nhất, không lộ chi tiết lỗi hệ thống.

1. **TODO 1 – validate:**
   - Kiểm đủ 5 luật: mã đúng regex; tên không rỗng; giá trị giảm > 0; nếu giảm theo % thì không quá 100; `validFrom` trước `validTo`.
   - Gom lỗi đúng thứ tự trên rồi ném `ValidationException`.
2. **TODO 2a – createPromotion:**
   - Validate, chuyển mã sang chữ hoa.
   - Mã đã tồn tại → `BusinessException(DUPLICATE)`.
   - `trim` tên, mặc định `minOrderValue = 0`, rồi lưu.
3. **TODO 2b – computeDiscount:**
   - Mã không có hoặc đã ngừng → 404. Đơn dưới mức tối thiểu → 400.
   - Giảm %: làm tròn HALF_UP tới đồng, chặn trần ở `maxDiscount`.
   - Giảm cố định: lấy đúng `value`.
   - Mọi loại: tiền giảm không vượt giá trị đơn.
4. **TODO 3 – toResponse:**
   - `ValidationException` → 400 "Validation failed: …".
   - `BusinessException` → mã HTTP theo `ErrorCode`.
   - Còn lại → 500 "Lỗi hệ thống", không trả thông điệp của ngoại lệ gốc.
5. Chạy chương trình và đối chiếu 11 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Kho mã có sẵn:

| code | type | value | maxDiscount | minOrder | active |
|---|---|---|---|---|---|
| WELCOME10 | PERCENT | 10 | 30000 | 0 | true |
| FIX50K | FIXED | 50000 | – | 100000 | true |
| OLD20 | PERCENT | 20 | – | 0 | **false** |

Khung mã tự chứa gồm: `ErrorCode`, `BusinessException`, `ValidationException`, fake repository và harness 11 kịch bản. **Chỉ viết các hàm TODO.**

```java
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

public class PromotionExam {
    // ----- giả lập các lớp của MarketingService / CommonDTO (đã viết sẵn) -----
    enum DiscountType { PERCENT, FIXED }
    enum ErrorCode {
        BAD_REQUEST(400), NOT_EXISTED(404), DUPLICATE(409);
        final int status; ErrorCode(int s) { status = s; }
    }
    static class BusinessException extends RuntimeException {
        final ErrorCode errorCode;
        BusinessException(ErrorCode c, String m) { super(m); errorCode = c; }
    }
    static class ValidationException extends RuntimeException { // thay cho MethodArgumentNotValidException
        final List<String> errors;
        ValidationException(List<String> errors) { super("validation"); this.errors = errors; }
    }
    record PromotionCreateRequest(String code, String name, DiscountType discountType, BigDecimal discountValue,
                                  BigDecimal maxDiscountAmount, BigDecimal minOrderValue, Instant validFrom, Instant validTo) { }
    record Promotion(String code, String name, DiscountType type, BigDecimal value, BigDecimal maxDiscount, BigDecimal minOrder, boolean active) { }
    record Quote(BigDecimal discount, BigDecimal finalAmount) { }
    record ApiError(int status, String errorCode, String message) {
        @Override public String toString() { return "HTTP " + status + " {errorCode=" + errorCode + ", message=" + message + "}"; }
    }
    // fake PromotionRepository
    static final Map<String, Promotion> promotionRepository = new LinkedHashMap<>();
    static boolean existsByCode(String code) { return promotionRepository.containsKey(code); }
    static Optional<Promotion> findByCode(String code) { return Optional.ofNullable(promotionRepository.get(code)); }
    static Promotion saveAndFlush(Promotion p) { promotionRepository.put(p.code(), p); return p; }

    // TODO 1 : Bean Validation của PromotionCreateRequest (@Pattern, @NotBlank, @Positive, 2 x @AssertTrue)
    // Kiểm ĐỦ cả 5 luật, gom lỗi vào List theo ĐÚNG thứ tự dưới đây; có lỗi -> throw new ValidationException(list)
    // 1. code null hoặc không khớp regex [A-Za-z0-9_-]{1,50} -> "code: Code must contain 1-50 letters, digits, underscores or hyphens"
    // 2. name null/toàn khoảng trắng                     -> "name: must not be blank"
    // 3. discountValue null hoặc <= 0                    -> "discountValue: must be greater than 0"
    // 4. discountType PERCENT và discountValue > 100     -> "Percentage must not exceed 100"
    // 5. validFrom, validTo đều khác null và validFrom KHÔNG trước validTo -> "validFrom must be before validTo"
    static void validate(PromotionCreateRequest r) { }

    // TODO 2a : PromotionServiceImpl.createPromotion(r)
    // - validate(r); code = r.code().toUpperCase(Locale.ROOT); existsByCode(code) -> BusinessException(DUPLICATE, "Promotion code already exists")
    // - minOrderValue null -> 0; name trim; active = true; trả saveAndFlush(new Promotion(...))
    // TODO 2b : computeDiscount(code, orderAmount) – như PromotionGrpcServiceImpl
    // - không có mã hoặc active=false -> BusinessException(NOT_EXISTED, "Mã khuyến mãi không tồn tại hoặc đã ngừng áp dụng")
    // - orderAmount < minOrder -> BusinessException(BAD_REQUEST, "Mã chỉ áp dụng cho đơn từ " + minOrder + " trở lên")
    // - PERCENT: orderAmount * value / 100, làm tròn 0 chữ số HALF_UP; vượt maxDiscount (nếu có) thì lấy maxDiscount
    // - FIXED: discount = value; mọi loại: discount vượt orderAmount thì lấy orderAmount
    // - trả new Quote(discount, orderAmount - discount)
    static Promotion createPromotion(PromotionCreateRequest r) { return null; }
    static Quote computeDiscount(String code, BigDecimal orderAmount) { return null; }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    // ValidationException -> 400, "BAD_REQUEST", "Validation failed: " + các lỗi nối bằng ", "
    // BusinessException   -> errorCode.status, errorCode.name(), message của ngoại lệ
    // còn lại             -> 500, "INTERNAL_ERROR", "Lỗi hệ thống" (KHÔNG trả message gốc)
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, int okStatus, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP " + okStatus + " " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    static BigDecimal bd(String s) { return new BigDecimal(s); }
    public static void main(String[] args) {
        Instant from = Instant.parse("2026-11-01T00:00:00Z"), to = Instant.parse("2026-12-31T23:59:59Z");
        saveAndFlush(new Promotion("WELCOME10", "Chào bạn mới", DiscountType.PERCENT, bd("10"), bd("30000"), bd("0"), true));
        saveAndFlush(new Promotion("FIX50K", "Giảm 50K", DiscountType.FIXED, bd("50000"), null, bd("100000"), true));
        saveAndFlush(new Promotion("OLD20", "Hết đợt", DiscountType.PERCENT, bd("20"), null, bd("0"), false));

        show("1 tạo 'summer_26'", 201, () -> createPromotion(new PromotionCreateRequest("summer_26", "  Hè rực rỡ  ", DiscountType.PERCENT, bd("15"), bd("40000"), null, from, to)));
        show("2 tạo 'welcome10' (trùng)", 201, () -> createPromotion(new PromotionCreateRequest("welcome10", "Trùng", DiscountType.PERCENT, bd("5"), null, null, from, to)));
        show("3 tạo dữ liệu sai", 201, () -> createPromotion(new PromotionCreateRequest("SALE 50%", " ", DiscountType.PERCENT, bd("150"), null, null, to, from)));
        show("4 tạo 'FIX150' giảm cố định 150", 201, () -> createPromotion(new PromotionCreateRequest("FIX150", "Giảm 150đ", DiscountType.FIXED, bd("150"), null, null, from, to)));
        show("5 WELCOME10 đơn 200000", 200, () -> computeDiscount("WELCOME10", bd("200000")));
        show("6 WELCOME10 đơn 450000", 200, () -> computeDiscount("WELCOME10", bd("450000")));
        show("7 WELCOME10 đơn 123455", 200, () -> computeDiscount("WELCOME10", bd("123455")));
        show("8 FIX50K đơn 80000", 200, () -> computeDiscount("FIX50K", bd("80000")));
        show("9 FIX150 đơn 100", 200, () -> computeDiscount("FIX150", bd("100")));
        show("10 OLD20 (đã ngừng)", 200, () -> computeDiscount("OLD20", bd("200000")));
        show("11 lỗi bất ngờ (NullPointerException)", 200, () -> { throw new NullPointerException("redis://10.0.0.9:6379 voucher:WELCOME10"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 tạo 'summer_26' -> HTTP 201 Promotion[code=SUMMER_26, name=Hè rực rỡ, type=PERCENT, value=15, maxDiscount=40000, minOrder=0, active=true]
2 tạo 'welcome10' (trùng) -> HTTP 409 {errorCode=DUPLICATE, message=Promotion code already exists}
3 tạo dữ liệu sai -> HTTP 400 {errorCode=BAD_REQUEST, message=Validation failed: code: Code must contain 1-50 letters, digits, underscores or hyphens, name: must not be blank, Percentage must not exceed 100, validFrom must be before validTo}
4 tạo 'FIX150' giảm cố định 150 -> HTTP 201 Promotion[code=FIX150, name=Giảm 150đ, type=FIXED, value=150, maxDiscount=null, minOrder=0, active=true]
5 WELCOME10 đơn 200000 -> HTTP 200 Quote[discount=20000, finalAmount=180000]
6 WELCOME10 đơn 450000 -> HTTP 200 Quote[discount=30000, finalAmount=420000]
7 WELCOME10 đơn 123455 -> HTTP 200 Quote[discount=12346, finalAmount=111109]
8 FIX50K đơn 80000 -> HTTP 400 {errorCode=BAD_REQUEST, message=Mã chỉ áp dụng cho đơn từ 100000 trở lên}
9 FIX150 đơn 100 -> HTTP 200 Quote[discount=100, finalAmount=0]
10 OLD20 (đã ngừng) -> HTTP 404 {errorCode=NOT_EXISTED, message=Mã khuyến mãi không tồn tại hoặc đã ngừng áp dụng}
11 lỗi bất ngờ (NullPointerException) -> HTTP 500 {errorCode=INTERNAL_ERROR, message=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** giữ lượt voucher nguyên tử bằng Redis Lua, chứng minh không bán lố khi nhiều người tranh cùng lúc.

Báo cáo ghi rằng MarketingService đảm nhận *"quy tắc khuyến mãi, giữ/trả lượt voucher và ghi nhận sử dụng"* (Mục 1.3). Mục 5.4 viết: khi đơn bị hủy, Booking *"trả voucher qua gRPC"* như một bước bù trừ của Saga. Kịch bản `k6/k6-voucher-race-condition.js` kỳ vọng đúng 1 người thắng khi voucher còn 1 lượt, *"tuyệt đối KHÔNG xảy ra Overselling"*.

Hãy viết `reserve` theo đúng `voucher_reserve.lua`:
- **Toàn bộ** phép kiểm tra và ghi phải nằm trong `redis.eval(...)`. Lệnh này mô phỏng việc Redis chạy trọn một Lua script mà không xen lệnh của client khác.
- Mỗi người không giữ quá `maxUsesPerUser` lượt.
- Key số lượt còn lại chưa có trên Redis thì khởi tạo từ số lượt DB truyền vào.

`release` (bước bù trừ) đã được viết sẵn. Hãy quan sát dòng 4–5: trả lượt chạy lặp lại không được cộng lượt hai lần.

Lưu ý: đây là mô phỏng bằng `FakeRedis` + 50 luồng Java, không phải đo tải trên Redis thật. `FakeRedis.get` cố ý chậm 1 ms để làm lộ race condition nếu không dùng `eval`.

```java
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

public class VoucherSlotExam {
    // ----- giả lập Redis (đã viết sẵn) -----
    // Mỗi lệnh lẻ (get/set/incr/decr/del) là nguyên tử, nhưng GIỮA hai lệnh thì luồng khác chen vào được.
    // eval(...) mô phỏng EVAL một Lua script: Redis chạy trọn script, không xen lệnh của client khác.
    static class FakeRedis {
        private final Map<String, Integer> data = new ConcurrentHashMap<>();
        Integer get(String k) { pause(); return data.get(k); }   // pause() làm lộ race nếu không dùng eval
        void set(String k, int v) { data.put(k, v); }
        int incr(String k) { return data.merge(k, 1, Integer::sum); }
        int decr(String k) { return data.merge(k, -1, Integer::sum); }
        void del(String k) { data.remove(k); }
        synchronized <T> T eval(Supplier<T> script) { return script.get(); }
        private static void pause() { try { Thread.sleep(1); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    }
    static String slotKey(String promoId) { return "{promo:" + promoId + "}:slots"; }
    static String userKey(String promoId, String userId) { return "{promo:" + promoId + "}:user:" + userId; }

    // TODO (Phần B - giữ lượt voucher nguyên tử, không bán lố): reserve = voucher_reserve.lua
    // TOÀN BỘ logic phải nằm trong redis.eval(() -> { ... }) (mô phỏng Lua chạy nguyên tử)
    // 1. số lần user đang giữ (userKey) != null và >= maxUsesPerUser -> trả -2
    // 2. slots (slotKey) chưa có -> set bằng initialSlotsIfAbsent (lấy từ DB: usageLimit - số lần đã dùng)
    // 3. slots <= 0 -> trả -1 (hết lượt)
    // 4. decr slotKey, incr userKey, trả 1
    static long reserve(FakeRedis redis, String promoId, String userId, int maxUsesPerUser, int initialSlotsIfAbsent) { return 0L; }

    // release = voucher_release.lua (đã viết sẵn): bước bù trừ khi đơn bị hủy/hết hạn
    static long release(FakeRedis redis, String promoId, String userId) {
        return redis.eval(() -> {
            Integer held = redis.get(userKey(promoId, userId));
            if (held != null && held > 0) {
                if (redis.decr(userKey(promoId, userId)) <= 0) redis.del(userKey(promoId, userId));
                redis.incr(slotKey(promoId));
                return 1L;
            }
            return 0L;
        });
    }

    public static void main(String[] args) throws Exception {
        FakeRedis redis = new FakeRedis();
        // 1. 200 người dùng khác nhau cùng giữ voucher FLASH3 chỉ còn 3 lượt (giống k6-voucher-race-condition.js)
        ExecutorService pool = Executors.newFixedThreadPool(50);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger(), soldOut = new AtomicInteger(), other = new AtomicInteger();
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 1; i <= 200; i++) {
            String user = "user_" + i;
            fs.add(pool.submit(() -> {
                start.await();
                long r = reserve(redis, "FLASH3", user, 1, 3);
                (r == 1 ? ok : r == -1 ? soldOut : other).incrementAndGet();
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : fs) f.get();
        pool.shutdown();
        System.out.println("1 200 user tranh FLASH3 (3 lượt) -> success=" + ok + ", hetLuot=" + soldOut + ", khac=" + other + ", slots=" + redis.get(slotKey("FLASH3")));
        // 2-5. một người dùng với voucher P2 còn 5 lượt, mỗi người tối đa 1 lần
        System.out.println("2 user_k giữ P2 lần 1 -> " + reserve(redis, "P2", "user_k", 1, 5) + " | slots=" + redis.get(slotKey("P2")));
        System.out.println("3 user_k giữ P2 lần 2 -> " + reserve(redis, "P2", "user_k", 1, 5) + " | slots=" + redis.get(slotKey("P2")));
        System.out.println("4 bù trừ: trả P2 của user_k -> " + release(redis, "P2", "user_k") + " | slots=" + redis.get(slotKey("P2")));
        System.out.println("5 bù trừ chạy lặp lần 2 -> " + release(redis, "P2", "user_k") + " | slots=" + redis.get(slotKey("P2")));
        // 6. P3 chưa có key trên Redis, DB cho biết đã dùng hết (initialSlots = 0)
        System.out.println("6 user_h giữ P3 (DB còn 0 lượt) -> " + reserve(redis, "P3", "user_h", 1, 0) + " | slots=" + redis.get(slotKey("P3")));
    }
}
```

**Kết quả cần thấy:** 6 dòng.
1. 200 người tranh 3 lượt → đúng 3 thành công, 197 hết lượt, còn 0 lượt (chạy nhiều lần vẫn vậy).
2. Giữ P2 lần 1 → `1`, còn 4 lượt.
3. Giữ lần 2 → `-2`.
4. Trả lượt → `1`, còn 5 lượt.
5. Trả lặp → `0`, vẫn 5 lượt.
6. DB còn 0 lượt → `-1`.

```text
1 200 user tranh FLASH3 (3 lượt) -> success=3, hetLuot=197, khac=0, slots=0
2 user_k giữ P2 lần 1 -> 1 | slots=4
3 user_k giữ P2 lần 2 -> -2 | slots=4
4 bù trừ: trả P2 của user_k -> 1 | slots=5
5 bù trừ chạy lặp lần 2 -> 0 | slots=5
6 user_h giữ P3 (DB còn 0 lượt) -> -1 | slots=0
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
