import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

public class K6VerifyExam {
    // ----- giả lập POST /api/v1/bookings/seat-locks qua Kong + Redis (đã viết sẵn) -----
    record Response(int vu, int status, Map<String, Object> body) { }
    static final String SHOWTIME = "st-2026", SEAT = "seat-A7";
    interface Server { Response handle(int vu); Map<String, Object> redis(); }
    // Bản đúng: Lua nguyên tử (mô phỏng bằng synchronized), DTO có đủ getter
    static Server correctServer() {
        Map<String, Object> redis = new HashMap<>();
        return new Server() {
            public synchronized Response handle(int vu) {
                if (redis.containsKey("owner")) return new Response(vu, 409, Map.of("status", 409, "message", "Ghế đã có người khác giữ chỗ!"));
                redis.put("owner", "vu-" + vu); redis.put("ttl", 240L);
                Map<String, Object> data = Map.of("showtimeId", SHOWTIME, "seatIds", List.of(SEAT), "expiresAt", Instant.now().plusSeconds(240).toString());
                return new Response(vu, 200, Map.of("status", 200, "data", data));
            }
            public Map<String, Object> redis() { return redis; }
        };
    }
    // Sự cố thật (báo cáo 7.2, RUN 20261022T032030Z-c0000f97): SeatLockResponse thiếu getter -> HTTP 200 nhưng data rỗng
    static Server emptyDtoServer() {
        Server ok = correctServer();
        return new Server() {
            public Response handle(int vu) { Response r = ok.handle(vu); return r.status() == 200 ? new Response(vu, 200, Map.of("status", 200, "data", Map.of())) : r; }
            public Map<String, Object> redis() { return ok.redis(); }
        };
    }
    static List<Response> runK6(Server server, int vus) throws Exception {   // mỗi VU gửi đúng 1 request, không retry
        ExecutorService pool = Executors.newFixedThreadPool(100);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Response>> fs = new ArrayList<>();
        for (int vu = 1; vu <= vus; vu++) { final int v = vu; fs.add(pool.submit(() -> { start.await(); return server.handle(v); })); }
        start.countDown();
        List<Response> out = new ArrayList<>();
        for (Future<Response> f : fs) out.add(f.get());
        pool.shutdown();
        return out;
    }

    // TODO (Phần B) 1 : classify(response) – y như k6/seat-lock-1000.js
    // - "SUCCESS" chỉ khi: status HTTP 200 VÀ body.status == 200 VÀ body.data.showtimeId == SHOWTIME
    //   VÀ body.data.seatIds là List đúng 1 phần tử bằng SEAT VÀ body.data.expiresAt là chuỗi Instant hợp lệ, ở tương lai
    //   (mọi lỗi khi đọc/ép kiểu -> coi như không hợp lệ)
    // - "CONFLICT" khi status HTTP 409
    // - còn lại "UNEXPECTED" (kể cả HTTP 200 mà DTO thiếu dữ liệu)
    // @STUB return null;
    static String classify(Response r) {
        if (r.status() == 200) {
            try {
                Map<?, ?> data = (Map<?, ?>) r.body().get("data");
                List<?> seats = (List<?>) data.get("seatIds");
                boolean valid = Integer.valueOf(200).equals(r.body().get("status")) && SHOWTIME.equals(data.get("showtimeId"))
                        && seats != null && seats.size() == 1 && SEAT.equals(seats.get(0))
                        && Instant.parse((String) data.get("expiresAt")).isAfter(Instant.now());
                if (valid) return "SUCCESS";
            } catch (RuntimeException ignored) { }
            return "UNEXPECTED";
        }
        return r.status() == 409 ? "CONFLICT" : "UNEXPECTED";
    }

    // TODO (Phần B) 2 : verify(...) – y như scripts/demo.py (verification.json)
    // passed = requests == expectedRequests && success == 1 && conflicts == expectedRequests - 1 && unexpected == 0
    //          && winners có đúng 1 VU && redisOwner bằng "vu-" + VU thắng && 0 < ttl <= 240
    // @STUB return false;
    static boolean verify(int expectedRequests, int requests, int success, int conflicts, int unexpected,
                          List<Integer> winners, Object redisOwner, long ttl) {
        return requests == expectedRequests && success == 1 && conflicts == expectedRequests - 1 && unexpected == 0
                && winners.size() == 1 && ("vu-" + winners.get(0)).equals(redisOwner) && ttl > 0 && ttl <= 240;
    }

    static void report(String label, Server server) throws Exception {
        List<Response> rs = runK6(server, 1000);
        int success = 0, conflicts = 0, unexpected = 0; List<Integer> winners = new ArrayList<>();
        for (Response r : rs) {
            String c = String.valueOf(classify(r));
            if (c.equals("SUCCESS")) { success++; winners.add(r.vu()); }
            else if (c.equals("CONFLICT")) conflicts++;
            else unexpected++;
        }
        Object owner = server.redis().get("owner");
        long ttl = (long) server.redis().getOrDefault("ttl", -2L);
        boolean passed = verify(1000, rs.size(), success, conflicts, unexpected, winners, owner, ttl);
        boolean ownerMatches = winners.size() == 1 && ("vu-" + winners.get(0)).equals(owner);
        System.out.println(label + " -> requests=" + rs.size() + ", success=" + success + ", conflicts=" + conflicts + ", unexpected=" + unexpected
                + ", redisCóChủ=" + (owner != null) + ", chủTrùngVUThắng=" + ownerMatches + ", ttl=" + ttl + " | passed=" + passed);
    }
    public static void main(String[] args) throws Exception {
        report("1 server đúng (Lua nguyên tử, DTO đủ)", correctServer());
        report("2 server lỗi DTO rỗng (sự cố 22/10)", emptyDtoServer());
        Response bad = new Response(5, 200, Map.of("status", 200, "data", Map.of("showtimeId", SHOWTIME, "seatIds", List.of(SEAT), "expiresAt", "2020-01-01T00:00:00Z")));
        System.out.println("3 HTTP 200 nhưng expiresAt đã qua -> " + classify(bad));
        System.out.println("4 HTTP 502 từ Kong -> " + classify(new Response(6, 502, Map.of())));
        System.out.println("5 tiêu chí với 2 người thắng -> passed=" + verify(1000, 1000, 2, 998, 0, List.of(8, 9), "vu-8", 237));
        System.out.println("6 tiêu chí với TTL = -2 (khóa đã mất) -> passed=" + verify(1000, 1000, 1, 999, 0, List.of(8), "vu-8", -2));
    }
}
