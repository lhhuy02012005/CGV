import java.text.Normalizer;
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
    static String toSlug(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Không thể tạo slug từ chuỗi rỗng");
        String slug = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (slug.isBlank()) throw new IllegalArgumentException("Không thể tạo slug hợp lệ");
        return slug;
    }

    // TODO 2 : GenreServiceImpl.resolveByName(name) và createGenre(name)
    static Genre resolveByName(String name) {
        String slug = toSlug(name);
        return genreRepository.findBySlug(slug)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy thể loại với slug: " + slug));
    }
    static Genre createGenre(String name) {
        if (genreRepository.existsByNameIgnoreCase(name)) throw new ResourceConflictException("Thể loại với tên '" + name + "' đã tồn tại");
        String slug = toSlug(name);
        if (genreRepository.existsBySlug(slug)) throw new ResourceConflictException("Slug '" + slug + "' đã tồn tại");
        return genreRepository.save(name, slug);
    }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    static ApiError toResponse(Throwable t) {
        if (t instanceof IllegalArgumentException) return new ApiError(400, "Bad Request", t.getMessage());
        if (t instanceof EntityNotFoundException) return new ApiError(404, "Not Found", t.getMessage());
        if (t instanceof ResourceConflictException) return new ApiError(409, "Conflict", t.getMessage());
        return new ApiError(500, "Internal Server Error", "Lỗi hệ thống");
    }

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
