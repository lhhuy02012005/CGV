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
