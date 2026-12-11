import java.text.Normalizer; // gợi ý: Normalizer.normalize(s, Normalizer.Form.NFD) rồi bỏ "\p{M}+"
import java.util.*;

public class GenreLabExam {
    // ----- giả lập các lớp của CatalogService (đã viết sẵn) -----
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    static class ResourceConflictException extends RuntimeException { ResourceConflictException(String m) { super(m); } }
    record Genre(int id, String name, String slug) { }
    record ApiError(int status, String error, String message) {
        @Override public String toString() { return "HTTP " + status + " {error=" + error + ", message=" + message + "}"; }
    }
    // fake GenreRepository (Spring Data JPA); KHÔNG được gọi với slug rỗng
    static class FakeGenreRepository {
        final Map<String, Genre> bySlug = new LinkedHashMap<>();
        int nextId = 1;
        private String check(String slug) { if (slug == null || slug.isBlank()) throw new IllegalStateException("repository bị gọi với slug rỗng"); return slug; }
        Optional<Genre> findBySlug(String slug) { return Optional.ofNullable(bySlug.get(check(slug))); }
        boolean existsBySlug(String slug) { return bySlug.containsKey(check(slug)); }
        boolean existsByNameIgnoreCase(String name) { return bySlug.values().stream().anyMatch(g -> g.name().equalsIgnoreCase(name)); }
        Genre save(String name, String slug) { Genre g = new Genre(nextId++, name, check(slug)); bySlug.put(slug, g); return g; }
    }
    static final FakeGenreRepository genreRepository = new FakeGenreRepository();

    // TODO 1 : SlugUtils.toSlug(value)
    // - value null hoặc toàn khoảng trắng -> IllegalArgumentException("Không thể tạo slug từ chuỗi rỗng")
    // - trim, bỏ dấu tiếng Việt (NFD + xóa dấu), đ/Đ -> d/D, chữ thường,
    //   mọi chuỗi ký tự không thuộc [a-z0-9] -> một dấu '-', bỏ '-' ở hai đầu
    // - kết quả rỗng (vd "!!! ???") -> IllegalArgumentException("Không thể tạo slug hợp lệ")
    static String toSlug(String value) { return null; }

    // TODO 2 : GenreServiceImpl (quy tắc nằm ở Service, không ở Controller)
    // resolveByName: slug = toSlug(name); findBySlug -> có thì trả Genre,
    //   rỗng -> EntityNotFoundException("Không tìm thấy thể loại với slug: " + slug)
    // createGenre: existsByNameIgnoreCase(name) -> ResourceConflictException("Thể loại với tên '" + name + "' đã tồn tại");
    //   slug = toSlug(name); existsBySlug(slug) -> ResourceConflictException("Slug '" + slug + "' đã tồn tại");
    //   hợp lệ -> genreRepository.save(name, slug)
    // Lưu ý: repository KHÔNG được gọi với slug rỗng (fake repo sẽ ném IllegalStateException)
    static Genre resolveByName(String name) { return null; }
    static Genre createGenre(String name) { return null; }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    // IllegalArgumentException   -> 400, "Bad Request", message của ngoại lệ
    // EntityNotFoundException    -> 404, "Not Found",   message của ngoại lệ
    // ResourceConflictException  -> 409, "Conflict",    message của ngoại lệ
    // còn lại                    -> 500, "Internal Server Error", "Lỗi hệ thống" (KHÔNG trả message gốc)
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, int okStatus, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP " + okStatus + " " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        genreRepository.save("Hành Động", "hanh-dong");
        genreRepository.save("Khoa Học Viễn Tưởng", "khoa-hoc-vien-tuong");
        show("1 resolve ' Hành Động '", 200, () -> resolveByName(" Hành Động "));
        show("2 resolve 'Khoa   Học viễn-tưởng!'", 200, () -> resolveByName("Khoa   Học viễn-tưởng!"));
        show("3 resolve '   ' (toàn khoảng trắng)", 200, () -> resolveByName("   "));
        show("4 resolve '!!! ???'", 200, () -> resolveByName("!!! ???"));
        show("5 resolve 'Kinh Dị'", 200, () -> resolveByName("Kinh Dị"));
        show("6 create 'Đời Thường'", 201, () -> createGenre("Đời Thường"));
        show("7 create 'HÀNH ĐỘNG'", 201, () -> createGenre("HÀNH ĐỘNG"));
        show("8 create 'Hành-Động'", 201, () -> createGenre("Hành-Động"));
        show("9 lỗi bất ngờ (NullPointerException)", 200, () -> { throw new NullPointerException("jdbc:postgresql://10.0.0.7:5432/cgv"); });
    }
}
