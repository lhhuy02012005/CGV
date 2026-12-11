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
    // @STUB return null;
    static Genre getGenreById(int genreId) {
        return findById(genreId).orElseThrow(() -> new EntityNotFoundException("Không tìm thấy genre với id: " + genreId));
    }

    // TODO 2 : GenreServiceImpl.updateGenre(genreId, name) – theo ĐÚNG thứ tự trong source
    // 1. tìm genre (không có -> 404 như TODO 1)
    // 2. name null hoặc toàn khoảng trắng -> IllegalArgumentException("Tên thể loại không được để trống")
    // 3. existsByNameIgnoreCaseAndIdNot(name, genreId) -> ResourceConflictException("Thể loại với tên '" + name + "' đã tồn tại")
    // 4. slug = toSlug(name); existsBySlugAndIdNot(slug, genreId) -> ResourceConflictException("Slug '" + slug + "' đã tồn tại")
    // 5. gán name, slug vào CHÍNH đối tượng genre đã tìm được và trả về
    //    KHÔNG gọi save(): trong @Transactional, Hibernate tự phát hiện thay đổi (dirty checking)
    // @STUB return null;
    static Genre updateGenre(int genreId, String name) {
        Genre genre = getGenreById(genreId);
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Tên thể loại không được để trống");
        if (existsByNameIgnoreCaseAndIdNot(name, genreId)) throw new ResourceConflictException("Thể loại với tên '" + name + "' đã tồn tại");
        String slug = toSlug(name);
        if (existsBySlugAndIdNot(slug, genreId)) throw new ResourceConflictException("Slug '" + slug + "' đã tồn tại");
        genre.name = name;
        genre.slug = slug;
        return genre;
    }

    // TODO 3 : toResponse – IAE -> 400 "Bad Request"; EntityNotFoundException -> 404 "Not Found";
    //          ResourceConflictException -> 409 "Conflict" (cả ba trả message); còn lại -> 500 "Internal Server Error", "Lỗi hệ thống"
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
