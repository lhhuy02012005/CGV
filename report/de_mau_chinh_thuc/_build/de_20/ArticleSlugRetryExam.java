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
    // @STUB return null;
    static String createArticleWithRetry(String title) {
        for (attempts = 1; attempts <= MAX_ATTEMPTS; attempts++) {
            String slug = generateUniqueSlug(title);
            try {
                saveAndFlush(slug);
                return slug;
            } catch (DataIntegrityViolationException e) {
                boolean unique = false;
                for (Throwable c = e; c != null; c = c.getCause())
                    if (c instanceof SQLException sql && "23505".equals(sql.getSQLState())) unique = true;
                if (!unique) throw e;
            }
        }
        attempts = MAX_ATTEMPTS;
        throw new ResourceConflictException("Không tạo được slug duy nhất, vui lòng thử lại");
    }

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
