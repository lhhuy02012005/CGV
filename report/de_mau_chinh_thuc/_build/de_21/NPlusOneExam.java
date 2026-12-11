import java.util.*;

public class NPlusOneExam {
    // ----- giả lập PostgreSQL + Repository, mỗi lời gọi = 1 câu SQL (đã viết sẵn) -----
    record MovieGenreRow(String movieId, String genreName) { }
    static final List<String> movies = new ArrayList<>();                       // bảng movies (đã sắp)
    static final List<MovieGenreRow> movieGenres = new ArrayList<>();           // bảng movie_genres JOIN genres
    static final List<String> sqlLog = new ArrayList<>();
    static List<String> findAllMovies() { sqlLog.add("SELECT * FROM movies"); return List.copyOf(movies); }
    static List<String> findGenreNamesByMovieId(String movieId) {
        sqlLog.add("SELECT ... WHERE movie_id = '" + movieId + "'");
        return movieGenres.stream().filter(r -> r.movieId().equals(movieId)).map(MovieGenreRow::genreName).toList();
    }
    static List<MovieGenreRow> findByMovieIdIn(List<String> movieIds) {
        if (movieIds.isEmpty()) throw new IllegalArgumentException("SQL lỗi cú pháp: WHERE movie_id IN ()");
        sqlLog.add("SELECT ... WHERE movie_id IN " + movieIds);
        return movieGenres.stream().filter(r -> movieIds.contains(r.movieId())).toList();
    }
    // Cách đang gây N+1 (đã viết sẵn): 1 câu lấy phim + 1 câu cho MỖI phim
    static Map<String, List<String>> listMoviesWithGenresNaive() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (String m : findAllMovies()) out.put(m, findGenreNamesByMovieId(m));
        return out;
    }

    static final int BATCH_SIZE = 3; // giống hibernate.default_batch_fetch_size / @BatchSize(size = 3)

    // TODO (Phần B): listMoviesWithGenres() – nạp theo lô để tránh N+1
    // - 1 câu findAllMovies(); KHÔNG có phim -> trả map rỗng, KHÔNG gọi findByMovieIdIn (IN () là SQL sai)
    // - chia danh sách id thành các lô tối đa BATCH_SIZE phần tử, mỗi lô gọi findByMovieIdIn ĐÚNG 1 lần
    // - kết quả: LinkedHashMap giữ thứ tự phim như findAllMovies; mỗi phim -> danh sách tên thể loại theo thứ tự hàng trả về;
    //   phim không có thể loại -> danh sách rỗng
    // @STUB return Map.of();
    static Map<String, List<String>> listMoviesWithGenres() {
        List<String> ids = findAllMovies();
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (String id : ids) out.put(id, new ArrayList<>());
        for (int i = 0; i < ids.size(); i += BATCH_SIZE) {
            for (MovieGenreRow r : findByMovieIdIn(ids.subList(i, Math.min(i + BATCH_SIZE, ids.size()))))
                out.get(r.movieId()).add(r.genreName());
        }
        return out;
    }

    static void show(String label, Map<String, List<String>> result) {
        System.out.println(label + " -> " + result + " | số câu SQL=" + sqlLog.size());
    }
    public static void main(String[] args) {
        movies.addAll(List.of("Dune", "Inception", "Mai", "Oppenheimer", "Avengers", "Interstellar", "Lật Mặt 8"));
        movieGenres.addAll(List.of(new MovieGenreRow("Dune", "Khoa Học Viễn Tưởng"), new MovieGenreRow("Inception", "Hành Động"),
                new MovieGenreRow("Inception", "Khoa Học Viễn Tưởng"), new MovieGenreRow("Mai", "Tâm Lý"),
                new MovieGenreRow("Avengers", "Hành Động"), new MovieGenreRow("Interstellar", "Khoa Học Viễn Tưởng"),
                new MovieGenreRow("Lật Mặt 8", "Hành Động"), new MovieGenreRow("Lật Mặt 8", "Gia Đình")));
        Map<String, List<String>> naive = listMoviesWithGenresNaive();
        show("1 [cách cũ] N+1 với 7 phim", naive);
        sqlLog.clear();
        Map<String, List<String>> batched = listMoviesWithGenres();
        show("2 nạp theo lô 3", batched);
        System.out.println("3 kết quả giống nhau? " + naive.equals(batched) + " | các câu: " + sqlLog);
        sqlLog.clear(); movies.clear();
        show("4 không có phim nào", listMoviesWithGenres());
    }
}
