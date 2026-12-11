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
    // @STUB return null;
    static String proxy(String pathAndQuery) {
        int q = pathAndQuery.indexOf('?');
        String path = q < 0 ? pathAndQuery : pathAndQuery.substring(0, q);
        String query = q < 0 ? null : pathAndQuery.substring(q + 1);
        Route best = null; String bestPrefix = "";
        for (Route r : ROUTES) for (String p : r.paths())
            if (path.startsWith(p) && p.length() > bestPrefix.length()) { best = r; bestPrefix = p; }
        if (best == null) return "404 {message=no Route matched with those values}";
        if (best.rateLimitPerMinute() != null && rateCounters.merge(best.name() + ":" + (nowSeconds / 60), 1, Integer::sum) > best.rateLimitPerMinute())
            return "429 {message=API rate limit exceeded}";
        String upstream = best.serviceUrl() + (best.stripPath() ? path.substring(bestPrefix.length()) : path);
        return "→ " + best.name() + " " + upstream + (query != null ? "?" + query : "");
    }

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
