import java.util.*;

public class MovieGenreExam {
    // ----- giả lập các lớp của CatalogService (đã viết sẵn) -----
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    static class ResourceConflictException extends RuntimeException { ResourceConflictException(String m) { super(m); } }
    record MovieGenreResponse(String movieId, int genreId, String genreName) { }
    record ApiError(int status, String error, String message) {
        @Override public String toString() { return "HTTP " + status + " {error=" + error + ", message=" + message + "}"; }
    }
    static final Set<String> movieRepository = new TreeSet<>();               // id phim
    static final Map<Integer, String> genreRepository = new TreeMap<>();      // id -> tên
    static final Set<String> movieGenreRepository = new TreeSet<>();          // khóa kép MovieGenreId: "movieId:genreId"
    static String key(String movieId, int genreId) { return movieId + ":" + genreId; }

    // TODO 1 : MovieGenreServiceImpl.createMovieGenre(movieId, genreId) – theo ĐÚNG thứ tự trong source
    // - movieId null/rỗng hoặc genreId null -> IllegalArgumentException("movieId và genreId không được để trống")  (thay @NotNull)
    // - cặp (movieId, genreId) đã có -> ResourceConflictException("Phim đã được gán thể loại này")
    // - không có phim  -> EntityNotFoundException("Không tìm thấy phim với id: " + movieId)
    // - không có genre -> EntityNotFoundException("Không tìm thấy thể loại với id: " + genreId)
    // - lưu cặp, trả new MovieGenreResponse(movieId, genreId, tên thể loại)
    // @STUB return null;
    static MovieGenreResponse createMovieGenre(String movieId, Integer genreId) {
        if (movieId == null || movieId.isBlank() || genreId == null) throw new IllegalArgumentException("movieId và genreId không được để trống");
        if (movieGenreRepository.contains(key(movieId, genreId))) throw new ResourceConflictException("Phim đã được gán thể loại này");
        if (!movieRepository.contains(movieId)) throw new EntityNotFoundException("Không tìm thấy phim với id: " + movieId);
        String name = genreRepository.get(genreId);
        if (name == null) throw new EntityNotFoundException("Không tìm thấy thể loại với id: " + genreId);
        movieGenreRepository.add(key(movieId, genreId));
        return new MovieGenreResponse(movieId, genreId, name);
    }

    // TODO 2a : deleteMovieGenre(movieId, genreId)
    // - cặp không tồn tại -> EntityNotFoundException("Không tìm thấy quan hệ giữa phim " + movieId + " và thể loại " + genreId)
    // - xóa, trả "Đã bỏ thể loại " + genreId + " khỏi phim " + movieId
    // @STUB return null;
    static String deleteMovieGenre(String movieId, int genreId) {
        if (!movieGenreRepository.remove(key(movieId, genreId)))
            throw new EntityNotFoundException("Không tìm thấy quan hệ giữa phim " + movieId + " và thể loại " + genreId);
        return "Đã bỏ thể loại " + genreId + " khỏi phim " + movieId;
    }

    // TODO 2b : getGenresByMovieId(movieId)
    // - phim không tồn tại -> EntityNotFoundException("Không tìm thấy phim với id: " + movieId)
    // - trả danh sách TÊN thể loại của phim, theo genreId tăng dần (phim chưa có thể loại -> danh sách rỗng)
    // @STUB return null;
    static List<String> getGenresByMovieId(String movieId) {
        if (!movieRepository.contains(movieId)) throw new EntityNotFoundException("Không tìm thấy phim với id: " + movieId);
        return genreRepository.entrySet().stream().filter(e -> movieGenreRepository.contains(key(movieId, e.getKey()))).map(Map.Entry::getValue).toList();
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
    static void show(String label, int ok, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP " + ok + " " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        movieRepository.addAll(List.of("M1", "M2"));
        genreRepository.put(1, "Hành Động"); genreRepository.put(2, "Hài"); genreRepository.put(3, "Kinh Dị");
        movieGenreRepository.add(key("M1", 3));
        show("1 gán Hành Động (1) cho M1", 201, () -> createMovieGenre("M1", 1));
        show("2 gán lại Hành Động cho M1", 201, () -> createMovieGenre("M1", 1));
        show("3 gán thể loại 9 cho M1", 201, () -> createMovieGenre("M1", 9));
        show("4 gán Hài cho M9", 201, () -> createMovieGenre("M9", 2));
        show("5 gán khi thiếu genreId", 201, () -> createMovieGenre("M1", null));
        show("6 thể loại của M1", 200, () -> getGenresByMovieId("M1"));
        show("7 thể loại của M2 (chưa gán)", 200, () -> getGenresByMovieId("M2"));
        show("8 thể loại của M9", 200, () -> getGenresByMovieId("M9"));
        show("9 bỏ Kinh Dị (3) khỏi M1", 200, () -> deleteMovieGenre("M1", 3));
        show("10 bỏ Kinh Dị khỏi M1 lần nữa", 200, () -> deleteMovieGenre("M1", 3));
        show("11 thể loại của M1 sau khi bỏ", 200, () -> getGenresByMovieId("M1"));
        show("12 lỗi bất ngờ (NullPointerException)", 200, () -> { throw new NullPointerException("LazyInitializationException: could not initialize proxy"); });
    }
}
