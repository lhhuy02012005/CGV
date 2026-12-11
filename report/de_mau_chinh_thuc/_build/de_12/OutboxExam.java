import java.util.*;

public class OutboxExam {
    // ----- giả lập PostgreSQL (transaction + WAL), Kafka và Debezium (đã viết sẵn) -----
    record BookingRow(String id, String userId, long finalAmount) { }
    record OutboxRow(long lsn, String id, String aggregateType, String aggregateId, String eventType, String payload) { }
    record KafkaRecord(String topic, String key, String typeIdHeader, String value) {
        @Override public String toString() { return topic + "[key=" + key + ", __TypeId__=" + typeIdHeader + "]"; }
    }
    static class FakeDb {
        final List<BookingRow> bookings = new ArrayList<>();
        final List<OutboxRow> outbox = new ArrayList<>();   // chỉ chứa row ĐÃ commit (Debezium đọc từ WAL)
        long lsn = 0; int seq = 0;
        Tx begin() { return new Tx(this); }
    }
    static class Tx {
        final FakeDb db; final List<BookingRow> b = new ArrayList<>(); final List<String[]> o = new ArrayList<>(); boolean done;
        Tx(FakeDb db) { this.db = db; }
        void insertBooking(BookingRow r) { b.add(r); }
        void insertOutbox(String aggregateType, String aggregateId, String eventType, String payload) { o.add(new String[]{aggregateType, aggregateId, eventType, payload}); }
        void commit() {
            if (done) throw new IllegalStateException("transaction đã kết thúc");
            db.bookings.addAll(b);
            for (String[] x : o) db.outbox.add(new OutboxRow(++db.lsn, "evt-" + (++db.seq), x[0], x[1], x[2], x[3]));
            done = true;
        }
        void rollback() { b.clear(); o.clear(); done = true; }
    }
    static class FakeKafka {
        final List<KafkaRecord> log = new ArrayList<>(); boolean down;
        void send(KafkaRecord r) { if (down) throw new IllegalStateException("Kafka broker không phản hồi"); log.add(r); }
    }
    // Debezium + EventRouter: route.by.field = event_type, event.key = aggregate_id, header __TypeId__ = event_type
    static final Map<String, String> ROUTE = Map.of("BookingCreatedEvent", "booking.created", "BookingConfirmedEvent", "booking.confirmed");
    static long cdcOffset = 0; // replication slot: vị trí WAL đã chuyển giao xong
    static String cdcPoll(FakeDb db, FakeKafka kafka) {
        int sent = 0;
        for (OutboxRow r : db.outbox) {
            if (r.lsn() <= cdcOffset) continue;
            try { kafka.send(new KafkaRecord(ROUTE.get(r.eventType()), r.aggregateId(), r.eventType(), r.payload())); }
            catch (RuntimeException e) { return "CDC dừng ở lsn=" + cdcOffset + " (" + e.getMessage() + ")"; }
            cdcOffset = r.lsn(); sent++;
        }
        return "CDC gửi " + sent + " sự kiện";
    }
    static String toJson(String bookingId, String userId, long amount, boolean failSerialize) {
        if (failSerialize) throw new IllegalArgumentException("Jackson: không serialize được trường paymentDeadline");
        return "{\"bookingId\":\"" + bookingId + "\",\"userId\":\"" + userId + "\",\"finalAmount\":" + amount + "}";
    }
    // Cách CŨ (dual-write) – đã viết sẵn để so sánh: gửi Kafka ngay trong lúc transaction DB chưa commit
    static String createBookingDualWrite(FakeDb db, FakeKafka kafka, String bookingId, String userId, long amount, boolean dbFailsAtCommit) {
        Tx tx = db.begin();
        tx.insertBooking(new BookingRow(bookingId, userId, amount));
        kafka.send(new KafkaRecord("booking.created", bookingId, "BookingCreatedEvent", toJson(bookingId, userId, amount, false)));
        if (dbFailsAtCommit) { tx.rollback(); throw new IllegalStateException("DB rollback (vi phạm UNIQUE seat_claim)"); }
        tx.commit();
        return "COMMITTED";
    }

    // TODO (Phần B): createBookingWithOutbox – Transactional Outbox như BookingServiceImpl.createBooking
    // - mở tx = db.begin(); insertBooking(...);
    //   payload = toJson(bookingId, userId, amount, failSerialize);
    //   insertOutbox("BOOKING", bookingId, "BookingCreatedEvent", payload); commit; trả "COMMITTED"
    // - KHÔNG gọi kafka trong hàm này (CDC sẽ đọc outbox sau khi commit)
    // - bất kỳ RuntimeException nào trước commit -> tx.rollback() rồi ném
    //   new IllegalStateException("Cannot persist outbox; transaction must roll back", e)
    // @STUB return null;
    static String createBookingWithOutbox(FakeDb db, String bookingId, String userId, long amount, boolean failSerialize) {
        Tx tx = db.begin();
        try {
            tx.insertBooking(new BookingRow(bookingId, userId, amount));
            String payload = toJson(bookingId, userId, amount, failSerialize);
            tx.insertOutbox("BOOKING", bookingId, "BookingCreatedEvent", payload);
            tx.commit();
            return "COMMITTED";
        } catch (RuntimeException e) {
            tx.rollback();
            throw new IllegalStateException("Cannot persist outbox; transaction must roll back", e);
        }
    }

    interface Action { Object run(); }
    static void show(String label, FakeDb db, FakeKafka kafka, Action a) {
        String r;
        try { r = String.valueOf(a.run()); }
        catch (RuntimeException e) { r = e.getClass().getSimpleName() + (e.getCause() != null ? " (có nguyên nhân gốc)" : ": " + e.getMessage()); }
        System.out.println(label + " -> " + r + " | bookings=" + db.bookings.size() + ", outbox=" + db.outbox.size() + ", kafka=" + kafka.log);
    }
    public static void main(String[] args) {
        FakeDb db = new FakeDb(); FakeKafka kafka = new FakeKafka();
        show("1 BK1 tạo đơn qua Outbox", db, kafka, () -> createBookingWithOutbox(db, "BK1", "user_k", 180000, false));
        show("2 Debezium đọc WAL", db, kafka, () -> cdcPoll(db, kafka));
        show("3 BK2 lỗi serialize payload", db, kafka, () -> createBookingWithOutbox(db, "BK2", "user_k", 90000, true));
        show("4 [cách cũ] BK3 dual-write, DB rollback", db, kafka, () -> createBookingDualWrite(db, kafka, "BK3", "user_h", 90000, true));
        kafka.down = true;
        show("5 Kafka sập: BK4 tạo đơn qua Outbox", db, kafka, () -> createBookingWithOutbox(db, "BK4", "user_v", 120000, false));
        show("6 Debezium đọc WAL khi Kafka sập", db, kafka, () -> cdcPoll(db, kafka));
        kafka.down = false;
        show("7 Kafka sống lại, Debezium đọc tiếp", db, kafka, () -> cdcPoll(db, kafka));
    }
}
