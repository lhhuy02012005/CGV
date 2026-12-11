# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 24 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: Spring Security (BearerTokenAuthenticationFilter, SecurityFilterChain, @PreAuthorize), CustomAuthoritiesConverter và Redis (có TTL theo đồng hồ giả) được rút gọn thành hàm tĩnh. Chạy `javac -encoding UTF-8 SecurityExam.java && java SecurityExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện **phân quyền** của BookingService theo `SecurityConfig` + `CustomAuthoritiesConverter` + `@PreAuthorize` trên `BookingController`:
- JWT do Keycloak phát có role trong `realm_access.roles`. Converter đổi role thành authority **giữ nguyên tên** (không thêm `ROLE_`).
- `SecurityFilterChain`: hai endpoint GET xem ghế và `PUBLIC_ENDPOINTS` là `permitAll`, còn lại `authenticated()`.
- `@PreAuthorize("hasAnyAuthority(...)")` cho các API admin.

1. **TODO 1 – convert:** đúng như `CustomAuthoritiesConverter`. Không có `realm_access` hoặc `roles` không phải `List` → rỗng.
2. **TODO 2 – evaluate:** `hasAnyAuthority`, `hasAuthority`, `hasRole` (Spring **tự thêm** `ROLE_`), `isAuthenticated()`.
3. **TODO 3 – authorize:** theo thứ tự:
   1. có token thì kiểm token **trước**: token lạ / hết hạn → 401, **kể cả endpoint công khai**;
   2. `permitAll`;
   3. chưa đăng nhập → 401;
   4. `@PreAuthorize` sai → **403**;
   5. còn lại → 200.
4. Chạy chương trình và đối chiếu 12 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

| Token | sub | realm_access.roles | Ghi chú |
|---|---|---|---|
| `t-admin` | admin-1 | SUPER_ADMIN, offline_access | |
| `t-staff` | staff-7 | TICKET_STAFF | |
| `t-user` | user_k | MEMBER_USER | |
| `t-old` | user_k | MEMBER_USER | **đã hết hạn** |
| `t-svc` | service-account | – | không có `realm_access` |

**Chỉ viết các hàm TODO.**

```java
import java.util.*;

public class SecurityExam {
    // ----- giả lập Spring Security OAuth2 Resource Server của BookingService (đã viết sẵn) -----
    static final long NOW = 1_800_000_000L;                         // epoch giây (đồng hồ giả)
    record Jwt(String sub, long exp, Map<String, Object> claims) { }
    // JwtDecoder: token -> Jwt (đã kiểm chữ ký RS256 với Keycloak); token lạ -> null
    static final Map<String, Jwt> TOKENS = new HashMap<>();
    static final String[] PUBLIC_ENDPOINTS = {"/auth/login", "/ws/**", "/bookings/realtime/**", "/actuator/**"};
    // @PreAuthorize trên BookingController (rút gọn)
    static final Map<String, String> PRE_AUTHORIZE = Map.of(
            "GET /bookings/admin/search", "hasAnyAuthority('ticket:view', 'TICKET_STAFF', 'CINEMA_MANAGER', 'SUPER_ADMIN')",
            "POST /bookings/admin/refund/{id}", "hasAnyAuthority('ticket:refund', 'CINEMA_MANAGER', 'SUPER_ADMIN')",
            "GET /bookings/admin/statistics", "hasRole('SUPER_ADMIN')");
    // AntPathMatcher rút gọn: {x} khớp đúng 1 đoạn, /** khớp 0..n đoạn ở cuối
    static boolean antMatch(String pattern, String path) {
        String[] p = pattern.split("/"), s = path.split("/");
        for (int i = 0; i < p.length; i++) {
            if (p[i].equals("**")) return true;
            if (i >= s.length) return false;
            if (!(p[i].startsWith("{") || p[i].equals(s[i]))) return false;
        }
        return p.length == s.length;
    }

    // TODO 1 : CustomAuthoritiesConverter.convert(claims) – giống hệt source
    // - claims.get("realm_access") không phải Map (hoặc null) -> danh sách rỗng
    // - lấy "roles" trong realm_access; là List -> mỗi phần tử thành 1 authority (String.valueOf), GIỮ NGUYÊN tên, KHÔNG thêm "ROLE_"
    // - ngược lại -> danh sách rỗng
    static List<String> convert(Map<String, Object> claims) { return List.of(); }

    // TODO 2 : evaluate(expression, authorities) – biểu thức SpEL của @PreAuthorize (rút gọn)
    // - "hasAnyAuthority('a', 'b', ...)" -> authorities chứa ÍT NHẤT một giá trị
    // - "hasAuthority('a')"             -> authorities chứa 'a'
    // - "hasRole('X')"                  -> authorities chứa "ROLE_" + X   (Spring tự thêm tiền tố ROLE_)
    // - "isAuthenticated()"             -> true
    // (lấy phần trong ngoặc, tách theo dấu phẩy, bỏ khoảng trắng và dấu ')
    static boolean evaluate(String expr, List<String> authorities) { return false; }

    // TODO 3 : authorize(method, path, bearerToken) – thứ tự của SecurityFilterChain + method security
    // 1. bearerToken khác null: TOKENS không có -> "401 Invalid token"; exp <= NOW -> "401 Jwt expired"
    //    (Resource Server kiểm token TRƯỚC, nên token sai vẫn bị 401 kể cả ở endpoint công khai)
    // 2. permitAll: (GET và khớp "/bookings/seat-locks/{showtimeId}" hoặc "/bookings/seat-locks/booked/{showtimeId}")
    //    hoặc khớp một mẫu trong PUBLIC_ENDPOINTS (mọi method) -> "200 permitAll"
    // 3. .anyRequest().authenticated(): không có token -> "401 Unauthenticated"
    // 4. tìm trong PRE_AUTHORIZE khóa "METHOD pattern" có pattern khớp path; có mà evaluate(...) = false -> "403 Access Denied"
    // 5. còn lại -> "200 OK sub=" + jwt.sub()
    static String authorize(String method, String path, String bearerToken) { return null; }

    static Map<String, Object> realm(String... roles) { return Map.of("realm_access", Map.of("roles", List.of(roles))); }
    public static void main(String[] args) {
        TOKENS.put("t-admin", new Jwt("admin-1", NOW + 300, realm("SUPER_ADMIN", "offline_access")));
        TOKENS.put("t-staff", new Jwt("staff-7", NOW + 300, realm("TICKET_STAFF")));
        TOKENS.put("t-user", new Jwt("user_k", NOW + 300, realm("MEMBER_USER")));
        TOKENS.put("t-old", new Jwt("user_k", NOW - 1, realm("MEMBER_USER")));
        TOKENS.put("t-svc", new Jwt("service-account", NOW + 300, Map.of("scope", "openid")));
        System.out.println("1 convert(token admin) -> " + convert(TOKENS.get("t-admin").claims()));
        System.out.println("2 convert(token không có realm_access) -> " + convert(TOKENS.get("t-svc").claims()));
        System.out.println("3 GET /bookings/seat-locks/ST1, không token -> " + authorize("GET", "/bookings/seat-locks/ST1", null));
        System.out.println("4 POST /bookings/seat-locks, không token -> " + authorize("POST", "/bookings/seat-locks", null));
        System.out.println("5 GET /bookings/seat-locks/ST1, token HẾT HẠN -> " + authorize("GET", "/bookings/seat-locks/ST1", "t-old"));
        System.out.println("6 GET /bookings/my-bookings, token giả -> " + authorize("GET", "/bookings/my-bookings", "t-forged"));
        System.out.println("7 GET /bookings/admin/search, MEMBER_USER -> " + authorize("GET", "/bookings/admin/search", "t-user"));
        System.out.println("8 GET /bookings/admin/search, TICKET_STAFF -> " + authorize("GET", "/bookings/admin/search", "t-staff"));
        System.out.println("9 POST /bookings/admin/refund/BK1, TICKET_STAFF -> " + authorize("POST", "/bookings/admin/refund/BK1", "t-staff"));
        System.out.println("10 POST /bookings/admin/refund/BK1, SUPER_ADMIN -> " + authorize("POST", "/bookings/admin/refund/BK1", "t-admin"));
        System.out.println("11 GET /bookings/admin/statistics dùng hasRole, SUPER_ADMIN -> " + authorize("GET", "/bookings/admin/statistics", "t-admin"));
        System.out.println("12 GET /actuator/health, không token -> " + authorize("GET", "/actuator/health", null));
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 convert(token admin) -> [SUPER_ADMIN, offline_access]
2 convert(token không có realm_access) -> []
3 GET /bookings/seat-locks/ST1, không token -> 200 permitAll
4 POST /bookings/seat-locks, không token -> 401 Unauthenticated
5 GET /bookings/seat-locks/ST1, token HẾT HẠN -> 401 Jwt expired
6 GET /bookings/my-bookings, token giả -> 401 Invalid token
7 GET /bookings/admin/search, MEMBER_USER -> 403 Access Denied
8 GET /bookings/admin/search, TICKET_STAFF -> 200 OK sub=staff-7
9 POST /bookings/admin/refund/BK1, TICKET_STAFF -> 403 Access Denied
10 POST /bookings/admin/refund/BK1, SUPER_ADMIN -> 200 OK sub=admin-1
11 GET /bookings/admin/statistics dùng hasRole, SUPER_ADMIN -> 403 Access Denied
12 GET /actuator/health, không token -> 200 permitAll
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** chống lạm dụng bằng Redis. Bộ đếm có cửa sổ trượt (TTL) và khóa phạt có thời hạn (cooldown).

Báo cáo (Mục 7.2) kể bài học: phiên giữ ghế cần TTL để *"giới hạn thời gian khóa khi ứng dụng dừng"*. `SeatLockServiceImpl` có thêm cơ chế phạt:
- Người dùng để **hết hạn giữ ghế 3 lần trong 1 giờ** bị khóa tính năng giữ ghế **15 phút**.
- Khóa Redis: `user:expired_count:<id>` có TTL 1 giờ, gia hạn mỗi lần tăng; `user:cooldown:<id>` có TTL 15 phút.
- Cờ `booking.seat-lock.cooldown-enabled` mặc định **tắt** (`application-dev.yml`).

Hãy viết:
- `reportExpiredLock`: bỏ qua khi tắt hoặc là khách; tăng bộ đếm và gia hạn 1 giờ; đủ 3 lần thì đặt cooldown, xóa bộ đếm và khóa `active_showtime`.
- Phần kiểm tra cooldown ở đầu `lockSeats`: còn TTL thì báo số phút **làm tròn lên**.

Lưu ý: Redis giả có TTL theo đồng hồ giả `now`.

```java
import java.util.*;

public class SeatCooldownExam {
    // ----- giả lập Redis có TTL theo đồng hồ giả (đã viết sẵn) -----
    static long now = 0; // giây
    static final Map<String, String> data = new TreeMap<>(); static final Map<String, Long> expireAt = new HashMap<>();
    static void purge(String k) { Long e = expireAt.get(k); if (e != null && e <= now) { data.remove(k); expireAt.remove(k); } }
    static String get(String k) { purge(k); return data.get(k); }
    static long increment(String k) { purge(k); long v = Long.parseLong(data.getOrDefault(k, "0")) + 1; data.put(k, String.valueOf(v)); return v; }
    static void expire(String k, long seconds) { if (data.containsKey(k)) expireAt.put(k, now + seconds); }
    static void set(String k, String v, long ttlSeconds) { data.put(k, v); expireAt.put(k, now + ttlSeconds); }
    static void delete(String k) { data.remove(k); expireAt.remove(k); }
    static long getExpire(String k) { purge(k); if (!data.containsKey(k)) return -2; Long e = expireAt.get(k); return e == null ? -1 : e - now; }
    static class BusinessException extends RuntimeException { BusinessException(String m) { super(m); } }

    static boolean cooldownEnabled = true;  // @Value("${booking.seat-lock.cooldown-enabled:false}")

    // TODO (Phần B) 1 : SeatLockServiceImpl.reportExpiredLock(userId) – người dùng để hết hạn phiên giữ ghế
    // - cooldown tắt, userId null/rỗng, "guest" hoặc "anonymous" (không phân biệt hoa thường) -> bỏ qua
    // - count = increment("user:expired_count:" + userId); expire(khóa đó, 3600)  (cửa sổ trượt 1 giờ)
    // - count >= 3 -> set("user:cooldown:" + userId, "COOLDOWN_ACTIVE", 900); delete khóa đếm; delete("user:active_showtime:" + userId)
    static void reportExpiredLock(String userId) { }

    // TODO (Phần B) 2 : kiểm tra cooldown ở đầu lockSeats(userId)
    // - chỉ khi cooldownEnabled: ttl = getExpire("user:cooldown:" + userId); ttl > 0 ->
    //   ném BusinessException("Tài khoản của bạn tạm thời bị khóa tính năng giữ ghế trong " + phút + " phút ...")
    //   với phút = làm tròn LÊN của ttl/60, tức (ttl + 59) / 60
    // - qua được -> trả "LOCKED"
    static String lockSeats(String userId) { return null; }

    static void show(String label, Runnable r) {
        String res;
        try { r.run(); res = "ok"; } catch (BusinessException e) { res = "HTTP 400 " + e.getMessage(); }
        System.out.println(label + " -> " + res + " | redis=" + snapshot());
    }
    static void showLock(String label, String user) {
        String res;
        try { res = String.valueOf(lockSeats(user)); } catch (BusinessException e) { res = "HTTP 400 " + e.getMessage(); }
        System.out.println(label + " -> " + res + " | redis=" + snapshot());
    }
    static String snapshot() { Map<String, String> m = new TreeMap<>();
        for (String k : new ArrayList<>(data.keySet())) { purge(k); if (data.containsKey(k)) m.put(k, data.get(k) + (expireAt.containsKey(k) ? "(ttl " + (expireAt.get(k) - now) + ")" : "")); } return m.toString(); }

    public static void main(String[] args) {
        cooldownEnabled = false;
        show("1 cooldown TẮT (mặc định): user_v để hết hạn 3 lần", () -> { reportExpiredLock("user_v"); reportExpiredLock("user_v"); reportExpiredLock("user_v"); });
        cooldownEnabled = true;
        data.put("user:active_showtime:user_k", "ST1");
        show("2 user_k để hết hạn lần 1, 2", () -> { reportExpiredLock("user_k"); reportExpiredLock("user_k"); });
        show("3 user_k để hết hạn lần 3", () -> reportExpiredLock("user_k"));
        showLock("4 user_k giữ ghế ngay sau đó", "user_k");
        now += 870;
        showLock("5 sau 14 phút 30 giây", "user_k");
        now += 30;
        showLock("6 sau đủ 15 phút", "user_k");
        show("7 user_h để hết hạn 2 lần", () -> { reportExpiredLock("user_h"); reportExpiredLock("user_h"); });
        now += 3660;
        show("8 61 phút sau user_h hết hạn thêm 1 lần", () -> reportExpiredLock("user_h"));
        show("9 Guest để hết hạn", () -> reportExpiredLock("Guest"));
    }
}
```

**Kết quả cần thấy:** 9 dòng.
- Tắt cờ thì không ghi gì.
- Lần thứ 3 → cooldown 900 giây, xóa bộ đếm và `active_showtime`.
- Giữ ghế bị chặn "15 phút", còn 30 giây vẫn báo "**1** phút", đủ 15 phút thì giữ được.
- 2 lần rồi chờ 61 phút → bộ đếm đã hết hạn, lần sau tính lại từ 1.
- `Guest` bị bỏ qua.

```text
1 cooldown TẮT (mặc định): user_v để hết hạn 3 lần -> ok | redis={}
2 user_k để hết hạn lần 1, 2 -> ok | redis={user:active_showtime:user_k=ST1, user:expired_count:user_k=2(ttl 3600)}
3 user_k để hết hạn lần 3 -> ok | redis={user:cooldown:user_k=COOLDOWN_ACTIVE(ttl 900)}
4 user_k giữ ghế ngay sau đó -> HTTP 400 Tài khoản của bạn tạm thời bị khóa tính năng giữ ghế trong 15 phút ... | redis={user:cooldown:user_k=COOLDOWN_ACTIVE(ttl 900)}
5 sau 14 phút 30 giây -> HTTP 400 Tài khoản của bạn tạm thời bị khóa tính năng giữ ghế trong 1 phút ... | redis={user:cooldown:user_k=COOLDOWN_ACTIVE(ttl 30)}
6 sau đủ 15 phút -> LOCKED | redis={}
7 user_h để hết hạn 2 lần -> ok | redis={user:expired_count:user_h=2(ttl 3600)}
8 61 phút sau user_h hết hạn thêm 1 lần -> ok | redis={user:expired_count:user_h=1(ttl 3600)}
9 Guest để hết hạn -> ok | redis={user:expired_count:user_h=1(ttl 3600)}
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
