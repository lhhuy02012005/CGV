# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 20 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: GenreServiceImpl.deleteGenre, ArticleServiceImpl.createArticle/updateArticle, SlugUtils, GlobalExceptionHandler và bảng articles (UNIQUE slug) được rút gọn thành hàm tĩnh/lớp giả. Chạy `javac -encoding UTF-8 GenreDeleteSlugExam.java && java GenreDeleteSlugExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Mở rộng bài Hands-on Lab (Phụ lục F) với `SlugUtils`:
- **Xóa thể loại** không được làm mồ côi phim đang dùng thể loại đó.
- **Slug duy nhất cho bài viết**: trùng thì thêm hậu tố `-2`, `-3`… như `SlugUtils.generateUniqueSlug`, dùng trong `ArticleServiceImpl`.
- Khi **sửa** bài viết, slug của **chính bài đó** không bị tính là trùng (`existsBySlugAndIdNot`).

1. **TODO 1 – generateUniqueSlug:** thử slug gốc, rồi `-2`, `-3`… tới khi chưa ai dùng.
2. **TODO 2a – deleteGenre:**
   - Thứ tự trong source: đang có phim dùng → 409; không tồn tại → 404.
   - Xóa xong trả thông báo.
3. **TODO 2b – createArticle / updateArticle:**
   - Tiêu đề rỗng → 400; bài không tồn tại → 404.
   - Tạo bài: kiểm trùng bằng `existsBySlug`.
   - Sửa bài: kiểm trùng bằng `existsBySlugAndIdNot`.
4. **TODO 3 – toResponse:** 400/404/409 trả message; còn lại → 500 "Lỗi hệ thống".
5. Chạy chương trình và đối chiếu 12 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

- Thể loại: 1 *Hành Động* (phim **M1 đang dùng**), 2 *Hài*.
- Bài viết: 1 *Review Dune* (`review-dune`).
- `toSlug` đã viết sẵn.

**Chỉ viết các hàm TODO.**

```java
import java.text.Normalizer;
import java.util.*;
import java.util.function.Predicate;

public class GenreDeleteSlugExam {
    // ----- giả lập các lớp của CatalogService (đã viết sẵn) -----
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    static class ResourceConflictException extends RuntimeException { ResourceConflictException(String m) { super(m); } }
    static class Article {
        final int id; String title, slug;
        Article(int id, String title, String slug) { this.id = id; this.title = title; this.slug = slug; }
        @Override public String toString() { return "Article[id=" + id + ", title=" + title + ", slug=" + slug + "]"; }
    }
    record ApiError(int status, String error, String message) {
        @Override public String toString() { return "HTTP " + status + " {error=" + error + ", message=" + message + "}"; }
    }
    // SlugUtils.toSlug (đã viết sẵn)
    static String toSlug(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Không thể tạo slug từ chuỗi rỗng");
        String slug = Normalizer.normalize(value.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (slug.isBlank()) throw new IllegalArgumentException("Không thể tạo slug hợp lệ");
        return slug;
    }
    static final Map<Integer, String> genres = new TreeMap<>();          // GenreRepository
    static final Set<String> movieGenres = new TreeSet<>();              // MovieGenreRepository: "movieId:genreId"
    static final Map<Integer, Article> articles = new TreeMap<>();       // ArticleRepository
    static boolean existsBySlug(String slug) { return articles.values().stream().anyMatch(a -> a.slug.equals(slug)); }
    static boolean existsBySlugAndIdNot(String slug, int id) { return articles.values().stream().anyMatch(a -> a.id != id && a.slug.equals(slug)); }

    // TODO 1 : SlugUtils.generateUniqueSlug(value, slugExists)
    // - baseSlug = toSlug(value); thử baseSlug, rồi baseSlug-2, baseSlug-3, ... tới khi slugExists.test(...) = false; trả slug đó
    static String generateUniqueSlug(String value, Predicate<String> slugExists) { return null; }

    // TODO 2a : GenreServiceImpl.deleteGenre(genreId) – theo ĐÚNG thứ tự trong source
    // - có phim dùng thể loại (movieGenres có phần tử kết thúc bằng ":" + genreId)
    //       -> ResourceConflictException("Không thể xoá genre vì đang có phim sử dụng thể loại này")
    // - không có genre -> EntityNotFoundException("Không tìm thấy genre với id: " + genreId)
    // - xóa và trả "Đã xoá genre " + genreId
    static String deleteGenre(int genreId) { return null; }

    // TODO 2b : ArticleServiceImpl.createArticle(title) và updateArticle(articleId, title)
    // create: title null/rỗng -> IllegalArgumentException("Tiêu đề không được để trống");
    //         slug = generateUniqueSlug(title, existsBySlug); lưu Article(id = số bài + 1, title.trim(), slug)
    // update: không có bài -> EntityNotFoundException("Không tìm thấy bài viết với id: " + articleId);
    //         title rỗng -> IAE như trên; slug = generateUniqueSlug(title, s -> existsBySlugAndIdNot(s, articleId));
    //         gán title.trim() và slug vào chính bài viết, trả về
    static Article createArticle(String title) { return null; }
    static Article updateArticle(int articleId, String title) { return null; }

    // TODO 3 : toResponse – IAE -> 400 "Bad Request"; EntityNotFoundException -> 404 "Not Found"; ResourceConflictException -> 409 "Conflict"
    //          (trả message); còn lại -> 500 "Internal Server Error", "Lỗi hệ thống"
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        genres.put(1, "Hành Động"); genres.put(2, "Hài");
        movieGenres.add("M1:1");
        articles.put(1, new Article(1, "Review Dune", "review-dune"));
        show("1 xoá genre 1 (phim M1 đang dùng)", () -> deleteGenre(1));
        show("2 xoá genre 2", () -> deleteGenre(2));
        show("3 xoá genre 2 lần nữa", () -> deleteGenre(2));
        show("4 tạo bài 'Review: Dune!'", () -> createArticle("Review: Dune!"));
        show("5 tạo bài 'review   dune'", () -> createArticle("review   dune"));
        show("6 sửa bài 1 thành 'Review DUNE'", () -> updateArticle(1, "Review DUNE"));
        show("7 sửa bài 2 thành 'Review Dune'", () -> updateArticle(2, "Review Dune"));
        show("8 sửa bài 3 thành 'Đánh giá Dune'", () -> updateArticle(3, "Đánh giá Dune"));
        show("9 tạo bài '   '", () -> createArticle("   "));
        show("10 tạo bài '!!!'", () -> createArticle("!!!"));
        show("11 sửa bài 99", () -> updateArticle(99, "X"));
        show("12 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("org.postgresql.util.PSQLException at 10.0.0.7"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 xoá genre 1 (phim M1 đang dùng) -> HTTP 409 {error=Conflict, message=Không thể xoá genre vì đang có phim sử dụng thể loại này}
2 xoá genre 2 -> HTTP 200 Đã xoá genre 2
3 xoá genre 2 lần nữa -> HTTP 404 {error=Not Found, message=Không tìm thấy genre với id: 2}
4 tạo bài 'Review: Dune!' -> HTTP 200 Article[id=2, title=Review: Dune!, slug=review-dune-2]
5 tạo bài 'review   dune' -> HTTP 200 Article[id=3, title=review   dune, slug=review-dune-3]
6 sửa bài 1 thành 'Review DUNE' -> HTTP 200 Article[id=1, title=Review DUNE, slug=review-dune]
7 sửa bài 2 thành 'Review Dune' -> HTTP 200 Article[id=2, title=Review Dune, slug=review-dune-2]
8 sửa bài 3 thành 'Đánh giá Dune' -> HTTP 200 Article[id=3, title=Đánh giá Dune, slug=danh-gia-dune]
9 tạo bài '   ' -> HTTP 400 {error=Bad Request, message=Tiêu đề không được để trống}
10 tạo bài '!!!' -> HTTP 400 {error=Bad Request, message=Không thể tạo slug hợp lệ}
11 sửa bài 99 -> HTTP 404 {error=Not Found, message=Không tìm thấy bài viết với id: 99}
12 lỗi bất ngờ (NullPointerException) -> HTTP 500 {error=Internal Server Error, message=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** xử lý race condition kiểu kiểm tra rồi mới ghi. Ràng buộc `UNIQUE` của DB là chốt cuối, ứng dụng bắt lỗi 23505 để **sinh lại slug và thử lại**.

Báo cáo (Mục 3.2) ghi: *"Để xử lý hai yêu cầu đồng thời cùng vượt qua bước đọc đó, bảng … đặt ràng buộc UNIQUE"*. `generateUniqueSlug` cũng là một bước **đọc** (`existsBySlug`). Hai quản trị viên cùng tạo bài "Review Dune" có thể cùng nhận `review-dune-2`, và bảng `articles` (`slug … NOT NULL UNIQUE`) sẽ chặn người thứ hai.

Hãy viết `createArticleWithRetry`:
- Gặp 23505 → sinh slug mới (lúc này slug kia đã có trong DB) rồi thử lại, tối đa 3 lần.
- Hết lượt → 409.
- Lỗi khác (23503) → ném lại nguyên ngoại lệ.

Lưu ý: `steal` mô phỏng một request khác chèn đúng slug ta vừa chọn ngay trước khi ta lưu. Không phải chạy đồng thời thật.

```java
import java.sql.SQLException;
import java.util.*;

public class ArticleSlugRetryExam {
    // ----- giả lập bảng articles (slug VARCHAR(500) NOT NULL UNIQUE – Catalog V1) và ngoại lệ Spring/Hibernate (đã viết sẵn) -----
    static class DataIntegrityViolationException extends RuntimeException { DataIntegrityViolationException(String m, Throwable c) { super(m, c); } }
    static class ConstraintViolationException extends RuntimeException { ConstraintViolationException(String m, Throwable c) { super(m, c); } }
    static class ResourceConflictException extends RuntimeException { ResourceConflictException(String m) { super(m); } }
    static final Set<String> slugs = new TreeSet<>();
    static int steal = 0;            // số lần một request KHÁC chèn đúng slug ta vừa chọn, ngay trước khi ta lưu (race)
    static String forcedSqlState;    // dựng lỗi ràng buộc khác, ví dụ 23503
    static boolean existsBySlug(String s) { return slugs.contains(s); }
    static void saveAndFlush(String slug) {
        if (steal > 0) { steal--; slugs.add(slug); }   // request kia thắng cuộc đua
        String state = forcedSqlState != null ? forcedSqlState : (slugs.contains(slug) ? "23505" : null);
        if (state != null) throw new DataIntegrityViolationException("could not execute statement",
                new ConstraintViolationException("constraint violation", new SQLException("violates constraint", state)));
        slugs.add(slug);
    }
    // SlugUtils.generateUniqueSlug – đã viết sẵn (chính là TODO 1 của Phần A), dùng slug ASCII đơn giản
    static String generateUniqueSlug(String title) {
        String base = title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", ""), s = base;
        for (int i = 2; existsBySlug(s); i++) s = base + "-" + i;
        return s;
    }
    static final int MAX_ATTEMPTS = 3;
    static int attempts;

    // TODO (Phần B): createArticleWithRetry(title)
    // - lặp tối đa MAX_ATTEMPTS lần (attempts đếm số lần đã thử): slug = generateUniqueSlug(title); saveAndFlush(slug); thành công -> trả slug
    // - DataIntegrityViolationException: duyệt chuỗi getCause() tìm SQLException có SQLState "23505"
    //       có  -> request khác vừa chiếm slug: sinh lại slug và thử lần nữa
    //       không -> ném lại CHÍNH e (lỗi khác, thử lại vô ích)
    // - hết MAX_ATTEMPTS lần vẫn 23505 -> ResourceConflictException("Không tạo được slug duy nhất, vui lòng thử lại")
    static String createArticleWithRetry(String title) { return null; }

    static void show(String label, String title) {
        attempts = 0;
        String r;
        try { r = "tạo bài với slug " + createArticleWithRetry(title); }
        catch (RuntimeException e) { r = e.getClass().getSimpleName() + (e.getCause() != null ? " (có nguyên nhân gốc)" : ": " + e.getMessage()); }
        System.out.println(label + " -> " + r + " | attempts=" + attempts + ", slugs=" + slugs);
    }
    public static void main(String[] args) {
        slugs.add("review-dune");
        show("1 không tranh chấp", "Review Dune");
        steal = 1;
        show("2 một request khác chiếm slug 1 lần", "Review Dune");
        steal = 3;
        show("3 bị chiếm slug liên tục", "Review Dune");
        steal = 0; forcedSqlState = "23503";
        show("4 lỗi khóa ngoại movie_id (23503)", "Phim Mai");
    }
}
```

**Kết quả cần thấy:** 4 dòng.
1. Không tranh chấp → `review-dune-2` sau 1 lần.
2. Bị chiếm 1 lần → `review-dune-4` sau 2 lần (request kia đã lấy `-3`).
3. Bị chiếm liên tục → 409 sau 3 lần.
4. Lỗi 23503 → ném lại sau 1 lần.

```text
1 không tranh chấp -> tạo bài với slug review-dune-2 | attempts=1, slugs=[review-dune, review-dune-2]
2 một request khác chiếm slug 1 lần -> tạo bài với slug review-dune-4 | attempts=2, slugs=[review-dune, review-dune-2, review-dune-3, review-dune-4]
3 bị chiếm slug liên tục -> ResourceConflictException: Không tạo được slug duy nhất, vui lòng thử lại | attempts=3, slugs=[review-dune, review-dune-2, review-dune-3, review-dune-4, review-dune-5, review-dune-6, review-dune-7]
4 lỗi khóa ngoại movie_id (23503) -> DataIntegrityViolationException (có nguyên nhân gốc) | attempts=1, slugs=[review-dune, review-dune-2, review-dune-3, review-dune-4, review-dune-5, review-dune-6, review-dune-7]
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
