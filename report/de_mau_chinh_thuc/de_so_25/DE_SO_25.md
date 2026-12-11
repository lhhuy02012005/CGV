# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 25 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: TransactionInterceptor (proxy AOP của @Transactional), Environment của Spring Boot (profile, biến môi trường, placeholder) và Flyway được rút gọn thành hàm tĩnh; dữ liệu cấu hình lấy từ bookingservice/src/main/resources. Chạy `javac -encoding UTF-8 TransactionProfileExam.java && java TransactionProfileExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hai cơ chế **Tầng 1 – chọn thêm** của Spring Boot mà báo cáo trình bày ở Mục 2.4 (*"AOP, proxy, transaction, profile và tự cấu hình"*):

**(a) `@Transactional` qua proxy AOP.** Viết phần lõi của `TransactionInterceptor`:
- Quy tắc rollback mặc định.
- `rollbackFor`.
- `REQUIRED` tham gia transaction đang có (con lỗi thì cả transaction bị đánh dấu *rollback-only*).
- `REQUIRES_NEW` mở transaction độc lập.

Kịch bản T6 (viết sẵn) minh họa self-invocation, giống `ProxyTransactionTest`.

**(b) Cấu hình theo profile.** Viết cách Spring Boot chọn giá trị của một khóa cấu hình theo thứ tự ưu tiên:
- biến môi trường (relaxed binding);
- `application-<profile>.yml`;
- `application.properties`.

Kèm theo việc thay placeholder `${DB_URL:...}` như trong `application-dev.yml`/`application-prod.yml` của BookingService.

1. **TODO 1 – shouldRollback:** `RuntimeException`/`Error` → rollback. Lỗi checked → **commit**, trừ khi khai báo trong `rollbackFor`.
2. **TODO 2 – execute:** tham gia hoặc tạo transaction mới; commit hoặc rollback; ném `UnexpectedRollbackException` khi transaction bị đánh dấu rollback-only mà hàm cha vẫn kết thúc bình thường.
3. **TODO 3 – resolveProperty:** biến môi trường (`spring.datasource.url` ↔ `SPRING_DATASOURCE_URL`) → file của profile (`SPRING_PROFILES_ACTIVE` hoặc `spring.profiles.active=dev`) → `application.properties`; rồi thay placeholder; thiếu biến và không có giá trị mặc định → lỗi.
4. Chạy chương trình và đối chiếu 13 dòng kết quả. Lưu ý `db` dùng **chung** cho các dòng T, nên dữ liệu tích lũy dần.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

- `application.properties`: `spring.profiles.active=dev`.
- **dev**: `server.port=${SERVER_PORT:8082}`, `spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/cgv}`, `baseline-on-migrate=true`, `cooldown-enabled=${SEAT_LOCK_COOLDOWN_ENABLED:false}`.
- **prod**: `spring.datasource.url=${DB_URL}` (**không có giá trị mặc định**), `baseline-on-migrate=false`.

**Chỉ viết các hàm TODO.**

```java
import java.io.IOException;
import java.util.*;

public class TransactionProfileExam {
    // ===== Phần 1: TransactionInterceptor rút gọn (proxy AOP quanh method @Transactional) – đã viết sẵn =====
    enum Propagation { REQUIRED, REQUIRES_NEW }
    record TxDef(Propagation propagation, List<Class<? extends Throwable>> rollbackFor) { }
    static class UnexpectedRollbackException extends RuntimeException { UnexpectedRollbackException(String m) { super(m); } }
    static class Tx { final Map<String, String> writes = new LinkedHashMap<>(); boolean rollbackOnly; }
    static final Map<String, String> db = new TreeMap<>();         // dữ liệu đã commit
    static final Deque<Tx> txStack = new ArrayDeque<>();           // transaction hiện tại ở đỉnh
    static void write(String k, String v) { if (txStack.isEmpty()) db.put(k, v); else txStack.peek().writes.put(k, v); } // không có tx -> auto-commit
    interface Body { Object run() throws Exception; }
    static TxDef tx() { return new TxDef(Propagation.REQUIRED, List.of()); }

    // TODO 1 : shouldRollback(t, rollbackFor) – quy tắc mặc định của @Transactional
    // - RuntimeException hoặc Error -> true
    // - ngoại lệ checked -> true CHỈ KHI là instance của một lớp trong rollbackFor; ngược lại false (vẫn COMMIT!)
    static boolean shouldRollback(Throwable t, List<Class<? extends Throwable>> rollbackFor) { return false; }

    // TODO 2 : execute(def, body) – điều proxy làm quanh method
    // A. REQUIRED và đang có transaction -> THAM GIA: chạy body; lỗi mà shouldRollback -> đánh dấu txStack.peek().rollbackOnly = true; ném lại lỗi
    // B. còn lại (chưa có tx, hoặc REQUIRES_NEW) -> tạo Tx mới, push lên txStack, chạy body:
    //    - body ném lỗi: pop; shouldRollback -> bỏ writes; ngược lại -> db.putAll(writes) (commit); ném lại lỗi
    //    - body xong: pop; rollbackOnly -> bỏ writes và ném UnexpectedRollbackException(
    //          "Transaction silently rolled back because it has been marked as rollback-only"); ngược lại commit; trả kết quả
    static Object execute(TxDef def, Body body) throws Exception { return null; }

    // ===== Phần 2: Environment của Spring Boot rút gọn – đã viết sẵn =====
    static final Map<String, String> APPLICATION_PROPERTIES = Map.of("spring.application.name", "bookingservice", "spring.profiles.active", "dev");
    static final Map<String, Map<String, String>> PROFILE_YML = Map.of(
            "dev", Map.of("server.port", "${SERVER_PORT:8082}", "spring.datasource.url", "${DB_URL:jdbc:postgresql://localhost:5432/cgv}",
                    "spring.flyway.baseline-on-migrate", "true", "booking.seat-lock.cooldown-enabled", "${SEAT_LOCK_COOLDOWN_ENABLED:false}"),
            "prod", Map.of("server.port", "${SERVER_PORT:8082}", "spring.datasource.url", "${DB_URL}", "spring.flyway.baseline-on-migrate", "false"));
    static Map<String, String> env = new HashMap<>();             // biến môi trường của container

    // TODO 3 : resolveProperty(key) – thứ tự ưu tiên (cao -> thấp):
    // 1. biến môi trường theo relaxed binding: key viết HOA, '.' -> '_', bỏ '-'   (spring.datasource.url -> SPRING_DATASOURCE_URL)
    // 2. application-<profile>.yml, profile = env "SPRING_PROFILES_ACTIVE" nếu có, ngược lại "spring.profiles.active" trong APPLICATION_PROPERTIES
    // 3. APPLICATION_PROPERTIES
    // không có ở đâu -> null.  Giá trị dạng "${TEN}" hoặc "${TEN:macDinh}": thay bằng env TEN, không có thì macDinh;
    // không có cả hai -> IllegalArgumentException("Could not resolve placeholder '" + TEN + "' in value \"" + giá trị gốc + "\"")
    static String resolveProperty(String key) { return null; }

    interface Action { Object run() throws Exception; }
    static void show(String label, Action a) {
        String r;
        try { r = String.valueOf(a.run()); } catch (Throwable t) { r = t.getClass().getSimpleName() + ": " + t.getMessage(); }
        System.out.println(label + " -> " + r + (label.startsWith("T") ? " | db=" + db : ""));
    }
    public static void main(String[] args) {
        show("T1 lưu BK1 rồi ném IllegalStateException", () -> execute(tx(), () -> { write("BK1", "PENDING"); throw new IllegalStateException("ghế đã có người giữ"); }));
        show("T2 lưu BK2 rồi ném IOException (checked)", () -> execute(tx(), () -> { write("BK2", "PENDING"); throw new IOException("Brevo timeout"); }));
        show("T3 như T2 nhưng rollbackFor = Exception.class", () -> execute(new TxDef(Propagation.REQUIRED, List.of(Exception.class)),
                () -> { write("BK3", "PENDING"); throw new IOException("Brevo timeout"); }));
        show("T4 hàm con REQUIRED lỗi, hàm cha bắt lỗi rồi chạy tiếp", () -> execute(tx(), () -> {
            write("BK4", "PENDING");
            try { execute(tx(), () -> { throw new IllegalStateException("voucher hết lượt"); }); } catch (IllegalStateException ignored) { }
            return "cha return bình thường";
        }));
        show("T5 ghi audit bằng REQUIRES_NEW rồi hàm cha lỗi", () -> execute(tx(), () -> {
            write("BK5", "PENDING");
            execute(new TxDef(Propagation.REQUIRES_NEW, List.of()), () -> { write("AUDIT-BK5", "tried"); return null; });
            throw new IllegalStateException("thanh toán lỗi");
        }));
        show("T6 self-invocation: gọi this.inner() có @Transactional từ hàm KHÔNG có @Transactional", () -> {
            write("BK6", "PENDING");                                   // this.inner(): không qua proxy -> không có transaction
            throw new IllegalStateException("lỗi sau khi ghi");
        });
        show("C1 server.port (profile mặc định)", () -> resolveProperty("server.port"));
        env.put("SERVER_PORT", "9999");
        show("C2 server.port khi có env SERVER_PORT=9999", () -> resolveProperty("server.port"));
        env.put("SPRING_DATASOURCE_URL", "jdbc:postgresql://db-rds:5432/cgv");
        show("C3 spring.datasource.url khi có env SPRING_DATASOURCE_URL", () -> resolveProperty("spring.datasource.url"));
        show("C4 booking.seat-lock.cooldown-enabled", () -> resolveProperty("booking.seat-lock.cooldown-enabled"));
        env.clear(); env.put("SPRING_PROFILES_ACTIVE", "prod");
        show("C5 profile prod: spring.flyway.baseline-on-migrate", () -> resolveProperty("spring.flyway.baseline-on-migrate"));
        show("C6 profile prod, thiếu DB_URL: spring.datasource.url", () -> resolveProperty("spring.datasource.url"));
        show("C7 spring.application.name", () -> resolveProperty("spring.application.name"));
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
T1 lưu BK1 rồi ném IllegalStateException -> IllegalStateException: ghế đã có người giữ | db={}
T2 lưu BK2 rồi ném IOException (checked) -> IOException: Brevo timeout | db={BK2=PENDING}
T3 như T2 nhưng rollbackFor = Exception.class -> IOException: Brevo timeout | db={BK2=PENDING}
T4 hàm con REQUIRED lỗi, hàm cha bắt lỗi rồi chạy tiếp -> UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only | db={BK2=PENDING}
T5 ghi audit bằng REQUIRES_NEW rồi hàm cha lỗi -> IllegalStateException: thanh toán lỗi | db={AUDIT-BK5=tried, BK2=PENDING}
T6 self-invocation: gọi this.inner() có @Transactional từ hàm KHÔNG có @Transactional -> IllegalStateException: lỗi sau khi ghi | db={AUDIT-BK5=tried, BK2=PENDING, BK6=PENDING}
C1 server.port (profile mặc định) -> 8082
C2 server.port khi có env SERVER_PORT=9999 -> 9999
C3 spring.datasource.url khi có env SPRING_DATASOURCE_URL -> jdbc:postgresql://db-rds:5432/cgv
C4 booking.seat-lock.cooldown-enabled -> false
C5 profile prod: spring.flyway.baseline-on-migrate -> false
C6 profile prod, thiếu DB_URL: spring.datasource.url -> IllegalArgumentException: Could not resolve placeholder 'DB_URL' in value "${DB_URL}"
C7 spring.application.name -> bookingservice
```

## B. Phần B – Xác nhận Tầng 2/3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** quản lý tiến hóa schema bằng Flyway: version, checksum, baseline, validate khi khởi động.

Theo tài liệu các tầng, đây là mục *khả năng tái lập*, nằm giữa Tầng 2 và Tầng 3.

Báo cáo (Mục 3.3) và README mục 5 ghi:
- Flyway chạy khi ứng dụng khởi động; mỗi service có **bảng lịch sử riêng** (`flyway_booking_schema_history`).
- Hibernate dùng `ddl-auto: validate`.
- *"Baseline 0 trong profile dev cho phép V1 vẫn được thực hiện khi schema dùng chung đã có bảng của dịch vụ khác"*, còn prod đặt `baseline-on-migrate: false`.
- README mục 9 dặn: lỗi *"Flyway checksum/schema validation"* thì *"Không xóa volume hoặc sửa lịch sử để bỏ qua lỗi"*.

Hãy viết `migrate`, thực hiện theo thứ tự:
1. Baseline (hoặc báo lỗi) khi schema chung đã có bảng mà chưa có lịch sử.
2. Validate các migration đã chạy: còn file không, checksum còn khớp không.
3. Chặn migration cũ chưa chạy (out-of-order).
4. Áp các phiên bản mới theo thứ tự.

Lưu ý: checksum dùng CRC32 như Flyway; không chạy SQL thật.

```java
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
    static String migrate(List<Script> scripts, List<HistoryRow> history, Config cfg, boolean schemaHasOtherTables) { return null; }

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
```

**Kết quả cần thấy:** 8 dòng.
1. DB mới → áp V1–V4.
2. Khởi động lại → không làm gì.
3. Sửa V2 đã chạy → **checksum mismatch**.
4. Prod + schema chung chưa có lịch sử → lỗi *non-empty schema*.
5. Dev baseline 0 → ghi baseline v0 rồi áp V1–V4.
6. Thêm V3_1 khi đã ở v4 → lỗi *not applied*.
7. Xóa file V4 → lỗi *not resolved locally*.
8. Thêm V5 → áp đúng 1.

```text
1 DB mới tinh, schema rỗng (dev) -> Successfully applied 4 migrations to schema "public", now at version v4 | history=[v1, v2, v3, v4]
2 khởi động lại -> Schema "public" is up to date. No migration necessary. | history=[v1, v2, v3, v4]
3 sửa nội dung V2 đã chạy rồi khởi động -> FlywayException: Migration checksum mismatch for migration version 2 | history=[v1, v2, v3, v4]
4 prod: schema public chung đã có bảng của Catalog, chưa có history -> FlywayException: Found non-empty schema(s) "public" but no schema history table. Use baseline() or set baselineOnMigrate to true to initialize the schema history table. | history=[]
5 dev (baseline 0): cùng tình huống -> Successfully applied 4 migrations to schema "public", now at version v4 | history=[v0(baseline), v1, v2, v3, v4]
6 thêm V3_1 khi DB đã ở v4 -> FlywayException: Detected resolved migration not applied to database: 3.1 | history=[v1, v2, v3, v4]
7 xoá file V4 khỏi code -> FlywayException: Detected applied migration not resolved locally: 4 | history=[v1, v2, v3, v4]
8 thêm V5 -> Successfully applied 1 migrations to schema "public", now at version v5 | history=[v1, v2, v3, v4, v5]
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
