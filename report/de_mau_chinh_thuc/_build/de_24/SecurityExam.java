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
    // @STUB return List.of();
    static List<String> convert(Map<String, Object> claims) {
        if (!(claims.get("realm_access") instanceof Map<?, ?> realm)) return List.of();
        if (realm.get("roles") instanceof List<?> roles) return roles.stream().map(String::valueOf).toList();
        return List.of();
    }

    // TODO 2 : evaluate(expression, authorities) – biểu thức SpEL của @PreAuthorize (rút gọn)
    // - "hasAnyAuthority('a', 'b', ...)" -> authorities chứa ÍT NHẤT một giá trị
    // - "hasAuthority('a')"             -> authorities chứa 'a'
    // - "hasRole('X')"                  -> authorities chứa "ROLE_" + X   (Spring tự thêm tiền tố ROLE_)
    // - "isAuthenticated()"             -> true
    // (lấy phần trong ngoặc, tách theo dấu phẩy, bỏ khoảng trắng và dấu ')
    // @STUB return false;
    static boolean evaluate(String expr, List<String> authorities) {
        if (expr.equals("isAuthenticated()")) return true;
        String fn = expr.substring(0, expr.indexOf('('));
        List<String> args = Arrays.stream(expr.substring(expr.indexOf('(') + 1, expr.lastIndexOf(')')).split(","))
                .map(a -> a.trim().replace("'", "")).toList();
        return switch (fn) {
            case "hasAnyAuthority", "hasAuthority" -> args.stream().anyMatch(authorities::contains);
            case "hasRole" -> authorities.contains("ROLE_" + args.get(0));
            default -> false;
        };
    }

    // TODO 3 : authorize(method, path, bearerToken) – thứ tự của SecurityFilterChain + method security
    // 1. bearerToken khác null: TOKENS không có -> "401 Invalid token"; exp <= NOW -> "401 Jwt expired"
    //    (Resource Server kiểm token TRƯỚC, nên token sai vẫn bị 401 kể cả ở endpoint công khai)
    // 2. permitAll: (GET và khớp "/bookings/seat-locks/{showtimeId}" hoặc "/bookings/seat-locks/booked/{showtimeId}")
    //    hoặc khớp một mẫu trong PUBLIC_ENDPOINTS (mọi method) -> "200 permitAll"
    // 3. .anyRequest().authenticated(): không có token -> "401 Unauthenticated"
    // 4. tìm trong PRE_AUTHORIZE khóa "METHOD pattern" có pattern khớp path; có mà evaluate(...) = false -> "403 Access Denied"
    // 5. còn lại -> "200 OK sub=" + jwt.sub()
    // @STUB return null;
    static String authorize(String method, String path, String bearerToken) {
        Jwt jwt = null;
        if (bearerToken != null) {
            jwt = TOKENS.get(bearerToken);
            if (jwt == null) return "401 Invalid token";
            if (jwt.exp() <= NOW) return "401 Jwt expired";
        }
        boolean seatGet = method.equals("GET") && (antMatch("/bookings/seat-locks/{showtimeId}", path) || antMatch("/bookings/seat-locks/booked/{showtimeId}", path));
        if (seatGet || Arrays.stream(PUBLIC_ENDPOINTS).anyMatch(p -> antMatch(p, path))) return "200 permitAll";
        if (jwt == null) return "401 Unauthenticated";
        for (Map.Entry<String, String> e : PRE_AUTHORIZE.entrySet()) {
            String[] k = e.getKey().split(" ");
            if (k[0].equals(method) && antMatch(k[1], path) && !evaluate(e.getValue(), convert(jwt.claims()))) return "403 Access Denied";
        }
        return "200 OK sub=" + jwt.sub();
    }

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
