import java.util.*;

public class MovieCacheExam {
    // ----- giả lập Redis cache + MovieServiceImpl (đã viết sẵn) -----
    static long now = 0; // đồng hồ giả (giây)
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    record Movie(String id, String title) { }
    record Entry(Movie value, long expiresAt) { }
    // RedisCacheManager: key dạng "<cacheName>::<key>", có TTL
    static class FakeRedisCache {
        final Map<String, Entry> data = new HashMap<>();
        Movie get(String key) { Entry e = data.get(key); return (e == null || e.expiresAt() <= now) ? null : e.value(); }
        void put(String key, Movie v, long ttlSeconds) { data.put(key, new Entry(v, now + ttlSeconds)); }
        void evictAll(String cacheName) { data.keySet().removeIf(k -> k.startsWith(cacheName + "::")); }
    }
    // Bean thật: mọi lần gọi getMovieById đều đọc DB
    static class MovieServiceTarget {
        final Map<String, Movie> db = new HashMap<>();
        int dbReads = 0;
        Movie getMovieById(String id) {
            dbReads++;
            Movie m = db.get(id);
            if (m == null) throw new EntityNotFoundException("Không tìm thấy movie với id: " + id);
            return m;
        }
        Movie updateMovie(String id, String title) {
            if (!db.containsKey(id)) throw new EntityNotFoundException("Không tìm thấy movie với id: " + id);
            Movie m = new Movie(id, title); db.put(id, m); return m;
        }
        // gọi nội bộ this.getMovieById -> KHÔNG đi qua proxy
        List<Movie> getTwiceInternally(String id) { return List.of(this.getMovieById(id), this.getMovieById(id)); }
    }

    static final long TTL = 7200; // giây = 2 giờ, đúng TTL "movies:detail" trong RedisConfig
    static final String CACHE = "movies:detail";

    // Proxy mà Spring AOP sinh ra quanh MovieServiceImpl
    static class CachingProxy {
        final MovieServiceTarget target; final FakeRedisCache cache;
        CachingProxy(MovieServiceTarget t, FakeRedisCache c) { target = t; cache = c; }

        // TODO (Phần B) 1 : @Cacheable(value = "movies:detail", key = "#movieId")
        // - key = CACHE + "::" + movieId; cache còn hạn -> trả luôn, KHÔNG gọi target
        // - cache trượt -> gọi target.getMovieById; thành công thì put với TTL rồi trả về
        // - target ném ngoại lệ -> để ngoại lệ đi tiếp, KHÔNG cache gì
        // @STUB return null;
        Movie getMovieById(String movieId) {
            String key = CACHE + "::" + movieId;
            Movie hit = cache.get(key);
            if (hit != null) return hit;
            Movie m = target.getMovieById(movieId);
            cache.put(key, m, TTL);
            return m;
        }

        // TODO (Phần B) 2 : @CacheEvict(value = "movies:detail", allEntries = true) – mặc định xóa SAU khi method chạy THÀNH CÔNG
        // - gọi target.updateMovie; thành công thì evictAll(CACHE) rồi trả kết quả; target ném lỗi thì KHÔNG xóa cache
        // @STUB return null;
        Movie updateMovie(String movieId, String title) {
            Movie m = target.updateMovie(movieId, title);
            cache.evictAll(CACHE);
            return m;
        }

        List<Movie> getTwiceInternally(String id) { return target.getTwiceInternally(id); } // proxy không có advice cho method này
    }

    interface Action { Object run(); }
    static void show(String label, MovieServiceTarget t, Action a) {
        String r;
        try { r = String.valueOf(a.run()); } catch (RuntimeException e) { r = e.getClass().getSimpleName() + ": " + e.getMessage(); }
        System.out.println(label + " -> " + r + " | dbReads=" + t.dbReads);
    }
    public static void main(String[] args) {
        MovieServiceTarget target = new MovieServiceTarget();
        target.db.put("M1", new Movie("M1", "Dune: Part Two"));
        CachingProxy svc = new CachingProxy(target, new FakeRedisCache());
        show("1 lấy M1 lần 1", target, () -> svc.getMovieById("M1"));
        show("2 lấy M1 lần 2", target, () -> svc.getMovieById("M1"));
        show("3 sửa M1 rồi lấy lại", target, () -> { svc.updateMovie("M1", "Dune: Part Two (IMAX)"); return svc.getMovieById("M1"); });
        show("4 sửa M9 (lỗi) rồi lấy M1", target, () -> { try { svc.updateMovie("M9", "X"); } catch (EntityNotFoundException ignored) { } return svc.getMovieById("M1"); });
        now += 7201;
        show("5 sau 7201 giây (quá TTL 2 giờ) lấy M1", target, () -> svc.getMovieById("M1"));
        show("6 lấy M404 lần 1", target, () -> svc.getMovieById("M404"));
        show("7 lấy M404 lần 2", target, () -> svc.getMovieById("M404"));
        show("8 self-invocation gọi 2 lần", target, () -> svc.getTwiceInternally("M1").size() + " phim");
    }
}
