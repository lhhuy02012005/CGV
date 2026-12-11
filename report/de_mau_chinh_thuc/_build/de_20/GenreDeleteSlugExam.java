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
    // @STUB return null;
    static String generateUniqueSlug(String value, Predicate<String> slugExists) {
        String base = toSlug(value), slug = base;
        int suffix = 2;
        while (slugExists.test(slug)) slug = base + "-" + suffix++;
        return slug;
    }

    // TODO 2a : GenreServiceImpl.deleteGenre(genreId) – theo ĐÚNG thứ tự trong source
    // - có phim dùng thể loại (movieGenres có phần tử kết thúc bằng ":" + genreId)
    //       -> ResourceConflictException("Không thể xoá genre vì đang có phim sử dụng thể loại này")
    // - không có genre -> EntityNotFoundException("Không tìm thấy genre với id: " + genreId)
    // - xóa và trả "Đã xoá genre " + genreId
    // @STUB return null;
    static String deleteGenre(int genreId) {
        if (movieGenres.stream().anyMatch(mg -> mg.endsWith(":" + genreId)))
            throw new ResourceConflictException("Không thể xoá genre vì đang có phim sử dụng thể loại này");
        if (!genres.containsKey(genreId)) throw new EntityNotFoundException("Không tìm thấy genre với id: " + genreId);
        genres.remove(genreId);
        return "Đã xoá genre " + genreId;
    }

    // TODO 2b : ArticleServiceImpl.createArticle(title) và updateArticle(articleId, title)
    // create: title null/rỗng -> IllegalArgumentException("Tiêu đề không được để trống");
    //         slug = generateUniqueSlug(title, existsBySlug); lưu Article(id = số bài + 1, title.trim(), slug)
    // update: không có bài -> EntityNotFoundException("Không tìm thấy bài viết với id: " + articleId);
    //         title rỗng -> IAE như trên; slug = generateUniqueSlug(title, s -> existsBySlugAndIdNot(s, articleId));
    //         gán title.trim() và slug vào chính bài viết, trả về
    // @STUB return null;
    static Article createArticle(String title) {
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Tiêu đề không được để trống");
        String slug = generateUniqueSlug(title, GenreDeleteSlugExam::existsBySlug);
        Article a = new Article(articles.size() + 1, title.trim(), slug);
        articles.put(a.id, a);
        return a;
    }
    // @STUB return null;
    static Article updateArticle(int articleId, String title) {
        Article a = articles.get(articleId);
        if (a == null) throw new EntityNotFoundException("Không tìm thấy bài viết với id: " + articleId);
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Tiêu đề không được để trống");
        a.slug = generateUniqueSlug(title, s -> existsBySlugAndIdNot(s, articleId));
        a.title = title.trim();
        return a;
    }

    // TODO 3 : toResponse – IAE -> 400 "Bad Request"; EntityNotFoundException -> 404 "Not Found"; ResourceConflictException -> 409 "Conflict"
    //          (trả message); còn lại -> 500 "Internal Server Error", "Lỗi hệ thống"
    // @STUB return null;
    static ApiError toResponse(Throwable t) {
        if (t instanceof IllegalArgumentException) return new ApiError(400, "Bad Request", t.getMessage());
        if (t instanceof EntityNotFoundException) return new ApiError(404, "Not Found", t.getMessage());
        if (t instanceof ResourceConflictException) return new ApiError(409, "Conflict", t.getMessage());
        return new ApiError(500, "Internal Server Error", "Lỗi hệ thống");
    }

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
