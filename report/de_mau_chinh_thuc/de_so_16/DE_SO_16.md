# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 16 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: MovieSpecification.containsKeyword + phân trang, GlobalExceptionHandler, analyzer và truy vấn multi_match của Elasticsearch được rút gọn thành hàm tĩnh. Chạy `javac -encoding UTF-8 MovieSearchSqlExam.java && java MovieSearchSqlExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện **truy vấn dự phòng bằng SQL** mà `MovieServiceImpl.searchMovies` dùng khi Elasticsearch lỗi:
- `MovieSpecification.containsKeyword` (giống `LIKE %từ khóa%` trên tiêu đề, tên gốc, đạo diễn), cộng thêm lọc trạng thái chiếu.
- Phân trang theo `Pageable` của Spring Data (trang bắt đầu từ **0**) nhưng trả `PageResponse` cho client (trang bắt đầu từ **1**).

1. **TODO 1 – toPageable:**
   - Mặc định trang 1, cỡ 12.
   - Trang < 1 hoặc cỡ < 1 → 400. Cỡ > 50 thì dùng 50.
   - Đổi sang `pageIndex = page − 1`.
2. **TODO 2 – search:**
   - Từ khóa rỗng → không lọc. Ngược lại so khớp chứa chuỗi, không phân biệt hoa thường; trường `null` coi như không khớp.
   - Lọc thêm `status` nếu có.
   - Sắp `releaseDate` giảm dần, trùng thì `title` tăng dần.
   - Cắt trang; tính `totalPages = ⌈totalElements / pageSize⌉`.
3. **TODO 3 – toResponse:** `IllegalArgumentException` → 400; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 10 dòng kết quả. Dòng 9–10 cho thấy **giới hạn của LIKE**: gõ sai hoặc gõ không dấu thì không ra kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

7 phim:
- Ba phim của Christopher Nolan: *Inception* 2010, *Interstellar* 2014, *Oppenheimer* 2023.
- *Dune: Part Two* (NOW_SHOWING).
- *Người Nhện: Không Còn Nhà* (tên gốc *Spider-Man: No Way Home*).
- *Avengers: Doomsday* (đạo diễn `null`).
- *Mai*.

**Chỉ viết các hàm TODO.**

```java
import java.time.LocalDate;
import java.util.*;
import java.util.stream.*;

public class MovieSearchSqlExam {
    // ----- giả lập các lớp của CatalogService / CommonDTO (đã viết sẵn) -----
    record Movie(String id, String title, String originalTitle, String director, LocalDate releaseDate, String showingStatus) { }
    record Pageable(int pageIndex, int pageSize) { }                       // pageIndex bắt đầu từ 0 (Spring Data)
    record PageResponse(List<String> data, int pageNumber, int pageSize, int totalPages, long totalElements) { } // pageNumber bắt đầu từ 1
    record ApiError(int status, String error, String message) {
        @Override public String toString() { return "HTTP " + status + " {error=" + error + ", message=" + message + "}"; }
    }
    static final List<Movie> movieRepository = new ArrayList<>();

    // TODO 1 : chuyển tham số API (page bắt đầu từ 1) sang Pageable (pageIndex bắt đầu từ 0)
    // - page null -> 1; size null -> 12
    // - page < 1 -> IllegalArgumentException("page phải lớn hơn hoặc bằng 1")
    // - size < 1 -> IllegalArgumentException("size phải lớn hơn hoặc bằng 1"); size > 50 -> dùng 50 (giới hạn tải)
    static Pageable toPageable(Integer page, Integer size) { return null; }

    // TODO 2 : truy vấn dự phòng của MovieServiceImpl.searchMovies = MovieSpecification.containsKeyword + phân trang
    // - keyword null/rỗng -> không lọc theo từ khóa (cb.conjunction())
    // - ngược lại: lower(title) / lower(originalTitle) / lower(director) CHỨA keyword.trim().toLowerCase() (giống LIKE %kw%)
    //   (trường có thể null -> coi như không khớp)
    // - status khác null -> chỉ lấy phim có showingStatus bằng status
    // - sắp xếp releaseDate giảm dần, trùng thì title tăng dần
    // - cắt trang theo pageable; trả PageResponse(danh sách title, pageIndex + 1, pageSize, totalPages, totalElements)
    //   totalPages = ceil(totalElements / pageSize)
    static PageResponse search(String keyword, String status, Pageable pageable) { return null; }

    // TODO 3 : toResponse – IllegalArgumentException -> 400 "Bad Request" (message); còn lại -> 500 "Internal Server Error", "Lỗi hệ thống"
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        movieRepository.add(new Movie("1", "Inception", "Inception", "Christopher Nolan", LocalDate.of(2010, 7, 16), "ENDED"));
        movieRepository.add(new Movie("2", "Interstellar", "Interstellar", "Christopher Nolan", LocalDate.of(2014, 11, 7), "ENDED"));
        movieRepository.add(new Movie("3", "Dune: Part Two", "Dune: Part Two", "Denis Villeneuve", LocalDate.of(2026, 11, 20), "NOW_SHOWING"));
        movieRepository.add(new Movie("4", "Người Nhện: Không Còn Nhà", "Spider-Man: No Way Home", "Jon Watts", LocalDate.of(2021, 12, 17), "ENDED"));
        movieRepository.add(new Movie("5", "Avengers: Doomsday", "Avengers: Doomsday", null, LocalDate.of(2026, 12, 18), "COMING_SOON"));
        movieRepository.add(new Movie("6", "Mai", "Mai", "Trấn Thành", LocalDate.of(2024, 2, 10), "ENDED"));
        movieRepository.add(new Movie("7", "Oppenheimer", "Oppenheimer", "Christopher Nolan", LocalDate.of(2023, 7, 21), "ENDED"));
        show("1 keyword=nolan, trang 1 cỡ 2", () -> search("nolan", null, toPageable(1, 2)));
        show("2 keyword=nolan, trang 2 cỡ 2", () -> search("nolan", null, toPageable(2, 2)));
        show("3 keyword='  SPIDER ' (tên gốc)", () -> search("  SPIDER ", null, toPageable(null, null)));
        show("4 không keyword, status=NOW_SHOWING", () -> search(null, "NOW_SHOWING", toPageable(1, 12)));
        show("5 không keyword, cỡ 100", () -> search("", null, toPageable(1, 100)));
        show("6 page=0", () -> search("nolan", null, toPageable(0, 12)));
        show("7 size=0", () -> search("nolan", null, toPageable(1, 0)));
        show("8 keyword=watts (đạo diễn null ở phim 5)", () -> search("watts", null, toPageable(1, 12)));
        show("9 keyword=incepton (gõ sai)", () -> search("incepton", null, toPageable(1, 12)));
        show("10 keyword=nguoi nhen (không dấu)", () -> search("nguoi nhen", null, toPageable(1, 12)));
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 keyword=nolan, trang 1 cỡ 2 -> HTTP 200 PageResponse[data=[Oppenheimer, Interstellar], pageNumber=1, pageSize=2, totalPages=2, totalElements=3]
2 keyword=nolan, trang 2 cỡ 2 -> HTTP 200 PageResponse[data=[Inception], pageNumber=2, pageSize=2, totalPages=2, totalElements=3]
3 keyword='  SPIDER ' (tên gốc) -> HTTP 200 PageResponse[data=[Người Nhện: Không Còn Nhà], pageNumber=1, pageSize=12, totalPages=1, totalElements=1]
4 không keyword, status=NOW_SHOWING -> HTTP 200 PageResponse[data=[Dune: Part Two], pageNumber=1, pageSize=12, totalPages=1, totalElements=1]
5 không keyword, cỡ 100 -> HTTP 200 PageResponse[data=[Avengers: Doomsday, Dune: Part Two, Mai, Oppenheimer, Người Nhện: Không Còn Nhà, Interstellar, Inception], pageNumber=1, pageSize=50, totalPages=1, totalElements=7]
6 page=0 -> HTTP 400 {error=Bad Request, message=page phải lớn hơn hoặc bằng 1}
7 size=0 -> HTTP 400 {error=Bad Request, message=size phải lớn hơn hoặc bằng 1}
8 keyword=watts (đạo diễn null ở phim 5) -> HTTP 200 PageResponse[data=[Người Nhện: Không Còn Nhà], pageNumber=1, pageSize=12, totalPages=1, totalElements=1]
9 keyword=incepton (gõ sai) -> HTTP 200 PageResponse[data=[], pageNumber=1, pageSize=12, totalPages=0, totalElements=0]
10 keyword=nguoi nhen (không dấu) -> HTTP 200 PageResponse[data=[], pageNumber=1, pageSize=12, totalPages=0, totalElements=0]
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** tìm kiếm nâng cao bằng Elasticsearch, gồm tìm không dấu, chịu lỗi gõ sai và xếp hạng theo trọng số trường.

Báo cáo (Mục 3.4) ghi: *"cấu hình phân tích từ dùng chữ thường, ASCII folding và edge n-gram cho tiêu đề. MovieSearchRepository.searchFuzzy() tìm nhiều trường: tiêu đề có trọng số cao hơn tên gốc, tóm tắt và đạo diễn; fuzziness: AUTO mở rộng truy vấn khi có sai khác ký tự."* README nêu ví dụ `keyword=Incepton` vẫn tìm ra.

Hãy viết hai hàm mô phỏng chỉ mục `movies`:
- `analyze`: analyzer `vietnamese_search_analyzer` (tokenizer standard, lowercase, asciifolding).
- `tokenMatches`:
  - `fuzziness: AUTO`: từ 1–2 ký tự không cho sai, 3–5 ký tự sai tối đa 1, trên 5 ký tự sai tối đa 2.
  - Riêng trường **title** có `edge_ngram` (min 2), nên gõ **phần đầu** của từ cũng khớp.

`searchFuzzy` (viết sẵn) cho điểm kiểu `best_fields` với trọng số `title^3, originalTitle^2, synopsis, director`.

Lưu ý: điểm ở đây là mô phỏng đơn giản (số từ khớp × trọng số), không phải BM25 thật.

```java
import java.text.Normalizer;
import java.util.*;

public class ElasticsearchExam {
    // ----- giả lập chỉ mục "movies" của Elasticsearch (đã viết sẵn) -----
    record MovieDocument(String id, String title, String originalTitle, String synopsis, String director) { }
    record Hit(String title, int score) { @Override public String toString() { return title + "(" + score + ")"; } }
    static final List<MovieDocument> index = new ArrayList<>();

    // Khoảng cách Levenshtein: số phép thêm/xóa/thay ký tự để biến a thành b
    static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++)
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    // TODO (Phần B) 1 : analyze(text) = "vietnamese_search_analyzer" trong movie-analyzer.json
    // - text null -> danh sách rỗng
    // - tokenizer standard: tách theo mọi ký tự KHÔNG phải chữ/số (regex "[^\\p{L}\\p{N}]+"), bỏ token rỗng
    // - filter lowercase (Locale.ROOT)
    // - filter asciifolding: NFD rồi xóa "\\p{M}+", và đ -> d (asciifolding của Elasticsearch có gấp đ -> d)
    static List<String> analyze(String text) { return List.of(); }

    // TODO (Phần B) 2 : tokenMatches(queryToken, docToken, isTitle)
    // - fuzziness "AUTO": độ dài queryToken 1-2 -> 0 lỗi; 3-5 -> 1 lỗi; > 5 -> 2 lỗi; khớp nếu levenshtein <= số lỗi cho phép
    // - riêng trường title (analyzer có edge_ngram min_gram 2): queryToken dài >= 2 và docToken BẮT ĐẦU bằng queryToken cũng khớp
    static boolean tokenMatches(String q, String d, boolean isTitle) { return false; }

    // multi_match kiểu best_fields (đã viết sẵn): điểm trường = số token truy vấn khớp × trọng số; điểm tài liệu = MAX các trường
    // fields: ["title^3", "originalTitle^2", "synopsis", "director"]
    static List<Hit> searchFuzzy(String keyword) {
        List<String> q = analyze(keyword);
        List<Hit> hits = new ArrayList<>();
        for (MovieDocument m : index) {
            String[] fields = {m.title(), m.originalTitle(), m.synopsis(), m.director()};
            int[] boost = {3, 2, 1, 1};
            int best = 0;
            for (int f = 0; f < fields.length; f++) {
                List<String> doc = analyze(fields[f]);
                int matched = 0;
                for (String qt : q) { final int ff = f; if (doc.stream().anyMatch(dt -> tokenMatches(qt, dt, ff == 0))) matched++; }
                best = Math.max(best, matched * boost[f]);
            }
            if (best > 0) hits.add(new Hit(m.title(), best));
        }
        hits.sort(Comparator.comparingInt(Hit::score).reversed().thenComparing(Hit::title));
        return hits;
    }

    public static void main(String[] args) {
        index.add(new MovieDocument("1", "Inception", "Inception", "Kẻ trộm giấc mơ", "Christopher Nolan"));
        index.add(new MovieDocument("2", "Interstellar", "Interstellar", "Hành trình xuyên không gian", "Christopher Nolan"));
        index.add(new MovieDocument("3", "Dune: Part Two", "Dune: Part Two", "Paul Atreides trên hành tinh cát", "Denis Villeneuve"));
        index.add(new MovieDocument("4", "Người Nhện: Không Còn Nhà", "Spider-Man: No Way Home", "Peter Parker bị lộ danh tính", "Jon Watts"));
        index.add(new MovieDocument("5", "Avengers: Doomsday", "Avengers: Doomsday", "Biệt đội đối đầu Doctor Doom", null));
        index.add(new MovieDocument("6", "Lawrence of Arabia", "Lawrence of Arabia", "Hành trình qua những đồi cát dune", "David Lean"));
        System.out.println("1 analyze('Người Nhện: Không-Còn Nhà!') -> " + analyze("Người Nhện: Không-Còn Nhà!"));
        System.out.println("2 tìm 'Incepton' (gõ sai 1 ký tự) -> " + searchFuzzy("Incepton"));
        System.out.println("3 tìm 'nguoi nhen' (không dấu) -> " + searchFuzzy("nguoi nhen"));
        System.out.println("4 tìm 'aven' (gõ dở, gợi ý) -> " + searchFuzzy("aven"));
        System.out.println("5 tìm 'dune' (tiêu đề nặng hơn tóm tắt) -> " + searchFuzzy("dune"));
        System.out.println("6 tìm 'nolan' (đạo diễn) -> " + searchFuzzy("nolan"));
        System.out.println("7 tìm 'hanh trinh' (fuzzy khớp cả 'hành tinh', 'danh tính') -> " + searchFuzzy("hanh trinh"));
        System.out.println("8 tìm 'xy' (2 ký tự: không cho sai) -> " + searchFuzzy("xy"));
    }
}
```

**Kết quả cần thấy:** 8 dòng.
1. Tách và gấp dấu đúng.
2. *Incepton* vẫn ra *Inception*.
3. Gõ không dấu vẫn khớp có dấu.
4. *aven* gợi ý *Avengers*.
5. Khớp ở tiêu đề (3 điểm) xếp trên khớp ở tóm tắt (1 điểm).
6. Tìm theo đạo diễn.
7. Fuzzy khớp rộng hơn mong muốn.
8. Từ 2 ký tự không được phép sai.

```text
1 analyze('Người Nhện: Không-Còn Nhà!') -> [nguoi, nhen, khong, con, nha]
2 tìm 'Incepton' (gõ sai 1 ký tự) -> [Inception(3)]
3 tìm 'nguoi nhen' (không dấu) -> [Người Nhện: Không Còn Nhà(6)]
4 tìm 'aven' (gõ dở, gợi ý) -> [Avengers: Doomsday(3)]
5 tìm 'dune' (tiêu đề nặng hơn tóm tắt) -> [Dune: Part Two(3), Lawrence of Arabia(1)]
6 tìm 'nolan' (đạo diễn) -> [Inception(1), Interstellar(1)]
7 tìm 'hanh trinh' (fuzzy khớp cả 'hành tinh', 'danh tính') -> [Dune: Part Two(2), Interstellar(2), Lawrence of Arabia(2), Người Nhện: Không Còn Nhà(2)]
8 tìm 'xy' (2 ký tự: không cho sai) -> []
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
