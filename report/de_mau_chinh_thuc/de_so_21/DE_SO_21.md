# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 21 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: MovieGenreServiceImpl, Repository (MovieGenreId khóa kép), GlobalExceptionHandler và PostgreSQL (đếm câu SQL) được rút gọn thành hàm tĩnh/danh sách giả. Chạy `javac -encoding UTF-8 MovieGenreExam.java && java MovieGenreExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Mở rộng bài Hands-on Lab (Phụ lục F) từ bảng `genres` sang **quan hệ nhiều–nhiều phim ↔ thể loại** (`movie_genres`, khóa kép `MovieGenreId`), theo `MovieGenreServiceImpl` / `MovieGenreController` (`/movie-genres`):
- Gán thể loại cho phim **theo đúng thứ tự kiểm tra** trong source.
- Bỏ thể loại khỏi phim.
- Liệt kê thể loại của một phim.

1. **TODO 1 – createMovieGenre:**
   - Thiếu id → 400.
   - Thứ tự trong source: cặp đã có → 409; phim không có → 404; thể loại không có → 404.
   - Lưu xong trả `MovieGenreResponse`.
2. **TODO 2a – deleteMovieGenre:** cặp không tồn tại → 404.
3. **TODO 2b – getGenresByMovieId:** phim không có → 404; phim chưa gán thể loại → danh sách rỗng.
4. **TODO 3 – toResponse:** 400/404/409 trả message; còn lại → 500 "Lỗi hệ thống".
5. Chạy chương trình và đối chiếu 12 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

- Phim **M1**, **M2**.
- Thể loại 1 *Hành Động*, 2 *Hài*, 3 *Kinh Dị*.
- M1 đã gán sẵn *Kinh Dị*.

**Chỉ viết các hàm TODO.**

```java
import java.util.*;

public class MovieGenreExam {
    // ----- giả lập các lớp của CatalogService (đã viết sẵn) -----
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    static class ResourceConflictException extends RuntimeException { ResourceConflictException(String m) { super(m); } }
    record MovieGenreResponse(String movieId, int genreId, String genreName) { }
    record ApiError(int status, String error, String message) {
        @Override public String toString() { return "HTTP " + status + " {error=" + error + ", message=" + message + "}"; }
    }
    static final Set<String> movieRepository = new TreeSet<>();               // id phim
    static final Map<Integer, String> genreRepository = new TreeMap<>();      // id -> tên
    static final Set<String> movieGenreRepository = new TreeSet<>();          // khóa kép MovieGenreId: "movieId:genreId"
    static String key(String movieId, int genreId) { return movieId + ":" + genreId; }

    // TODO 1 : MovieGenreServiceImpl.createMovieGenre(movieId, genreId) – theo ĐÚNG thứ tự trong source
    // - movieId null/rỗng hoặc genreId null -> IllegalArgumentException("movieId và genreId không được để trống")  (thay @NotNull)
    // - cặp (movieId, genreId) đã có -> ResourceConflictException("Phim đã được gán thể loại này")
    // - không có phim  -> EntityNotFoundException("Không tìm thấy phim với id: " + movieId)
    // - không có genre -> EntityNotFoundException("Không tìm thấy thể loại với id: " + genreId)
    // - lưu cặp, trả new MovieGenreResponse(movieId, genreId, tên thể loại)
    static MovieGenreResponse createMovieGenre(String movieId, Integer genreId) { return null; }

    // TODO 2a : deleteMovieGenre(movieId, genreId)
    // - cặp không tồn tại -> EntityNotFoundException("Không tìm thấy quan hệ giữa phim " + movieId + " và thể loại " + genreId)
    // - xóa, trả "Đã bỏ thể loại " + genreId + " khỏi phim " + movieId
    static String deleteMovieGenre(String movieId, int genreId) { return null; }

    // TODO 2b : getGenresByMovieId(movieId)
    // - phim không tồn tại -> EntityNotFoundException("Không tìm thấy phim với id: " + movieId)
    // - trả danh sách TÊN thể loại của phim, theo genreId tăng dần (phim chưa có thể loại -> danh sách rỗng)
    static List<String> getGenresByMovieId(String movieId) { return null; }

    // TODO 3 : toResponse – IAE -> 400 "Bad Request"; EntityNotFoundException -> 404 "Not Found"; ResourceConflictException -> 409 "Conflict"
    //          (trả message); còn lại -> 500 "Internal Server Error", "Lỗi hệ thống"
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, int ok, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP " + ok + " " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        movieRepository.addAll(List.of("M1", "M2"));
        genreRepository.put(1, "Hành Động"); genreRepository.put(2, "Hài"); genreRepository.put(3, "Kinh Dị");
        movieGenreRepository.add(key("M1", 3));
        show("1 gán Hành Động (1) cho M1", 201, () -> createMovieGenre("M1", 1));
        show("2 gán lại Hành Động cho M1", 201, () -> createMovieGenre("M1", 1));
        show("3 gán thể loại 9 cho M1", 201, () -> createMovieGenre("M1", 9));
        show("4 gán Hài cho M9", 201, () -> createMovieGenre("M9", 2));
        show("5 gán khi thiếu genreId", 201, () -> createMovieGenre("M1", null));
        show("6 thể loại của M1", 200, () -> getGenresByMovieId("M1"));
        show("7 thể loại của M2 (chưa gán)", 200, () -> getGenresByMovieId("M2"));
        show("8 thể loại của M9", 200, () -> getGenresByMovieId("M9"));
        show("9 bỏ Kinh Dị (3) khỏi M1", 200, () -> deleteMovieGenre("M1", 3));
        show("10 bỏ Kinh Dị khỏi M1 lần nữa", 200, () -> deleteMovieGenre("M1", 3));
        show("11 thể loại của M1 sau khi bỏ", 200, () -> getGenresByMovieId("M1"));
        show("12 lỗi bất ngờ (NullPointerException)", 200, () -> { throw new NullPointerException("LazyInitializationException: could not initialize proxy"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 gán Hành Động (1) cho M1 -> HTTP 201 MovieGenreResponse[movieId=M1, genreId=1, genreName=Hành Động]
2 gán lại Hành Động cho M1 -> HTTP 409 {error=Conflict, message=Phim đã được gán thể loại này}
3 gán thể loại 9 cho M1 -> HTTP 404 {error=Not Found, message=Không tìm thấy thể loại với id: 9}
4 gán Hài cho M9 -> HTTP 404 {error=Not Found, message=Không tìm thấy phim với id: M9}
5 gán khi thiếu genreId -> HTTP 400 {error=Bad Request, message=movieId và genreId không được để trống}
6 thể loại của M1 -> HTTP 200 [Hành Động, Kinh Dị]
7 thể loại của M2 (chưa gán) -> HTTP 200 []
8 thể loại của M9 -> HTTP 404 {error=Not Found, message=Không tìm thấy phim với id: M9}
9 bỏ Kinh Dị (3) khỏi M1 -> HTTP 200 Đã bỏ thể loại 3 khỏi phim M1
10 bỏ Kinh Dị khỏi M1 lần nữa -> HTTP 404 {error=Not Found, message=Không tìm thấy quan hệ giữa phim M1 và thể loại 3}
11 thể loại của M1 sau khi bỏ -> HTTP 200 [Hành Động]
12 lỗi bất ngờ (NullPointerException) -> HTTP 500 {error=Internal Server Error, message=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** tối ưu truy vấn, khử N+1 bằng nạp theo lô (`IN`) và **đo bằng số câu SQL**.

Báo cáo (Mục 3.1) ghi:
- *"Tải lười quan hệ có thể gây N+1 khi duyệt danh sách cha rồi truy cập riêng từng tập con."*
- *"Báo cáo không đưa số câu SQL trước/sau khi chưa có output đo tương ứng."*

Phần này đo đúng chỗ còn thiếu đó: liệt kê phim kèm thể loại.

Hãy viết `listMoviesWithGenres`:
- 1 câu lấy phim.
- Chia id phim thành các lô 3 phần tử (như `hibernate.default_batch_fetch_size` / `@BatchSize`), mỗi lô **một** câu `IN`.
- Ghép kết quả giữ đúng thứ tự phim.
- Không có phim thì **không** được sinh câu `IN ()`.

Lưu ý: mỗi lời gọi repository giả được ghi vào `sqlLog` như một câu SQL; không phải PostgreSQL thật.

```java
import java.util.*;

public class NPlusOneExam {
    // ----- giả lập PostgreSQL + Repository, mỗi lời gọi = 1 câu SQL (đã viết sẵn) -----
    record MovieGenreRow(String movieId, String genreName) { }
    static final List<String> movies = new ArrayList<>();                       // bảng movies (đã sắp)
    static final List<MovieGenreRow> movieGenres = new ArrayList<>();           // bảng movie_genres JOIN genres
    static final List<String> sqlLog = new ArrayList<>();
    static List<String> findAllMovies() { sqlLog.add("SELECT * FROM movies"); return List.copyOf(movies); }
    static List<String> findGenreNamesByMovieId(String movieId) {
        sqlLog.add("SELECT ... WHERE movie_id = '" + movieId + "'");
        return movieGenres.stream().filter(r -> r.movieId().equals(movieId)).map(MovieGenreRow::genreName).toList();
    }
    static List<MovieGenreRow> findByMovieIdIn(List<String> movieIds) {
        if (movieIds.isEmpty()) throw new IllegalArgumentException("SQL lỗi cú pháp: WHERE movie_id IN ()");
        sqlLog.add("SELECT ... WHERE movie_id IN " + movieIds);
        return movieGenres.stream().filter(r -> movieIds.contains(r.movieId())).toList();
    }
    // Cách đang gây N+1 (đã viết sẵn): 1 câu lấy phim + 1 câu cho MỖI phim
    static Map<String, List<String>> listMoviesWithGenresNaive() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (String m : findAllMovies()) out.put(m, findGenreNamesByMovieId(m));
        return out;
    }

    static final int BATCH_SIZE = 3; // giống hibernate.default_batch_fetch_size / @BatchSize(size = 3)

    // TODO (Phần B): listMoviesWithGenres() – nạp theo lô để tránh N+1
    // - 1 câu findAllMovies(); KHÔNG có phim -> trả map rỗng, KHÔNG gọi findByMovieIdIn (IN () là SQL sai)
    // - chia danh sách id thành các lô tối đa BATCH_SIZE phần tử, mỗi lô gọi findByMovieIdIn ĐÚNG 1 lần
    // - kết quả: LinkedHashMap giữ thứ tự phim như findAllMovies; mỗi phim -> danh sách tên thể loại theo thứ tự hàng trả về;
    //   phim không có thể loại -> danh sách rỗng
    static Map<String, List<String>> listMoviesWithGenres() { return Map.of(); }

    static void show(String label, Map<String, List<String>> result) {
        System.out.println(label + " -> " + result + " | số câu SQL=" + sqlLog.size());
    }
    public static void main(String[] args) {
        movies.addAll(List.of("Dune", "Inception", "Mai", "Oppenheimer", "Avengers", "Interstellar", "Lật Mặt 8"));
        movieGenres.addAll(List.of(new MovieGenreRow("Dune", "Khoa Học Viễn Tưởng"), new MovieGenreRow("Inception", "Hành Động"),
                new MovieGenreRow("Inception", "Khoa Học Viễn Tưởng"), new MovieGenreRow("Mai", "Tâm Lý"),
                new MovieGenreRow("Avengers", "Hành Động"), new MovieGenreRow("Interstellar", "Khoa Học Viễn Tưởng"),
                new MovieGenreRow("Lật Mặt 8", "Hành Động"), new MovieGenreRow("Lật Mặt 8", "Gia Đình")));
        Map<String, List<String>> naive = listMoviesWithGenresNaive();
        show("1 [cách cũ] N+1 với 7 phim", naive);
        sqlLog.clear();
        Map<String, List<String>> batched = listMoviesWithGenres();
        show("2 nạp theo lô 3", batched);
        System.out.println("3 kết quả giống nhau? " + naive.equals(batched) + " | các câu: " + sqlLog);
        sqlLog.clear(); movies.clear();
        show("4 không có phim nào", listMoviesWithGenres());
    }
}
```

**Kết quả cần thấy:** 4 dòng.
1. Cách cũ: **8** câu SQL (1 + 7).
2. Nạp theo lô: **4** câu (1 + ⌈7/3⌉).
3. Hai cách cho kết quả **giống hệt** (`true`), liệt kê các câu `IN`.
4. Không có phim: 1 câu, không lỗi.

```text
1 [cách cũ] N+1 với 7 phim -> {Dune=[Khoa Học Viễn Tưởng], Inception=[Hành Động, Khoa Học Viễn Tưởng], Mai=[Tâm Lý], Oppenheimer=[], Avengers=[Hành Động], Interstellar=[Khoa Học Viễn Tưởng], Lật Mặt 8=[Hành Động, Gia Đình]} | số câu SQL=8
2 nạp theo lô 3 -> {Dune=[Khoa Học Viễn Tưởng], Inception=[Hành Động, Khoa Học Viễn Tưởng], Mai=[Tâm Lý], Oppenheimer=[], Avengers=[Hành Động], Interstellar=[Khoa Học Viễn Tưởng], Lật Mặt 8=[Hành Động, Gia Đình]} | số câu SQL=4
3 kết quả giống nhau? true | các câu: [SELECT * FROM movies, SELECT ... WHERE movie_id IN [Dune, Inception, Mai], SELECT ... WHERE movie_id IN [Oppenheimer, Avengers, Interstellar], SELECT ... WHERE movie_id IN [Lật Mặt 8]]
4 không có phim nào -> {} | số câu SQL=1
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
