import java.util.*;

public class AfterCommitExam {
    // ----- giả lập TransactionSynchronizationManager của Spring (đã viết sẵn) -----
    interface TransactionSynchronization { void afterCommit(); }
    static class TxManager {
        static boolean active = false;
        static final List<TransactionSynchronization> syncs = new ArrayList<>();
        static boolean isSynchronizationActive() { return active; }
        static void registerSynchronization(TransactionSynchronization s) { if (!active) throw new IllegalStateException("no tx"); syncs.add(s); }
        // chạy body trong transaction; commitFails = true mô phỏng commit lỗi (vi phạm ràng buộc khi flush...)
        static String inTransaction(Runnable body, boolean commitFails) {
            active = true; syncs.clear();
            try {
                body.run();
                if (commitFails) throw new IllegalStateException("commit thất bại");
                active = false;
                for (TransactionSynchronization s : List.copyOf(syncs)) s.afterCommit();
                return "COMMIT";
            } catch (RuntimeException e) {
                db.clear(); db.putAll(snapshot);      // rollback dữ liệu
                return "ROLLBACK";
            } finally { active = false; syncs.clear(); snapshot.clear(); snapshot.putAll(db); }
        }
    }
    static final Map<String, String> db = new TreeMap<>(), snapshot = new TreeMap<>();
    // ----- giả lập SimpMessagingTemplate + simple broker "/topic" -----
    static final Map<String, List<String>> subscriptions = new HashMap<>(); // topic -> client
    static final Map<String, List<String>> inbox = new TreeMap<>();         // client -> tin đã nhận
    static boolean brokerFails = false;
    static final List<String> warnings = new ArrayList<>();
    static void subscribe(String client, String topic) { subscriptions.computeIfAbsent(topic, k -> new ArrayList<>()).add(client); inbox.putIfAbsent(client, new ArrayList<>()); }
    static void convertAndSend(String topic, String payload) {
        if (brokerFails) throw new IllegalStateException("broker channel closed");
        for (String c : subscriptions.getOrDefault(topic, List.of())) inbox.get(c).add(payload);
    }

    // TODO (Phần B) 1 : topicFor(showtimeId) – đích STOMP của sơ đồ ghế: "/topic/showtimes." + showtimeId + ".seats"
    // @STUB return null;
    static String topicFor(String showtimeId) { return "/topic/showtimes." + showtimeId + ".seats"; }

    // TODO (Phần B) 2 : AfterCommit.run(action) – giống bookingservice/.../service/AfterCommit.java
    // - guarded = chạy action trong try/catch; lỗi thì warnings.add("Post-commit notification failed: " + message), KHÔNG ném ra
    // - đang có transaction (TxManager.isSynchronizationActive()) -> registerSynchronization, guarded chạy trong afterCommit()
    // - không có transaction -> chạy guarded ngay
    // @STUB
    static void afterCommit(Runnable action) {
        Runnable guarded = () -> { try { action.run(); } catch (RuntimeException e) { warnings.add("Post-commit notification failed: " + e.getMessage()); } };
        if (TxManager.isSynchronizationActive()) TxManager.registerSynchronization(guarded::run);
        else guarded.run();
    }

    // cancelBooking đã sửa: ghi DB trong transaction, chỉ phát RELEASE sau khi commit (đã viết sẵn)
    static void cancel(String bookingId, String showtimeId, String seats) {
        db.put(bookingId, "CANCELLED");
        afterCommit(() -> convertAndSend(topicFor(showtimeId), "RELEASE " + seats));
        System.out.println("   (trong transaction, trước commit) inbox=" + inbox);
    }
    static void show(String label, String result) {
        System.out.println(label + " -> " + result + " | db=" + db + ", inbox=" + inbox + (warnings.isEmpty() ? "" : ", warn=" + warnings));
    }
    public static void main(String[] args) {
        db.put("BK1", "PAYMENT_PENDING"); db.put("BK2", "PAYMENT_PENDING"); db.put("BK3", "PAYMENT_PENDING"); snapshot.putAll(db);
        subscribe("clientA", "/topic/showtimes.ST1.seats");
        subscribe("clientB", "/topic/showtimes.ST2.seats");
        show("1 hủy BK1 (ST1, ghế A1) – commit thành công", TxManager.inTransaction(() -> cancel("BK1", "ST1", "[A1]"), false));
        show("2 hủy BK2 (ST1, ghế A2) – commit thất bại", TxManager.inTransaction(() -> cancel("BK2", "ST1", "[A2]"), true));
        afterCommit(() -> convertAndSend(topicFor("ST2"), "LOCK [C5]"));
        show("3 gửi LOCK ngoài transaction (ST2)", "sent");
        brokerFails = true;
        show("4 hủy BK3 (ST1) – broker lỗi sau commit", TxManager.inTransaction(() -> cancel("BK3", "ST1", "[A3]"), false));
    }
}
