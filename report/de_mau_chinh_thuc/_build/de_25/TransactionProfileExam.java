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
    // @STUB return false;
    static boolean shouldRollback(Throwable t, List<Class<? extends Throwable>> rollbackFor) {
        if (t instanceof RuntimeException || t instanceof Error) return true;
        return rollbackFor.stream().anyMatch(c -> c.isInstance(t));
    }

    // TODO 2 : execute(def, body) – điều proxy làm quanh method
    // A. REQUIRED và đang có transaction -> THAM GIA: chạy body; lỗi mà shouldRollback -> đánh dấu txStack.peek().rollbackOnly = true; ném lại lỗi
    // B. còn lại (chưa có tx, hoặc REQUIRES_NEW) -> tạo Tx mới, push lên txStack, chạy body:
    //    - body ném lỗi: pop; shouldRollback -> bỏ writes; ngược lại -> db.putAll(writes) (commit); ném lại lỗi
    //    - body xong: pop; rollbackOnly -> bỏ writes và ném UnexpectedRollbackException(
    //          "Transaction silently rolled back because it has been marked as rollback-only"); ngược lại commit; trả kết quả
    // @STUB return null;
    static Object execute(TxDef def, Body body) throws Exception {
        if (def.propagation() == Propagation.REQUIRED && !txStack.isEmpty()) {
            try { return body.run(); }
            catch (Throwable t) { if (shouldRollback(t, def.rollbackFor())) txStack.peek().rollbackOnly = true; throw t; }
        }
        Tx tx = new Tx();
        txStack.push(tx);
        Object result;
        try { result = body.run(); }
        catch (Throwable t) {
            txStack.pop();
            if (!shouldRollback(t, def.rollbackFor())) db.putAll(tx.writes);
            throw t;
        }
        txStack.pop();
        if (tx.rollbackOnly) throw new UnexpectedRollbackException("Transaction silently rolled back because it has been marked as rollback-only");
        db.putAll(tx.writes);
        return result;
    }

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
    // @STUB return null;
    static String resolveProperty(String key) {
        String envKey = key.toUpperCase(Locale.ROOT).replace('.', '_').replace("-", "");
        if (env.containsKey(envKey)) return env.get(envKey);
        String profile = env.getOrDefault("SPRING_PROFILES_ACTIVE", APPLICATION_PROPERTIES.get("spring.profiles.active"));
        String raw = PROFILE_YML.getOrDefault(profile, Map.of()).getOrDefault(key, APPLICATION_PROPERTIES.get(key));
        if (raw == null || !raw.startsWith("${")) return raw;
        String inner = raw.substring(2, raw.length() - 1);
        int colon = inner.indexOf(':');
        String name = colon < 0 ? inner : inner.substring(0, colon);
        if (env.containsKey(name)) return env.get(name);
        if (colon >= 0) return inner.substring(colon + 1);
        throw new IllegalArgumentException("Could not resolve placeholder '" + name + "' in value \"" + raw + "\"");
    }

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
