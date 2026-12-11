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
    // @STUB return null;
    static Movie getMovieById(String movieId) {
        if (movieId == null || movieId.isBlank()) throw new IllegalArgumentException("Id phim không hợp lệ");
        return findById(movieId).orElseThrow(() -> new EntityNotFoundException("Không tìm thấy movie với id: " + movieId));
    }

    // TODO 2a : MovieServiceImpl.updateMovie(movieId, request) – dùng lại getMovieById để tìm phim (404 nếu không có)
    // Kiểm theo ĐÚNG thứ tự, sai ở đâu ném IllegalArgumentException ở đó:
    // - title null/rỗng                      -> "Tên phim không được để trống"
    // - durationMinutes null hoặc <= 0       -> "Thời lượng phải lớn hơn 0"
    // - releaseDate, endDate đều có và endDate trước releaseDate -> "Ngày kết thúc không được trước ngày phát hành"
    // - hợp lệ: lưu Movie mới (title đã trim, GIỮ NGUYÊN id và showingStatus), trả về Movie đã lưu
    // @STUB return null;
    static Movie updateMovie(String movieId, MovieUpdateRequest r) {
        Movie old = getMovieById(movieId);
        if (r.title() == null || r.title().isBlank()) throw new IllegalArgumentException("Tên phim không được để trống");
        if (r.durationMinutes() == null || r.durationMinutes() <= 0) throw new IllegalArgumentException("Thời lượng phải lớn hơn 0");
        if (r.releaseDate() != null && r.endDate() != null && r.endDate().isBefore(r.releaseDate()))
            throw new IllegalArgumentException("Ngày kết thúc không được trước ngày phát hành");
        return save(new Movie(old.id(), r.title().trim(), r.durationMinutes(), r.releaseDate(), r.endDate(), old.showingStatus()));
    }

    // TODO 2b : updateShowingStatus(movieId, next) – chỉ cho đi TIẾN: COMING_SOON -> NOW_SHOWING -> ENDED
    // - next null -> IllegalArgumentException("Trạng thái chiếu không hợp lệ")
    // - next == trạng thái hiện tại -> IllegalStateException("Phim đã ở trạng thái " + next)
    // - không phải bước kế tiếp -> IllegalStateException("Không thể chuyển trạng thái từ " + cur + " sang " + next)
    // - hợp lệ: lưu và trả Movie với trạng thái mới
    // @STUB return null;
    static Movie updateShowingStatus(String movieId, ShowingStatus next) {
        Movie m = getMovieById(movieId);
        if (next == null) throw new IllegalArgumentException("Trạng thái chiếu không hợp lệ");
        ShowingStatus cur = m.showingStatus();
        if (next == cur) throw new IllegalStateException("Phim đã ở trạng thái " + next);
        if (next.ordinal() != cur.ordinal() + 1)
            throw new IllegalStateException("Không thể chuyển trạng thái từ " + cur + " sang " + next);
        return save(new Movie(m.id(), m.title(), m.durationMinutes(), m.releaseDate(), m.endDate(), next));
    }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    // IllegalArgumentException -> 400 "Bad Request"; EntityNotFoundException -> 404 "Not Found";
    // IllegalStateException    -> 409 "Conflict"   (ba loại trên trả message của ngoại lệ)
    // còn lại -> 500 "Internal Server Error", "Lỗi hệ thống" (KHÔNG trả message gốc)
    // @STUB return null;
    static ApiError toResponse(Throwable t) {
        if (t instanceof IllegalArgumentException) return new ApiError(400, "Bad Request", t.getMessage());
        if (t instanceof EntityNotFoundException) return new ApiError(404, "Not Found", t.getMessage());
        if (t instanceof IllegalStateException) return new ApiError(409, "Conflict", t.getMessage());
        return new ApiError(500, "Internal Server Error", "Lỗi hệ thống");
    }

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
