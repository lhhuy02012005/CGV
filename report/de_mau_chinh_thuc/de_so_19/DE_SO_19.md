# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 19 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: GenreServiceImpl, GenreRepository, SlugUtils, GlobalExceptionHandler và cache Redis "genres:all" được rút gọn thành hàm tĩnh; Redis thay bằng `TreeMap` có TTL theo đồng hồ giả. Chạy `javac -encoding UTF-8 GenreUpdateExam.java && java GenreUpdateExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Mở rộng bài Hands-on Lab "REST Controller & Service" (Phụ lục F) sang chức năng **xem và sửa thể loại phim**:
- `GenreServiceImpl.getGenreById` và `updateGenre`.
- Quy tắc trùng tên/slug phải **bỏ qua chính bản ghi đang sửa** (`...AndIdNot`).
- Cập nhật entity **không cần gọi `save()`** (Hibernate dirty checking).
- `GlobalExceptionHandler` ánh xạ 400/404/409.

1. **TODO 1 – getGenreById:** không tìm thấy → `EntityNotFoundException` (404).
2. **TODO 2 – updateGenre:** kiểm theo thứ tự trong source:
   1. tìm genre (404);
   2. tên rỗng → 400;
   3. tên trùng thể loại **khác** (không phân biệt hoa thường) → 409;
   4. slug trùng thể loại **khác** → 409;
   5. gán `name` và `slug` vào chính đối tượng đã tìm, **không** gọi `save()`.
3. **TODO 3 – toResponse:** `IllegalArgumentException` → 400; `EntityNotFoundException` → 404; `ResourceConflictException` → 409; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 10 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Kho thể loại: 1 *Hành Động* (`hanh-dong`), 2 *Khoa Học Viễn Tưởng* (`khoa-hoc-vien-tuong`), 3 *Hài* (`hai`). `SlugUtils.toSlug` đã viết sẵn.

**Chỉ viết các hàm TODO.**

```java
import java.text.Normalizer;
import java.util.*;

public class GenreUpdateExam {
    // ----- giả lập các lớp của CatalogService (đã viết sẵn) -----
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    static class ResourceConflictException extends RuntimeException { ResourceConflictException(String m) { super(m); } }
    // Entity JPA: đối tượng "managed" – sửa field trong transaction là Hibernate tự UPDATE khi commit (dirty checking)
    static class Genre {
        final int id; String name; String slug;
        Genre(int id, String name, String slug) { this.id = id; this.name = name; this.slug = slug; }
        @Override public String toString() { return "Genre[id=" + id + ", name=" + name + ", slug=" + slug + "]"; }
    }
    record ApiError(int status, String error, String message) {
        @Override public String toString() { return "HTTP " + status + " {error=" + error + ", message=" + message + "}"; }
    }
    // SlugUtils.toSlug (đã viết sẵn – chính là TODO 1 của đề 9)
    static String toSlug(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Không thể tạo slug từ chuỗi rỗng");
        String slug = Normalizer.normalize(value.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (slug.isBlank()) throw new IllegalArgumentException("Không thể tạo slug hợp lệ");
        return slug;
    }
    // fake GenreRepository
    static final Map<Integer, Genre> genreRepository = new TreeMap<>();
    static int saveCalls = 0;
    static Optional<Genre> findById(int id) { return Optional.ofNullable(genreRepository.get(id)); }
    static boolean existsByNameIgnoreCaseAndIdNot(String name, int id) { return genreRepository.values().stream().anyMatch(g -> g.id != id && g.name.equalsIgnoreCase(name)); }
    static boolean existsBySlugAndIdNot(String slug, int id) { return genreRepository.values().stream().anyMatch(g -> g.id != id && g.slug.equals(slug)); }
    static Genre save(Genre g) { saveCalls++; genreRepository.put(g.id, g); return g; }

    // TODO 1 : GenreServiceImpl.getGenreById(genreId)
    // - không có -> EntityNotFoundException("Không tìm thấy genre với id: " + genreId)
    static Genre getGenreById(int genreId) { return null; }

    // TODO 2 : GenreServiceImpl.updateGenre(genreId, name) – theo ĐÚNG thứ tự trong source
    // 1. tìm genre (không có -> 404 như TODO 1)
    // 2. name null hoặc toàn khoảng trắng -> IllegalArgumentException("Tên thể loại không được để trống")
    // 3. existsByNameIgnoreCaseAndIdNot(name, genreId) -> ResourceConflictException("Thể loại với tên '" + name + "' đã tồn tại")
    // 4. slug = toSlug(name); existsBySlugAndIdNot(slug, genreId) -> ResourceConflictException("Slug '" + slug + "' đã tồn tại")
    // 5. gán name, slug vào CHÍNH đối tượng genre đã tìm được và trả về
    //    KHÔNG gọi save(): trong @Transactional, Hibernate tự phát hiện thay đổi (dirty checking)
    static Genre updateGenre(int genreId, String name) { return null; }

    // TODO 3 : toResponse – IAE -> 400 "Bad Request"; EntityNotFoundException -> 404 "Not Found";
    //          ResourceConflictException -> 409 "Conflict" (cả ba trả message); còn lại -> 500 "Internal Server Error", "Lỗi hệ thống"
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        save(new Genre(1, "Hành Động", "hanh-dong"));
        save(new Genre(2, "Khoa Học Viễn Tưởng", "khoa-hoc-vien-tuong"));
        save(new Genre(3, "Hài", "hai"));
        saveCalls = 0;
        show("1 xem genre 1", () -> getGenreById(1));
        show("2 xem genre 99", () -> getGenreById(99));
        show("3 sửa genre 3 thành 'Hài Hước'", () -> updateGenre(3, "Hài Hước"));
        show("4 sửa genre 1 thành 'HÀNH ĐỘNG' (chỉ đổi hoa thường)", () -> updateGenre(1, "HÀNH ĐỘNG"));
        show("5 sửa genre 3 thành 'hành động'", () -> updateGenre(3, "hành động"));
        show("6 sửa genre 3 thành 'Hành-Động!'", () -> updateGenre(3, "Hành-Động!"));
        show("7 sửa genre 2 thành '   '", () -> updateGenre(2, "   "));
        show("8 sửa genre 99", () -> updateGenre(99, "Kinh Dị"));
        show("9 kho sau khi sửa", () -> genreRepository.values() + " saveCalls=" + saveCalls);
        show("10 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("org.hibernate.StaleStateException at flush"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 xem genre 1 -> HTTP 200 Genre[id=1, name=Hành Động, slug=hanh-dong]
2 xem genre 99 -> HTTP 404 {error=Not Found, message=Không tìm thấy genre với id: 99}
3 sửa genre 3 thành 'Hài Hước' -> HTTP 200 Genre[id=3, name=Hài Hước, slug=hai-huoc]
4 sửa genre 1 thành 'HÀNH ĐỘNG' (chỉ đổi hoa thường) -> HTTP 200 Genre[id=1, name=HÀNH ĐỘNG, slug=hanh-dong]
5 sửa genre 3 thành 'hành động' -> HTTP 409 {error=Conflict, message=Thể loại với tên 'hành động' đã tồn tại}
6 sửa genre 3 thành 'Hành-Động!' -> HTTP 409 {error=Conflict, message=Slug 'hanh-dong' đã tồn tại}
7 sửa genre 2 thành '   ' -> HTTP 400 {error=Bad Request, message=Tên thể loại không được để trống}
8 sửa genre 99 -> HTTP 404 {error=Not Found, message=Không tìm thấy genre với id: 99}
9 kho sau khi sửa -> HTTP 200 [Genre[id=1, name=HÀNH ĐỘNG, slug=hanh-dong], Genre[id=2, name=Khoa Học Viễn Tưởng, slug=khoa-hoc-vien-tuong], Genre[id=3, name=Hài Hước, slug=hai-huoc]] saveCalls=0
10 lỗi bất ngờ (NullPointerException) -> HTTP 500 {error=Internal Server Error, message=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** cache danh sách có phân trang. Khóa cache phải gồm **đủ** tham số truy vấn, và sửa dữ liệu thì xóa **toàn bộ vùng** cache.

Báo cáo (Mục 3.4) ghi: *"các danh sách phim theo trạng thái dùng khóa gồm trang, kích thước và thứ tự sắp xếp để không trả nhầm trang"*. `GenreServiceImpl` làm y như vậy:
- `@Cacheable(value = "genres:all", key = "#pageable.pageNumber + '-' + #pageable.pageSize + '-' + #pageable.sort.toString()")`.
- `@CacheEvict(value = "genres:all", allEntries = true)` khi tạo, sửa, xóa.
- `RedisConfig` đặt TTL 24 giờ.

Hãy viết:
- `getAllGenres` (cache-aside với khóa đủ 3 phần).
- `updateGenre` (ghi DB rồi xóa **mọi** khóa `genres:all::*`).

Lưu ý: đây là mô phỏng bằng `TreeMap` và đồng hồ giả. `dbQueries` đếm số lần truy vấn DB thật.

```java
import java.util.*;
import java.util.stream.*;

public class GenreListCacheExam {
    // ----- giả lập Redis cache "genres:all" + GenreServiceImpl (đã viết sẵn) -----
    static long now = 0;                         // đồng hồ giả (giây)
    static final long TTL = 86400;               // "genres:all" = 24 giờ trong RedisConfig
    record Entry(List<String> value, long expiresAt) { }
    static final Map<String, Entry> redis = new TreeMap<>();   // key "genres:all::<key>"
    static final Map<Integer, String> db = new TreeMap<>();    // bảng genres: id -> name
    static int dbQueries = 0;
    // GenreRepository.findAll(pageable) – sort "name,ASC" hoặc "name,DESC"
    static List<String> findAllFromDb(int page, int size, String sort) {
        dbQueries++;
        Comparator<String> c = sort.endsWith("DESC") ? Comparator.<String>reverseOrder() : Comparator.<String>naturalOrder();
        return db.values().stream().sorted(c).skip((long) page * size).limit(size).collect(Collectors.toList());
    }

    // TODO (Phần B) 1 : getAllGenres – @Cacheable(value = "genres:all",
    //                   key = "#pageable.pageNumber + '-' + #pageable.pageSize + '-' + #pageable.sort.toString()")
    // - key = "genres:all::" + page + "-" + size + "-" + sort   (THIẾU sort trong key là trả nhầm thứ tự!)
    // - cache còn hạn (expiresAt > now) -> trả luôn; trượt -> findAllFromDb rồi lưu với TTL
    static List<String> getAllGenres(int page, int size, String sort) { return null; }

    // TODO (Phần B) 2 : updateGenre – @CacheEvict(value = "genres:all", allEntries = true)
    // - ghi DB (db.put) rồi xóa MỌI key bắt đầu bằng "genres:all::" (đổi tên có thể làm đổi thứ tự ở mọi trang)
    static void updateGenre(int id, String name) { }

    static void show(String label, Object result) {
        System.out.println(label + " -> " + result + " | dbQueries=" + dbQueries + ", keys=" + redis.keySet());
    }
    public static void main(String[] args) {
        db.put(1, "Hành Động"); db.put(2, "Khoa Học Viễn Tưởng"); db.put(3, "Hài"); db.put(4, "Kinh Dị");
        show("1 trang 0, cỡ 2, name,ASC", getAllGenres(0, 2, "name,ASC"));
        show("2 gọi lại trang 0, cỡ 2, name,ASC", getAllGenres(0, 2, "name,ASC"));
        show("3 trang 0, cỡ 2, name,DESC", getAllGenres(0, 2, "name,DESC"));
        show("4 trang 1, cỡ 2, name,ASC", getAllGenres(1, 2, "name,ASC"));
        updateGenre(3, "Âm Nhạc");
        show("5 đổi 'Hài' -> 'Âm Nhạc', đọc trang 1 ASC", getAllGenres(1, 2, "name,ASC"));
        show("6 đọc lại trang 0 ASC", getAllGenres(0, 2, "name,ASC"));
        now += 86401;
        show("7 sau 24 giờ đọc trang 0 ASC", getAllGenres(0, 2, "name,ASC"));
    }
}
```

**Kết quả cần thấy:** 7 dòng.
1. Đọc lần đầu → truy vấn DB.
2. Đọc lại → lấy từ cache.
3. Cùng trang nhưng sắp `DESC` → **khóa khác**, truy vấn DB, thứ tự ngược.
4. Trang 1 → truy vấn DB.
5. Sửa tên → **cả 3 khóa** bị xóa; đọc trang 1 thấy tên mới.
6. Trang 0 cũng được nạp lại.
7. Quá 24 giờ → nạp lại.

```text
1 trang 0, cỡ 2, name,ASC -> [Hài, Hành Động] | dbQueries=1, keys=[genres:all::0-2-name,ASC]
2 gọi lại trang 0, cỡ 2, name,ASC -> [Hài, Hành Động] | dbQueries=1, keys=[genres:all::0-2-name,ASC]
3 trang 0, cỡ 2, name,DESC -> [Kinh Dị, Khoa Học Viễn Tưởng] | dbQueries=2, keys=[genres:all::0-2-name,ASC, genres:all::0-2-name,DESC]
4 trang 1, cỡ 2, name,ASC -> [Khoa Học Viễn Tưởng, Kinh Dị] | dbQueries=3, keys=[genres:all::0-2-name,ASC, genres:all::0-2-name,DESC, genres:all::1-2-name,ASC]
5 đổi 'Hài' -> 'Âm Nhạc', đọc trang 1 ASC -> [Kinh Dị, Âm Nhạc] | dbQueries=4, keys=[genres:all::1-2-name,ASC]
6 đọc lại trang 0 ASC -> [Hành Động, Khoa Học Viễn Tưởng] | dbQueries=5, keys=[genres:all::0-2-name,ASC, genres:all::1-2-name,ASC]
7 sau 24 giờ đọc trang 0 ASC -> [Hành Động, Khoa Học Viễn Tưởng] | dbQueries=6, keys=[genres:all::0-2-name,ASC, genres:all::1-2-name,ASC]
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
