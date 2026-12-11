# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 22 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: Mockito/JUnit được thay bằng repository giả có ghi lời gọi và vài hàm assert; k6 + Kong + Redis được thay bằng 1.000 luồng Java gọi một server giả. Chạy `javac -encoding UTF-8 GenreServiceTestExam.java && java GenreServiceTestExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện **chặng kiểm chứng** của bài Hands-on Lab (Phụ lục F, Bước 5 và Thử thách 3): **tự viết 3 unit test** cho `GenreService`, không cần database, theo phong cách Mockito (`when`, `verify`, `verifyNoInteractions`, `never().save()`).

Harness ("JUnit runner", viết sẵn) chạy 3 test của bạn trên **bản đúng** và **3 bản cài lỗi** (kiểm thử đột biến). Test tốt phải **PASS với bản đúng** và **FAIL với bản lỗi tương ứng**. Một test rỗng thì PASS với mọi thứ, tức là không bắt được lỗi nào.

1. **TODO 1 – resolvesVietnameseNameToSlug:** `" Hành Động "` → slug `hanh-dong`, và repository **đã được gọi** với `findBySlug(hanh-dong)`.
2. **TODO 2 – blankNameStopsBeforeRepository:** tên toàn khoảng trắng → `IllegalArgumentException`, và repository **không bị chạm tới**.
3. **TODO 3 – duplicateNameIsBusinessConflict:** tên đã có → `ResourceConflictException` (409 nghiệp vụ, không phải 400), và **không gọi `save`**.
4. Chạy chương trình và đối chiếu 4 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Bốn bản cài đặt `GenreService`:

| Bản | Mô tả |
|---|---|
| ĐÚNG | Giống `GenreServiceImpl` + lab |
| BUG 1 | Tự "chuẩn hóa", không bỏ dấu |
| BUG 2 | Gọi repository trước khi kiểm tra đầu vào |
| BUG 3 | Lưu trước rồi mới kiểm tra trùng |

**Chỉ viết thân 3 hàm test.**

```java
import java.text.Normalizer;
import java.util.*;
import java.util.function.Supplier;

public class GenreServiceTestExam {
    // ----- giả lập Mockito + các bản cài đặt GenreService (đã viết sẵn) -----
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    static class ResourceConflictException extends RuntimeException { ResourceConflictException(String m) { super(m); } }
    record Genre(int id, String name, String slug) { }

    // "mock(GenreRepository.class)": trả dữ liệu đã stub và GHI LẠI mọi lời gọi
    static class MockGenreRepository {
        final Map<String, Genre> bySlug = new HashMap<>(); final Set<String> namesTaken = new HashSet<>();
        final List<String> calls = new ArrayList<>();
        Optional<Genre> findBySlug(String slug) { calls.add("findBySlug(" + slug + ")"); return Optional.ofNullable(bySlug.get(slug)); }
        boolean existsByNameIgnoreCase(String n) { calls.add("existsByNameIgnoreCase(" + n + ")"); return namesTaken.stream().anyMatch(x -> x.equalsIgnoreCase(n)); }
        boolean existsBySlug(String s) { calls.add("existsBySlug(" + s + ")"); return bySlug.containsKey(s); }
        Genre save(Genre g) { calls.add("save(" + g.name() + ")"); return g; }
    }
    // tiện ích kiểm thử (giống JUnit/Mockito)
    static void assertEquals(Object expected, Object actual) { if (!Objects.equals(expected, actual)) throw new AssertionError("expected " + expected + " but was " + actual); }
    static void assertThrows(Class<? extends Throwable> type, Runnable r) {
        try { r.run(); } catch (Throwable t) { if (type.isInstance(t)) return; throw new AssertionError("expected " + type.getSimpleName() + " but got " + t.getClass().getSimpleName()); }
        throw new AssertionError("expected " + type.getSimpleName() + " but nothing was thrown");
    }
    static void verifyCalled(MockGenreRepository repo, String call) { if (!repo.calls.contains(call)) throw new AssertionError("missing call " + call + ", calls=" + repo.calls); }
    static void verifyNoInteractions(MockGenreRepository repo) { if (!repo.calls.isEmpty()) throw new AssertionError("unexpected calls " + repo.calls); }
    static void verifyNeverSave(MockGenreRepository repo) { if (repo.calls.stream().anyMatch(c -> c.startsWith("save("))) throw new AssertionError("save was called"); }

    static String toSlug(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Không thể tạo slug từ chuỗi rỗng");
        String s = Normalizer.normalize(value.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (s.isBlank()) throw new IllegalArgumentException("Không thể tạo slug hợp lệ");
        return s;
    }
    interface GenreService { Genre resolveByName(String name); Genre createGenre(String name); }
    // Bản ĐÚNG – giống GenreServiceImpl + lab Phụ lục F
    static GenreService correct(MockGenreRepository repo) {
        return new GenreService() {
            public Genre resolveByName(String name) { String slug = toSlug(name); return repo.findBySlug(slug).orElseThrow(() -> new EntityNotFoundException("Không tìm thấy thể loại với slug: " + slug)); }
            public Genre createGenre(String name) {
                if (repo.existsByNameIgnoreCase(name)) throw new ResourceConflictException("Thể loại với tên '" + name + "' đã tồn tại");
                String slug = toSlug(name);
                if (repo.existsBySlug(slug)) throw new ResourceConflictException("Slug '" + slug + "' đã tồn tại");
                return repo.save(new Genre(99, name, slug));
            }
        };
    }
    // BUG 1: "chuẩn hóa" kiểu tự chế – không bỏ dấu
    static GenreService bugNoAccentRemoval(MockGenreRepository repo) {
        GenreService ok = correct(repo);
        return new GenreService() {
            public Genre resolveByName(String name) {
                if (name == null || name.isBlank()) throw new IllegalArgumentException("Không thể tạo slug từ chuỗi rỗng");
                String slug = name.trim().toLowerCase().replace(' ', '-');
                return repo.findBySlug(slug).orElseThrow(() -> new EntityNotFoundException("Không tìm thấy thể loại với slug: " + slug));
            }
            public Genre createGenre(String name) { return ok.createGenre(name); }
        };
    }
    // BUG 2: chạm repository TRƯỚC khi kiểm tra đầu vào
    static GenreService bugRepositoryBeforeValidation(MockGenreRepository repo) {
        GenreService ok = correct(repo);
        return new GenreService() {
            public Genre resolveByName(String name) { repo.existsByNameIgnoreCase(name); return ok.resolveByName(name); }
            public Genre createGenre(String name) { return ok.createGenre(name); }
        };
    }
    // BUG 3: lưu TRƯỚC rồi mới kiểm tra trùng
    static GenreService bugSaveBeforeCheck(MockGenreRepository repo) {
        GenreService ok = correct(repo);
        return new GenreService() {
            public Genre resolveByName(String name) { return ok.resolveByName(name); }
            public Genre createGenre(String name) {
                repo.save(new Genre(99, name, toSlug(name)));
                if (repo.existsByNameIgnoreCase(name)) throw new ResourceConflictException("Thể loại với tên '" + name + "' đã tồn tại");
                return new Genre(99, name, toSlug(name));
            }
        };
    }

    // TODO 1 : test resolvesVietnameseNameToSlug (Bước 5 của lab)
    // - stub: repo.bySlug.put("hanh-dong", new Genre(7, "Hành Động", "hanh-dong"))
    // - gọi svc.resolveByName(" Hành Động "); assertEquals("hanh-dong", kết quả.slug())
    // - verifyCalled(repo, "findBySlug(hanh-dong)")
    static void resolvesVietnameseNameToSlug(GenreService svc, MockGenreRepository repo) { }

    // TODO 2 : test blankNameStopsBeforeRepository (Bước 5 của lab)
    // - assertThrows(IllegalArgumentException.class, () -> svc.resolveByName("   ")); verifyNoInteractions(repo)
    static void blankNameStopsBeforeRepository(GenreService svc, MockGenreRepository repo) { }

    // TODO 3 : test duplicateNameIsBusinessConflict (Thử thách 3 của lab)
    // - stub: repo.namesTaken.add("Hành Động")
    // - assertThrows(ResourceConflictException.class, () -> svc.createGenre("Hành Động")); verifyNeverSave(repo)
    static void duplicateNameIsBusinessConflict(GenreService svc, MockGenreRepository repo) { }

    // ----- "JUnit runner" (đã viết sẵn): chạy 3 test trên từng bản cài đặt, mỗi test có repository mới -----
    interface Factory { GenreService create(MockGenreRepository r); }
    interface Test { void run(GenreService s, MockGenreRepository r); }
    static String runAll(Factory f) {
        List<Test> tests = List.of(GenreServiceTestExam::resolvesVietnameseNameToSlug, GenreServiceTestExam::blankNameStopsBeforeRepository,
                GenreServiceTestExam::duplicateNameIsBusinessConflict);
        List<String> out = new ArrayList<>();
        for (Test t : tests) {
            MockGenreRepository repo = new MockGenreRepository();
            try { t.run(f.create(repo), repo); out.add("PASS"); } catch (Throwable e) { out.add("FAIL"); }
        }
        return out.toString();
    }
    public static void main(String[] args) {
        System.out.println("1 bản ĐÚNG                     -> " + runAll(GenreServiceTestExam::correct));
        System.out.println("2 BUG không bỏ dấu              -> " + runAll(GenreServiceTestExam::bugNoAccentRemoval));
        System.out.println("3 BUG chạm repo trước kiểm tra  -> " + runAll(GenreServiceTestExam::bugRepositoryBeforeValidation));
        System.out.println("4 BUG lưu trước kiểm trùng      -> " + runAll(GenreServiceTestExam::bugSaveBeforeCheck));
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 bản ĐÚNG                     -> [PASS, PASS, PASS]
2 BUG không bỏ dấu              -> [FAIL, PASS, PASS]
3 BUG chạm repo trước kiểm tra  -> [PASS, FAIL, PASS]
4 BUG lưu trước kiểm trùng      -> [PASS, PASS, FAIL]
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** khẳng định thực nghiệm của báo cáo về giữ ghế khi tranh chấp: *1.000 request tranh một ghế → đúng 1 thành công, 999 xung đột*. Phải chứng minh bằng **hợp đồng phản hồi** chứ không chỉ đếm mã HTTP.

Báo cáo (Mục 7.2) ghi: *"HTTP 200 nhưng DTO rỗng. Lần đo đầu phát hiện response thiếu thuộc tính dù Redis đã có owner. Bổ sung Getter và kiểm tra cấu trúc JSON trong cả smoke/k6 giúp phát hiện lỗi hợp đồng; đếm status 200 riêng lẻ không đủ."* `docs/LOCAL_RUN_20261022.md` ghi lần chạy lỗi `20261022T032030Z-c0000f97` có `success=0, unexpected=1`.

Hãy viết:
- **`classify`**, đúng logic `k6/seat-lock-1000.js`:
  - HTTP 200 chỉ là `SUCCESS` khi DTO có đủ `showtimeId`, `seatIds` (đúng 1 ghế) và `expiresAt` ở tương lai.
  - 409 là `CONFLICT`.
  - Còn lại là `UNEXPECTED`.
- **`verify`**, đúng tiêu chí trong `scripts/demo.py`: số request, 1 thành công, n−1 xung đột, 0 bất thường, đúng 1 VU thắng, **chủ khóa Redis trùng VU thắng**, `0 < ttl ≤ 240`.

Lưu ý: 1.000 luồng Java gọi server giả, **không** phải k6/Kong/Redis thật.

```java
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
    static String classify(Response r) { return null; }

    // TODO (Phần B) 2 : verify(...) – y như scripts/demo.py (verification.json)
    // passed = requests == expectedRequests && success == 1 && conflicts == expectedRequests - 1 && unexpected == 0
    //          && winners có đúng 1 VU && redisOwner bằng "vu-" + VU thắng && 0 < ttl <= 240
    static boolean verify(int expectedRequests, int requests, int success, int conflicts, int unexpected,
                          List<Integer> winners, Object redisOwner, long ttl) { return false; }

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
```

**Kết quả cần thấy:** 6 dòng.
1. Server đúng: `1/999/0`, `passed=true`.
2. Server lỗi DTO rỗng: `success=0, unexpected=1`, Redis **vẫn có chủ** nhưng `passed=false`, đúng như sự cố 22/10.
3. `expiresAt` đã qua → `UNEXPECTED`.
4. 502 → `UNEXPECTED`.
5. Hai người thắng → không đạt.
6. Khóa đã mất → không đạt.

```text
1 server đúng (Lua nguyên tử, DTO đủ) -> requests=1000, success=1, conflicts=999, unexpected=0, redisCóChủ=true, chủTrùngVUThắng=true, ttl=240 | passed=true
2 server lỗi DTO rỗng (sự cố 22/10) -> requests=1000, success=0, conflicts=999, unexpected=1, redisCóChủ=true, chủTrùngVUThắng=false, ttl=240 | passed=false
3 HTTP 200 nhưng expiresAt đã qua -> UNEXPECTED
4 HTTP 502 từ Kong -> UNEXPECTED
5 tiêu chí với 2 người thắng -> passed=false
6 tiêu chí với TTL = -2 (khóa đã mất) -> passed=false
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
