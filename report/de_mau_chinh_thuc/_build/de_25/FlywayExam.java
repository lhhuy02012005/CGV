import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.CRC32;

public class FlywayExam {
    // ----- Flyway rút gọn (đã viết sẵn) -----
    record Script(String version, String description, String sql) { }
    record HistoryRow(String version, String description, String type, long checksum) {
        @Override public String toString() { return "v" + version + (type.equals("BASELINE") ? "(baseline)" : ""); }
    }
    record Config(boolean baselineOnMigrate, String baselineVersion) { }
    static class FlywayException extends RuntimeException { FlywayException(String m) { super(m); } }
    static long checksum(String sql) { CRC32 c = new CRC32(); c.update(sql.getBytes(StandardCharsets.UTF_8)); return c.getValue(); }
    // so phiên bản theo từng phần số: "3.1" < "4", "10" > "9"
    static int compareVersion(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? Integer.parseInt(x[i]) : 0, q = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return 0;
    }

    // TODO (Phần B): migrate(scripts, history, config, schemaHasOtherTables) – sửa trực tiếp list history, trả thông báo
    // 1. history rỗng và schemaHasOtherTables:
    //      baselineOnMigrate = false -> FlywayException("Found non-empty schema(s) \"public\" but no schema history table. "
    //                                   + "Use baseline() or set baselineOnMigrate to true to initialize the schema history table.")
    //      baselineOnMigrate = true  -> thêm HistoryRow(baselineVersion, "<< Flyway Baseline >>", "BASELINE", 0)
    // 2. validate mỗi dòng history loại "SQL":
    //      không có script cùng version -> FlywayException("Detected applied migration not resolved locally: " + version)
    //      checksum(script.sql) khác      -> FlywayException("Migration checksum mismatch for migration version " + version)
    // 3. current = version lớn nhất trong history (kể cả BASELINE; history rỗng thì coi như "0")
    //    script chưa có trong history mà version < current  -> FlywayException("Detected resolved migration not applied to database: " + version)
    // 4. áp dụng các script có version > current theo thứ tự tăng dần (thêm HistoryRow loại "SQL" với checksum)
    //    có áp dụng -> "Successfully applied " + n + " migrations to schema \"public\", now at version v" + version cuối
    //    không có   -> "Schema \"public\" is up to date. No migration necessary."
    // @STUB return null;
    static String migrate(List<Script> scripts, List<HistoryRow> history, Config cfg, boolean schemaHasOtherTables) {
        if (history.isEmpty() && schemaHasOtherTables) {
            if (!cfg.baselineOnMigrate()) throw new FlywayException("Found non-empty schema(s) \"public\" but no schema history table. "
                    + "Use baseline() or set baselineOnMigrate to true to initialize the schema history table.");
            history.add(new HistoryRow(cfg.baselineVersion(), "<< Flyway Baseline >>", "BASELINE", 0));
        }
        Map<String, Script> byVersion = new HashMap<>();
        for (Script s : scripts) byVersion.put(s.version(), s);
        for (HistoryRow h : history) {
            if (!h.type().equals("SQL")) continue;
            Script s = byVersion.get(h.version());
            if (s == null) throw new FlywayException("Detected applied migration not resolved locally: " + h.version());
            if (checksum(s.sql()) != h.checksum()) throw new FlywayException("Migration checksum mismatch for migration version " + h.version());
        }
        String current = history.stream().map(HistoryRow::version).max(FlywayExam::compareVersion).orElse("0");
        Set<String> applied = new HashSet<>();
        history.forEach(h -> applied.add(h.version()));
        List<Script> sorted = scripts.stream().sorted((a, b) -> compareVersion(a.version(), b.version())).toList();
        for (Script s : sorted)
            if (!applied.contains(s.version()) && compareVersion(s.version(), current) < 0)
                throw new FlywayException("Detected resolved migration not applied to database: " + s.version());
        int n = 0; String last = current;
        for (Script s : sorted) if (compareVersion(s.version(), current) > 0) {
            history.add(new HistoryRow(s.version(), s.description(), "SQL", checksum(s.sql()))); n++; last = s.version();
        }
        return n == 0 ? "Schema \"public\" is up to date. No migration necessary."
                : "Successfully applied " + n + " migrations to schema \"public\", now at version v" + last;
    }

    interface Action { String run(); }
    static void show(String label, List<HistoryRow> history, Action a) {
        String r;
        try { r = String.valueOf(a.run()); } catch (FlywayException e) { r = "FlywayException: " + e.getMessage(); }
        System.out.println(label + " -> " + r + " | history=" + history);
    }
    public static void main(String[] args) {
        List<Script> v1to4 = List.of(new Script("1", "init schema", "CREATE TABLE bookings(...);"), new Script("2", "seed data", "INSERT INTO bookings ...;"),
                new Script("3", "delivery and seat integrity", "CREATE TABLE booking_seat_claims(... UNIQUE(showtime_id, seat_id));"),
                new Script("4", "align entity schema", "ALTER TABLE bookings ADD COLUMN cancelled_at TIMESTAMPTZ;"));
        Config dev = new Config(true, "0"), prod = new Config(false, "0");
        List<HistoryRow> h1 = new ArrayList<>();
        show("1 DB mới tinh, schema rỗng (dev)", h1, () -> migrate(v1to4, h1, dev, false));
        show("2 khởi động lại", h1, () -> migrate(v1to4, h1, dev, false));
        List<Script> editedV2 = new ArrayList<>(v1to4); editedV2.set(1, new Script("2", "seed data", "INSERT INTO bookings ... -- sửa ngày suất chiếu;"));
        List<HistoryRow> h3 = new ArrayList<>(h1);
        show("3 sửa nội dung V2 đã chạy rồi khởi động", h3, () -> migrate(editedV2, h3, dev, false));
        List<HistoryRow> h4 = new ArrayList<>();
        show("4 prod: schema public chung đã có bảng của Catalog, chưa có history", h4, () -> migrate(v1to4, h4, prod, true));
        List<HistoryRow> h5 = new ArrayList<>();
        show("5 dev (baseline 0): cùng tình huống", h5, () -> migrate(v1to4, h5, dev, true));
        List<Script> withV31 = new ArrayList<>(v1to4); withV31.add(new Script("3.1", "hotfix index", "CREATE INDEX ...;"));
        List<HistoryRow> h6 = new ArrayList<>(h1);
        show("6 thêm V3_1 khi DB đã ở v4", h6, () -> migrate(withV31, h6, dev, false));
        List<HistoryRow> h7 = new ArrayList<>(h1);
        show("7 xoá file V4 khỏi code", h7, () -> migrate(v1to4.subList(0, 3), h7, dev, false));
        List<Script> withV5 = new ArrayList<>(v1to4); withV5.add(new Script("5", "add payment deadline index", "CREATE INDEX ...;"));
        List<HistoryRow> h8 = new ArrayList<>(h1);
        show("8 thêm V5", h8, () -> migrate(withV5, h8, dev, false));
    }
}
