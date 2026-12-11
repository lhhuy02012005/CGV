# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 23 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: Spring IoC container được rút gọn thành lớp Context nhỏ (BeanDefinition, singleton, constructor injection); Kong được rút gọn thành bảng route lấy từ apigateway/kong-dev.yml. Chạy `javac -encoding UTF-8 IocContainerExam.java && java IocContainerExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Phần **bắt buộc lõi** của Spring Boot: **IoC và Dependency Injection**. Hãy tự viết phần cốt lõi của một IoC container thu nhỏ, đủ để khởi động "BookingService":
- Chọn bean cho một kiểu phụ thuộc, có xét `@Primary`. Ví dụ `AppConfig.objectMapper()` (Listing 1) gặp `jacksonObjectMapper` do Spring Boot tự cấu hình.
- Tạo bean bằng **constructor injection**, mỗi bean là **singleton**.
- Phát hiện **vòng phụ thuộc** ngay **lúc khởi động**, không phải lúc biên dịch.
- In báo cáo lỗi kiểu "APPLICATION FAILED TO START".

1. **TODO 1 – resolveCandidate:** không có ứng viên → `NoSuchBeanDefinitionException`; một ứng viên → chọn nó; nhiều ứng viên → chọn cái duy nhất có `@Primary`, không có thì `NoUniqueBeanDefinitionException`.
2. **TODO 2 – getBean:**
   - Đã tạo → trả lại đúng đối tượng đó (singleton).
   - Đang tạo dở mà bị yêu cầu lại → `BeanCurrentlyInCreationException`, kèm chuỗi vòng.
   - Ngược lại → tạo đệ quy các phụ thuộc trong constructor rồi mới tạo bean.
3. **TODO 3 – failureAnalysis:** chuyển từng loại ngoại lệ thành dòng báo cáo khởi động.
4. Chạy chương trình và đối chiếu 8 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Ngữ cảnh giống BookingService:

```
bookingController(BookingService)
bookingServiceImpl(BookingRepository, ObjectMapper, SeatLockService)
seatLockServiceImpl(StringRedisTemplate)
bookingRepository
stringRedisTemplate
objectMapper (@Primary)
jacksonObjectMapper
```

**Chỉ viết các hàm TODO.**

```java
import java.util.*;

public class IocContainerExam {
    // ----- mô hình rút gọn của Spring IoC container (đã viết sẵn) -----
    // BeanDefinition: tên bean, kiểu bean cung cấp được (class + interface), có @Primary không, kiểu tham số constructor
    record BeanDefinition(String name, List<String> provides, boolean primary, List<String> constructorParams) { }
    static class NoSuchBeanDefinitionException extends RuntimeException { NoSuchBeanDefinitionException(String m) { super(m); } }
    static class NoUniqueBeanDefinitionException extends RuntimeException { NoUniqueBeanDefinitionException(String m) { super(m); } }
    static class BeanCurrentlyInCreationException extends RuntimeException { BeanCurrentlyInCreationException(String m) { super(m); } }
    static class Bean { final String name; final List<String> deps; Bean(String n, List<String> d) { name = n; deps = d; } public String toString() { return name + deps; } }

    static class Context {
        final List<BeanDefinition> definitions = new ArrayList<>();
        final Map<String, Bean> singletons = new LinkedHashMap<>();     // bean đã tạo (singleton)
        final Deque<String> inCreation = new ArrayDeque<>();            // bean đang tạo dở (theo thứ tự)
        final List<String> creationOrder = new ArrayList<>();
        Context register(String name, String provides, boolean primary, String... params) {
            definitions.add(new BeanDefinition(name, List.of(provides.split(",")), primary, List.of(params))); return this;
        }

        // TODO 1 : resolveCandidate(type) – chọn ĐÚNG MỘT BeanDefinition cho một kiểu phụ thuộc
        // - ứng viên = các definition có provides chứa type (giữ thứ tự đăng ký)
        // - 0 ứng viên -> NoSuchBeanDefinitionException("No qualifying bean of type '" + type + "' available")
        // - 1 ứng viên -> trả nó
        // - nhiều ứng viên: đúng 1 cái primary -> trả nó; ngược lại ->
        //   NoUniqueBeanDefinitionException("No qualifying bean of type '" + type + "' available: expected single matching bean but found "
        //   + số lượng + ": " + tên các ứng viên nối bằng ",")
        BeanDefinition resolveCandidate(String type) { return null; }

        // TODO 2 : getBean(definition) – constructor injection + singleton + phát hiện vòng phụ thuộc
        // - đã có trong singletons -> trả bean đó (KHÔNG tạo lại)
        // - tên đang nằm trong inCreation -> BeanCurrentlyInCreationException("Requested bean is currently in creation: "
        //       + "Is there an unresolvable circular reference? " + chuỗi inCreation (theo thứ tự) + tên này, nối bằng " -> ")
        // - đưa tên vào cuối inCreation; với MỖI kiểu tham số constructor: dep = getBean(resolveCandidate(kiểu)) và lấy tên dep;
        //   bỏ tên khỏi inCreation; tạo new Bean(name, danh sách tên dep); creationOrder.add(name); lưu singletons; trả bean
        //   (nếu lỗi giữa chừng, lỗi được ném ra ngoài – không cần dọn inCreation)
        Bean getBean(BeanDefinition d) { return null; }

        // refresh(): ApplicationContext khởi động – tạo SẴN mọi singleton theo thứ tự đăng ký (đã viết sẵn)
        List<String> refresh() { for (BeanDefinition d : definitions) getBean(d); return creationOrder; }
        Bean getBean(String type) { return getBean(resolveCandidate(type)); }
    }

    // TODO 3 : failureAnalysis(Throwable) – báo cáo "APPLICATION FAILED TO START" như Spring Boot
    // - NoSuchBeanDefinitionException     -> "APPLICATION FAILED TO START: thiếu bean – " + message
    // - NoUniqueBeanDefinitionException   -> "APPLICATION FAILED TO START: nhiều bean cùng kiểu, cần @Primary hoặc @Qualifier – " + message
    // - BeanCurrentlyInCreationException  -> "APPLICATION FAILED TO START: vòng phụ thuộc – " + message
    // - còn lại -> "APPLICATION FAILED TO START: lỗi không xác định"
    static String failureAnalysis(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { System.out.println(label + " -> " + a.run()); } catch (Throwable t) { System.out.println(label + " -> " + failureAnalysis(t)); }
    }
    // Ngữ cảnh giống BookingService: AppConfig.objectMapper() có @Primary (Listing 1), Spring Boot auto-config cũng tạo jacksonObjectMapper
    static Context bookingContext(boolean primaryOnAppConfig) {
        return new Context()
                .register("bookingController", "BookingController", false, "BookingService")
                .register("bookingServiceImpl", "BookingServiceImpl,BookingService", false, "BookingRepository", "ObjectMapper", "SeatLockService")
                .register("seatLockServiceImpl", "SeatLockServiceImpl,SeatLockService", false, "StringRedisTemplate")
                .register("bookingRepository", "BookingRepository", false)
                .register("stringRedisTemplate", "StringRedisTemplate", false)
                .register("objectMapper", "ObjectMapper", primaryOnAppConfig)
                .register("jacksonObjectMapper", "ObjectMapper", false);
    }
    public static void main(String[] args) {
        Context ok = bookingContext(true);
        show("1 khởi động BookingService (có @Primary)", ok::refresh);
        show("2 bookingController nhận gì qua constructor", () -> ok.singletons.get("bookingController") + " ; " + ok.singletons.get("bookingServiceImpl"));
        show("3 getBean(BookingService) 2 lần có cùng 1 đối tượng?", () -> (ok.getBean("BookingService") == ok.getBean("BookingService")) + ", số bean=" + ok.singletons.size());
        show("4 bỏ @Primary ở AppConfig", () -> bookingContext(false).refresh());
        show("5 quên đăng ký StringRedisTemplate", () -> new Context()
                .register("seatLockServiceImpl", "SeatLockServiceImpl,SeatLockService", false, "StringRedisTemplate").refresh());
        show("6 BookingService <-> PaymentClient phụ thuộc vòng", () -> new Context()
                .register("bookingServiceImpl", "BookingService", false, "PaymentClient")
                .register("paymentClient", "PaymentClient", false, "BookingService").refresh());
        show("7 vòng 3 bước A -> B -> C -> A", () -> new Context()
                .register("a", "A", false, "B").register("b", "B", false, "C").register("c", "C", false, "A").refresh());
        show("8 lỗi khác (NullPointerException)", () -> { throw new NullPointerException("x"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 khởi động BookingService (có @Primary) -> [bookingRepository, objectMapper, stringRedisTemplate, seatLockServiceImpl, bookingServiceImpl, bookingController, jacksonObjectMapper]
2 bookingController nhận gì qua constructor -> bookingController[bookingServiceImpl] ; bookingServiceImpl[bookingRepository, objectMapper, seatLockServiceImpl]
3 getBean(BookingService) 2 lần có cùng 1 đối tượng? -> true, số bean=7
4 bỏ @Primary ở AppConfig -> APPLICATION FAILED TO START: nhiều bean cùng kiểu, cần @Primary hoặc @Qualifier – No qualifying bean of type 'ObjectMapper' available: expected single matching bean but found 2: objectMapper,jacksonObjectMapper
5 quên đăng ký StringRedisTemplate -> APPLICATION FAILED TO START: thiếu bean – No qualifying bean of type 'StringRedisTemplate' available
6 BookingService <-> PaymentClient phụ thuộc vòng -> APPLICATION FAILED TO START: vòng phụ thuộc – Requested bean is currently in creation: Is there an unresolvable circular reference? bookingServiceImpl -> paymentClient -> bookingServiceImpl
7 vòng 3 bước A -> B -> C -> A -> APPLICATION FAILED TO START: vòng phụ thuộc – Requested bean is currently in creation: Is there an unresolvable circular reference? a -> b -> c -> a
8 lỗi khác (NullPointerException) -> APPLICATION FAILED TO START: lỗi không xác định
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** API Gateway (Kong) làm cổng vào duy nhất cho nhiều dịch vụ: định tuyến theo tiền tố đường dẫn, `strip_path`, và giới hạn tần suất.

Báo cáo (Mục 1.3) ghi: hệ thống chạy local với *"Redis, Kafka, Elasticsearch, Keycloak và Kong"*. Lát cắt k6 đi qua `http://localhost:8000` (Kong). `apigateway/kong-dev.yml` khai báo:
- `catalog-route` với `strip_path: true` tới `http://catalog-service:8083/api/v1`.
- `catalog-direct-route` với `strip_path: false`.
- Route riêng `/api/v1/auth/register/init` có plugin `rate-limiting` **5 lần/phút** để chống spam gửi OTP.

Hãy viết `proxy`:
- Chọn route có tiền tố **khớp dài nhất**.
- Áp giới hạn tần suất theo phút.
- Dựng URL upstream: `strip_path` cắt tiền tố, không cắt thì giữ nguyên đường dẫn; giữ query string.
- Không khớp route nào → 404 với thông điệp chuẩn của Kong.

Lưu ý: đây là mô phỏng bảng định tuyến, không chạy Kong thật.

```java
import java.util.*;

public class KongGatewayExam {
    // ----- cấu hình rút gọn từ apigateway/kong-dev.yml (đã viết sẵn) -----
    record Route(String name, String serviceUrl, List<String> paths, boolean stripPath, Integer rateLimitPerMinute) { }
    static final List<Route> ROUTES = List.of(
            new Route("identity-route", "http://identity-service:8081", List.of("/api/v1/auth", "/api/v1/users", "/api/v1/roles", "/api/v1/membership-tiers"), false, null),
            new Route("identity-register-init-route", "http://identity-service:8081", List.of("/api/v1/auth/register/init"), false, 5),
            new Route("booking-route", "http://booking-service:8082", List.of("/api/v1/bookings", "/api/v1/ws"), false, null),
            new Route("catalog-route", "http://catalog-service:8083/api/v1", List.of("/api/v1/catalogs"), true, null),
            new Route("catalog-direct-route", "http://catalog-service:8083", List.of("/api/v1/movies", "/api/v1/cinemas", "/api/v1/showtimes"), false, null),
            new Route("marketing-route", "http://marketing-service:8084", List.of("/api/v1/marketings"), false, null),
            new Route("payment-route", "http://payment-service:8085", List.of("/api/v1/payment", "/api/v1/payments"), false, null));
    static long nowSeconds = 0;                                  // đồng hồ giả
    static final Map<String, Integer> rateCounters = new HashMap<>(); // "route:phút" -> số request (policy: local)

    // TODO (Phần B): proxy(pathAndQuery) – Kong chọn route và dựng URL upstream
    // 1. tách path và query (phần sau '?', có thể không có)
    // 2. route khớp = route có MỘT path p mà path.startsWith(p) (khớp tiền tố như Kong); nhiều route khớp -> chọn p DÀI NHẤT
    //    không khớp route nào -> trả "404 {message=no Route matched with those values}"
    // 3. route có rateLimitPerMinute: khóa = tên route + ":" + (nowSeconds / 60); tăng bộ đếm;
    //    vượt giới hạn -> "429 {message=API rate limit exceeded}"
    // 4. stripPath = true  -> upstream = serviceUrl + phần path SAU tiền tố p
    //    stripPath = false -> upstream = serviceUrl + toàn bộ path
    //    có query thì nối "?" + query; trả "→ " + tên route + " " + upstream
    static String proxy(String pathAndQuery) { return null; }

    public static void main(String[] args) {
        System.out.println("1 GET /api/v1/bookings/seat-locks/ST1 -> " + proxy("/api/v1/bookings/seat-locks/ST1"));
        System.out.println("2 GET /api/v1/catalogs/movies?page=1&size=12 -> " + proxy("/api/v1/catalogs/movies?page=1&size=12"));
        System.out.println("3 GET /api/v1/movies/M1 -> " + proxy("/api/v1/movies/M1"));
        System.out.println("4 POST /api/v1/auth/login -> " + proxy("/api/v1/auth/login"));
        List<String> six = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            String r = String.valueOf(proxy("/api/v1/auth/register/init"));
            six.add(r.startsWith("→") ? "chuyển tiếp" : r.startsWith("429") ? "429" : r);
        }
        System.out.println("5 gọi /api/v1/auth/register/init 6 lần trong 1 phút -> " + six);
        nowSeconds += 60;
        System.out.println("6 sang phút mới gọi lại -> " + proxy("/api/v1/auth/register/init"));
        System.out.println("7 GET /api/v2/bookings -> " + proxy("/api/v2/bookings"));
        System.out.println("8 GET /api/v1/paymentsXYZ (khớp tiền tố) -> " + proxy("/api/v1/paymentsXYZ"));
    }
}
```

**Kết quả cần thấy:** 8 dòng.
1. `/api/v1/catalogs/movies` → `…:8083/api/v1/movies` (đã cắt `/catalogs`).
2. `/api/v1/movies/M1` → giữ nguyên đường dẫn.
3. `/register/init` thắng route ngắn hơn `/auth`.
4. Lần thứ 6 trong cùng phút → `429`; sang phút mới thì qua được.
5. `/api/v2` → 404.
6. `/api/v1/paymentsXYZ` vẫn khớp, vì Kong khớp **tiền tố**.

```text
1 GET /api/v1/bookings/seat-locks/ST1 -> → booking-route http://booking-service:8082/api/v1/bookings/seat-locks/ST1
2 GET /api/v1/catalogs/movies?page=1&size=12 -> → catalog-route http://catalog-service:8083/api/v1/movies?page=1&size=12
3 GET /api/v1/movies/M1 -> → catalog-direct-route http://catalog-service:8083/api/v1/movies/M1
4 POST /api/v1/auth/login -> → identity-route http://identity-service:8081/api/v1/auth/login
5 gọi /api/v1/auth/register/init 6 lần trong 1 phút -> [chuyển tiếp, chuyển tiếp, chuyển tiếp, chuyển tiếp, chuyển tiếp, 429]
6 sang phút mới gọi lại -> → identity-register-init-route http://identity-service:8081/api/v1/auth/register/init
7 GET /api/v2/bookings -> 404 {message=no Route matched with those values}
8 GET /api/v1/paymentsXYZ (khớp tiền tố) -> → payment-route http://payment-service:8085/api/v1/paymentsXYZ
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
