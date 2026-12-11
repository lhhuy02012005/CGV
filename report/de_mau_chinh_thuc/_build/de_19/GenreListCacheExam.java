import java.util.*;
import java.util.stream.*;

public class GenreListCacheExam {
    // ----- giả lập Redis cache "genres:all" + GenreServiceImpl (đã viết sẵn) -----
    static long now = 0;                         // đồng hồ giả (giây)
    static final long TTL = 86400;               // "genres:all" = 24 giờ trong RedisConfig
    record Entry(List<String> value, long expiresAt) { }
    static final Map<String, Entry> redis = new TreeMap<>();   // key "genres:all::<key>"
    static final Map<Integer, String> db = new TreeMap<>();    // bảng genres: id -> name
    static int dbQueries = 0;
    // GenreRepository.findAll(pageable) – sort "name,ASC" hoặc "name,DESC"
    static List<String> findAllFromDb(int page, int size, String sort) {
        dbQueries++;
        Comparator<String> c = sort.endsWith("DESC") ? Comparator.<String>reverseOrder() : Comparator.<String>naturalOrder();
        return db.values().stream().sorted(c).skip((long) page * size).limit(size).collect(Collectors.toList());
    }

    // TODO (Phần B) 1 : getAllGenres – @Cacheable(value = "genres:all",
    //                   key = "#pageable.pageNumber + '-' + #pageable.pageSize + '-' + #pageable.sort.toString()")
    // - key = "genres:all::" + page + "-" + size + "-" + sort   (THIẾU sort trong key là trả nhầm thứ tự!)
    // - cache còn hạn (expiresAt > now) -> trả luôn; trượt -> findAllFromDb rồi lưu với TTL
    // @STUB return null;
    static List<String> getAllGenres(int page, int size, String sort) {
        String key = "genres:all::" + page + "-" + size + "-" + sort;
        Entry e = redis.get(key);
        if (e != null && e.expiresAt() > now) return e.value();
        List<String> v = findAllFromDb(page, size, sort);
        redis.put(key, new Entry(v, now + TTL));
        return v;
    }

    // TODO (Phần B) 2 : updateGenre – @CacheEvict(value = "genres:all", allEntries = true)
    // - ghi DB (db.put) rồi xóa MỌI key bắt đầu bằng "genres:all::" (đổi tên có thể làm đổi thứ tự ở mọi trang)
    // @STUB
    static void updateGenre(int id, String name) {
        db.put(id, name);
        redis.keySet().removeIf(k -> k.startsWith("genres:all::"));
    }

    static void show(String label, Object result) {
        System.out.println(label + " -> " + result + " | dbQueries=" + dbQueries + ", keys=" + redis.keySet());
    }
    public static void main(String[] args) {
        db.put(1, "Hành Động"); db.put(2, "Khoa Học Viễn Tưởng"); db.put(3, "Hài"); db.put(4, "Kinh Dị");
        show("1 trang 0, cỡ 2, name,ASC", getAllGenres(0, 2, "name,ASC"));
        show("2 gọi lại trang 0, cỡ 2, name,ASC", getAllGenres(0, 2, "name,ASC"));
        show("3 trang 0, cỡ 2, name,DESC", getAllGenres(0, 2, "name,DESC"));
        show("4 trang 1, cỡ 2, name,ASC", getAllGenres(1, 2, "name,ASC"));
        updateGenre(3, "Âm Nhạc");
        show("5 đổi 'Hài' -> 'Âm Nhạc', đọc trang 1 ASC", getAllGenres(1, 2, "name,ASC"));
        show("6 đọc lại trang 0 ASC", getAllGenres(0, 2, "name,ASC"));
        now += 86401;
        show("7 sau 24 giờ đọc trang 0 ASC", getAllGenres(0, 2, "name,ASC"));
    }
}
