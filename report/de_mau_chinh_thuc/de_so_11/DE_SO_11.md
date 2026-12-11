# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 11 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: MovieServiceImpl, GlobalExceptionHandler và proxy cache của Spring được rút gọn thành hàm tĩnh/lớp nhỏ, Redis thay bằng `HashMap` có TTL theo đồng hồ giả. Chạy `javac -encoding UTF-8 MovieExam.java && java MovieExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện chức năng **xem và sửa phim** của CatalogService:
- `MovieServiceImpl` tìm phim qua Repository (không có thì 404) và kiểm dữ liệu sửa phim theo đúng thứ tự.
- Trạng thái chiếu chỉ được đi **tiến** (COMING_SOON → NOW_SHOWING → ENDED).
- `GlobalExceptionHandler` trả 400/404/409/500 thống nhất, không lộ chi tiết lỗi hệ thống.

1. **TODO 1 – getMovieById:** id rỗng → 400; không tìm thấy → `EntityNotFoundException` (404).
2. **TODO 2a – updateMovie:**
   - Kiểm theo thứ tự: tên không rỗng; thời lượng > 0; ngày kết thúc không trước ngày phát hành.
   - Lưu tên đã `trim`, **giữ nguyên** `id` và `showingStatus`.
3. **TODO 2b – updateShowingStatus:**
   - Trùng trạng thái hiện tại → `IllegalStateException`.
   - Không phải bước kế tiếp (nhảy cóc hoặc đi lùi) → `IllegalStateException`.
4. **TODO 3 – toResponse:**
   - `IllegalArgumentException` → 400.
   - `EntityNotFoundException` → 404.
   - `IllegalStateException` → 409.
   - Còn lại → 500 "Lỗi hệ thống".
5. Chạy chương trình và đối chiếu 10 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Kho phim có sẵn:
- **M1** *Dune: Part Two* – 166 phút, phát hành 20/11/2026, kết thúc 31/12/2026, trạng thái `COMING_SOON`.
- **M2** *Inception* – trạng thái `ENDED`.

**Chỉ viết các hàm TODO.**

```java
import java.time.LocalDate;
import java.util.*;

public class MovieExam {
    // ----- giả lập các lớp của CatalogService (đã viết sẵn) -----
    enum ShowingStatus { COMING_SOON, NOW_SHOWING, ENDED }
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    record Movie(String id, String title, int durationMinutes, LocalDate releaseDate, LocalDate endDate, ShowingStatus showingStatus) { }
    record MovieUpdateRequest(String title, Integer durationMinutes, LocalDate releaseDate, LocalDate endDate) { }
    record ApiError(int status, String error, String message) {
        @Override public String toString() { return "HTTP " + status + " {error=" + error + ", message=" + message + "}"; }
    }
    // fake MovieRepository (Spring Data JPA)
    static final Map<String, Movie> movieRepository = new LinkedHashMap<>();
    static Optional<Movie> findById(String id) { return Optional.ofNullable(movieRepository.get(id)); }
    static Movie save(Movie m) { movieRepository.put(m.id(), m); return m; }

    // TODO 1 : MovieServiceImpl.getMovieById(movieId)
    // - movieId null hoặc rỗng -> IllegalArgumentException("Id phim không hợp lệ")
    // - không tìm thấy -> EntityNotFoundException("Không tìm thấy movie với id: " + movieId)
    static Movie getMovieById(String movieId) { return null; }

    // TODO 2a : MovieServiceImpl.updateMovie(movieId, request) – dùng lại getMovieById để tìm phim (404 nếu không có)
    // Kiểm theo ĐÚNG thứ tự, sai ở đâu ném IllegalArgumentException ở đó:
    // - title null/rỗng                      -> "Tên phim không được để trống"
    // - durationMinutes null hoặc <= 0       -> "Thời lượng phải lớn hơn 0"
    // - releaseDate, endDate đều có và endDate trước releaseDate -> "Ngày kết thúc không được trước ngày phát hành"
    // - hợp lệ: lưu Movie mới (title đã trim, GIỮ NGUYÊN id và showingStatus), trả về Movie đã lưu
    static Movie updateMovie(String movieId, MovieUpdateRequest r) { return null; }

    // TODO 2b : updateShowingStatus(movieId, next) – chỉ cho đi TIẾN: COMING_SOON -> NOW_SHOWING -> ENDED
    // - next null -> IllegalArgumentException("Trạng thái chiếu không hợp lệ")
    // - next == trạng thái hiện tại -> IllegalStateException("Phim đã ở trạng thái " + next)
    // - không phải bước kế tiếp -> IllegalStateException("Không thể chuyển trạng thái từ " + cur + " sang " + next)
    // - hợp lệ: lưu và trả Movie với trạng thái mới
    static Movie updateShowingStatus(String movieId, ShowingStatus next) { return null; }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    // IllegalArgumentException -> 400 "Bad Request"; EntityNotFoundException -> 404 "Not Found";
    // IllegalStateException    -> 409 "Conflict"   (ba loại trên trả message của ngoại lệ)
    // còn lại -> 500 "Internal Server Error", "Lỗi hệ thống" (KHÔNG trả message gốc)
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        save(new Movie("M1", "Dune: Part Two", 166, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 12, 31), ShowingStatus.COMING_SOON));
        save(new Movie("M2", "Inception", 148, LocalDate.of(2010, 7, 16), null, ShowingStatus.ENDED));
        show("1 lấy M1", () -> getMovieById("M1"));
        show("2 lấy M9", () -> getMovieById("M9"));
        show("3 lấy id rỗng", () -> getMovieById(" "));
        show("4 sửa M1", () -> updateMovie("M1", new MovieUpdateRequest("  Dune: Part Two (IMAX)  ", 166, LocalDate.of(2026, 11, 20), LocalDate.of(2027, 1, 15))));
        show("5 sửa M1 thời lượng 0", () -> updateMovie("M1", new MovieUpdateRequest("Dune", 0, null, null)));
        show("6 sửa M1 ngày kết thúc trước", () -> updateMovie("M1", new MovieUpdateRequest("Dune", 166, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 1))));
        show("7 M1 COMING_SOON -> ENDED", () -> updateShowingStatus("M1", ShowingStatus.ENDED));
        show("8 M1 COMING_SOON -> NOW_SHOWING", () -> updateShowingStatus("M1", ShowingStatus.NOW_SHOWING));
        show("9 M2 ENDED -> ENDED", () -> updateShowingStatus("M2", ShowingStatus.ENDED));
        show("10 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("jdbc:postgresql://10.0.0.7:5432/cgv"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 lấy M1 -> HTTP 200 Movie[id=M1, title=Dune: Part Two, durationMinutes=166, releaseDate=2026-11-20, endDate=2026-12-31, showingStatus=COMING_SOON]
2 lấy M9 -> HTTP 404 {error=Not Found, message=Không tìm thấy movie với id: M9}
3 lấy id rỗng -> HTTP 400 {error=Bad Request, message=Id phim không hợp lệ}
4 sửa M1 -> HTTP 200 Movie[id=M1, title=Dune: Part Two (IMAX), durationMinutes=166, releaseDate=2026-11-20, endDate=2027-01-15, showingStatus=COMING_SOON]
5 sửa M1 thời lượng 0 -> HTTP 400 {error=Bad Request, message=Thời lượng phải lớn hơn 0}
6 sửa M1 ngày kết thúc trước -> HTTP 400 {error=Bad Request, message=Ngày kết thúc không được trước ngày phát hành}
7 M1 COMING_SOON -> ENDED -> HTTP 409 {error=Conflict, message=Không thể chuyển trạng thái từ COMING_SOON sang ENDED}
8 M1 COMING_SOON -> NOW_SHOWING -> HTTP 200 Movie[id=M1, title=Dune: Part Two (IMAX), durationMinutes=166, releaseDate=2026-11-20, endDate=2027-01-15, showingStatus=NOW_SHOWING]
9 M2 ENDED -> ENDED -> HTTP 409 {error=Conflict, message=Phim đã ở trạng thái ENDED}
10 lỗi bất ngờ (NullPointerException) -> HTTP 500 {error=Internal Server Error, message=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** cache-aside bằng Redis với `@Cacheable`/`@CacheEvict`, giới hạn TTL và vô hiệu hóa khi dữ liệu đổi.

Báo cáo (Mục 3.4) ghi:
- *"@Cacheable trên getMovieById() dùng khóa ID"*.
- *"RedisCacheManager giới hạn TTL … chi tiết phim hai giờ"*.
- *"Các thao tác tạo/cập nhật phim có @CacheEvict xóa vùng cache phim"*.

Báo cáo cũng nhắc đây là cơ chế **proxy AOP** (Mục 2.4).

Hãy tự viết hai method của `CachingProxy`, mô phỏng proxy mà Spring sinh ra quanh `MovieServiceImpl`:
- `getMovieById`: đọc cache trước; trượt thì gọi bean thật rồi lưu với TTL. Bean thật ném ngoại lệ thì **không** lưu gì.
- `updateMovie`: gọi bean thật, **thành công rồi mới** xóa toàn bộ vùng `movies:detail` (`allEntries = true`).

Dòng 8 cho thấy giới hạn của proxy: gọi `this.getMovieById` bên trong bean thì **không** đi qua cache.

Lưu ý: đây là mô phỏng bằng `HashMap` và đồng hồ giả, không phải Redis thật. `dbReads` đếm số lần thật sự đọc DB.

```java
import java.util.*;

public class MovieCacheExam {
    // ----- giả lập Redis cache + MovieServiceImpl (đã viết sẵn) -----
    static long now = 0; // đồng hồ giả (giây)
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    record Movie(String id, String title) { }
    record Entry(Movie value, long expiresAt) { }
    // RedisCacheManager: key dạng "<cacheName>::<key>", có TTL
    static class FakeRedisCache {
        final Map<String, Entry> data = new HashMap<>();
        Movie get(String key) { Entry e = data.get(key); return (e == null || e.expiresAt() <= now) ? null : e.value(); }
        void put(String key, Movie v, long ttlSeconds) { data.put(key, new Entry(v, now + ttlSeconds)); }
        void evictAll(String cacheName) { data.keySet().removeIf(k -> k.startsWith(cacheName + "::")); }
    }
    // Bean thật: mọi lần gọi getMovieById đều đọc DB
    static class MovieServiceTarget {
        final Map<String, Movie> db = new HashMap<>();
        int dbReads = 0;
        Movie getMovieById(String id) {
            dbReads++;
            Movie m = db.get(id);
            if (m == null) throw new EntityNotFoundException("Không tìm thấy movie với id: " + id);
            return m;
        }
        Movie updateMovie(String id, String title) {
            if (!db.containsKey(id)) throw new EntityNotFoundException("Không tìm thấy movie với id: " + id);
            Movie m = new Movie(id, title); db.put(id, m); return m;
        }
        // gọi nội bộ this.getMovieById -> KHÔNG đi qua proxy
        List<Movie> getTwiceInternally(String id) { return List.of(this.getMovieById(id), this.getMovieById(id)); }
    }

    static final long TTL = 7200; // giây = 2 giờ, đúng TTL "movies:detail" trong RedisConfig
    static final String CACHE = "movies:detail";

    // Proxy mà Spring AOP sinh ra quanh MovieServiceImpl
    static class CachingProxy {
        final MovieServiceTarget target; final FakeRedisCache cache;
        CachingProxy(MovieServiceTarget t, FakeRedisCache c) { target = t; cache = c; }

        // TODO (Phần B) 1 : @Cacheable(value = "movies:detail", key = "#movieId")
        // - key = CACHE + "::" + movieId; cache còn hạn -> trả luôn, KHÔNG gọi target
        // - cache trượt -> gọi target.getMovieById; thành công thì put với TTL rồi trả về
        // - target ném ngoại lệ -> để ngoại lệ đi tiếp, KHÔNG cache gì
        Movie getMovieById(String movieId) { return null; }

        // TODO (Phần B) 2 : @CacheEvict(value = "movies:detail", allEntries = true) – mặc định xóa SAU khi method chạy THÀNH CÔNG
        // - gọi target.updateMovie; thành công thì evictAll(CACHE) rồi trả kết quả; target ném lỗi thì KHÔNG xóa cache
        Movie updateMovie(String movieId, String title) { return null; }

        List<Movie> getTwiceInternally(String id) { return target.getTwiceInternally(id); } // proxy không có advice cho method này
    }

    interface Action { Object run(); }
    static void show(String label, MovieServiceTarget t, Action a) {
        String r;
        try { r = String.valueOf(a.run()); } catch (RuntimeException e) { r = e.getClass().getSimpleName() + ": " + e.getMessage(); }
        System.out.println(label + " -> " + r + " | dbReads=" + t.dbReads);
    }
    public static void main(String[] args) {
        MovieServiceTarget target = new MovieServiceTarget();
        target.db.put("M1", new Movie("M1", "Dune: Part Two"));
        CachingProxy svc = new CachingProxy(target, new FakeRedisCache());
        show("1 lấy M1 lần 1", target, () -> svc.getMovieById("M1"));
        show("2 lấy M1 lần 2", target, () -> svc.getMovieById("M1"));
        show("3 sửa M1 rồi lấy lại", target, () -> { svc.updateMovie("M1", "Dune: Part Two (IMAX)"); return svc.getMovieById("M1"); });
        show("4 sửa M9 (lỗi) rồi lấy M1", target, () -> { try { svc.updateMovie("M9", "X"); } catch (EntityNotFoundException ignored) { } return svc.getMovieById("M1"); });
        now += 7201;
        show("5 sau 7201 giây (quá TTL 2 giờ) lấy M1", target, () -> svc.getMovieById("M1"));
        show("6 lấy M404 lần 1", target, () -> svc.getMovieById("M404"));
        show("7 lấy M404 lần 2", target, () -> svc.getMovieById("M404"));
        show("8 self-invocation gọi 2 lần", target, () -> svc.getTwiceInternally("M1").size() + " phim");
    }
}
```

**Kết quả cần thấy:** 8 dòng.
- Lần đọc thứ 2 không chạm DB.
- Sửa xong đọc lại thấy tên mới.
- Sửa lỗi (M9) thì cache **vẫn còn** (`dbReads` không tăng).
- Quá TTL thì đọc lại DB.
- Phim không tồn tại thì đọc DB **cả hai lần** (lỗi không bị cache).
- Self-invocation đọc DB 2 lần.

```text
1 lấy M1 lần 1 -> Movie[id=M1, title=Dune: Part Two] | dbReads=1
2 lấy M1 lần 2 -> Movie[id=M1, title=Dune: Part Two] | dbReads=1
3 sửa M1 rồi lấy lại -> Movie[id=M1, title=Dune: Part Two (IMAX)] | dbReads=2
4 sửa M9 (lỗi) rồi lấy M1 -> Movie[id=M1, title=Dune: Part Two (IMAX)] | dbReads=2
5 sau 7201 giây (quá TTL 2 giờ) lấy M1 -> Movie[id=M1, title=Dune: Part Two (IMAX)] | dbReads=3
6 lấy M404 lần 1 -> EntityNotFoundException: Không tìm thấy movie với id: M404 | dbReads=4
7 lấy M404 lần 2 -> EntityNotFoundException: Không tìm thấy movie với id: M404 | dbReads=5
8 self-invocation gọi 2 lần -> 2 phim | dbReads=7
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
