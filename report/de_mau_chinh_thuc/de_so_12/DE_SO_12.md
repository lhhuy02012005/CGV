# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 12 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: BookingServiceImpl.createBooking, CatalogGrpcClient, GlobalExceptionHandler, PostgreSQL/WAL, Kafka và Debezium được rút gọn thành hàm tĩnh/lớp giả. Chạy `javac -encoding UTF-8 BookingExam.java && java BookingExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện bước **tạo đơn đặt vé** của BookingService:
- Kiểm tra đầu vào theo đúng thứ tự trong `BookingServiceImpl.createBooking`.
- Chặn ghế đã thuộc đơn khác.
- Lấy giá từ Catalog qua gRPC (ở đây là `catalog` giả) và tính tiền.
- `GlobalExceptionHandler` trả mã HTTP theo `ErrorCode` của CommonDTO.

1. **TODO 1 – validateRequest:**
   - Suất hoặc danh sách ghế không hợp lệ → 400.
   - Bỏ ghế trùng; còn hơn 8 ghế → 400.
   - Chưa đăng nhập hoặc là khách (`guest`) → 401.
   - Trả danh sách ghế đã bỏ trùng.
2. **TODO 2 – createBooking:**
   - Ghế đã có đơn → 409.
   - Suất không tồn tại hoặc không còn `SCHEDULED` → 400.
   - Ghế không thuộc phòng hoặc đang bảo trì → 400.
   - Giá ghế = `basePrice + surcharge`. `finalAmount = total − discount`, nhỏ nhất là 0.
3. **TODO 3 – toResponse:**
   - `BusinessException` → mã HTTP của `ErrorCode`.
   - Còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 11 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Suất **ST1** (`SCHEDULED`, giá gốc 90 000):

| seatId | Nhãn | Phụ thu | Trạng thái |
|---|---|---|---|
| S1 | A1 | 0 | hoạt động |
| S2 | A2 | 0 | hoạt động, **đã thuộc đơn khác** |
| S3 | H5 | 30 000 | hoạt động |
| S4 | A4 | 0 | **bảo trì** |

Suất **ST2** đã `CANCELLED`.

**Chỉ viết các hàm TODO.**

```java
import java.util.*;

public class BookingExam {
    // ----- giả lập các lớp của BookingService / CommonDTO (đã viết sẵn) -----
    enum ErrorCode {
        BAD_REQUEST(400), UNAUTHENTICATED(401), DUPLICATE(409);
        final int status; ErrorCode(int s) { status = s; }
    }
    static class BusinessException extends RuntimeException {
        final ErrorCode errorCode;
        BusinessException(ErrorCode c, String m) { super(m); errorCode = c; }
    }
    record SeatPricingInfo(String seatId, String seatLabel, long surcharge, boolean isActive) { }
    record ShowtimePricing(String showtimeStatus, long basePrice, List<SeatPricingInfo> seats) { }
    record BookingCreateRequest(String showtimeId, List<String> seatIds) { }
    record Booking(String userId, List<String> seatLabels, long totalBaseAmount, long discountAmount, long finalAmount, String status) { }
    record ApiError(int status, String errorCode, String message) {
        @Override public String toString() { return "HTTP " + status + " {errorCode=" + errorCode + ", message=" + message + "}"; }
    }
    // fake CatalogGrpcClient.getShowtimePricing và BookingSeatRepository (ghế đã thuộc đơn đang hiệu lực)
    static final Map<String, ShowtimePricing> catalog = new HashMap<>();
    static final Set<String> bookedSeats = new HashSet<>(); // "showtimeId:seatId"

    // TODO 1 : kiểm tra đầu vào của BookingServiceImpl.createBooking – theo ĐÚNG thứ tự trong source
    // - showtimeId null, seatIds null/rỗng hoặc có phần tử null -> BAD_REQUEST "Suất chiếu và danh sách ghế phải hợp lệ!"
    // - bỏ trùng seatIds; còn > 8 ghế                           -> BAD_REQUEST "Mỗi đơn chỉ được đặt tối đa 8 ghế!"
    // - userId null/rỗng, bắt đầu "guest_" hoặc bằng "guest"   -> UNAUTHENTICATED "Vui lòng đăng nhập để đặt vé"
    // - trả danh sách ghế đã bỏ trùng (giữ thứ tự xuất hiện)
    static List<String> validateRequest(String userId, BookingCreateRequest r) { return null; }

    // TODO 2 : createBooking(userId, request, discountAmount) – discountAmount là số tiền Marketing đã duyệt qua gRPC
    // - seats = validateRequest(...)
    // - có ghế nằm trong bookedSeats -> DUPLICATE "Ghế đã có người đặt hoặc đang trong quá trình thanh toán. Vui lòng chọn ghế khác!"
    // - suất không có trong catalog  -> BAD_REQUEST "Không tìm thấy suất chiếu: " + showtimeId
    // - showtimeStatus khác "SCHEDULED" -> BAD_REQUEST "Suất chiếu không còn mở bán!"
    // - từng ghế: không có thông tin -> BAD_REQUEST "Không tìm thấy thông tin ghế: " + seatId
    //             isActive = false    -> BAD_REQUEST "Ghế " + seatLabel + " đang bảo trì, vui lòng chọn ghế khác!"
    //             giá ghế = basePrice + surcharge; cộng vào totalBaseAmount; ghi nhận seatLabel
    // - finalAmount = totalBaseAmount - discountAmount, âm thì lấy 0; trả Booking với status "PAYMENT_PENDING"
    static Booking createBooking(String userId, BookingCreateRequest r, long discountAmount) { return null; }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    // BusinessException -> errorCode.status, errorCode.name(), message của ngoại lệ
    // còn lại           -> 500, "INTERNAL_ERROR", "Lỗi hệ thống" (KHÔNG trả message gốc)
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        catalog.put("ST1", new ShowtimePricing("SCHEDULED", 90000, List.of(
                new SeatPricingInfo("S1", "A1", 0, true), new SeatPricingInfo("S2", "A2", 0, true),
                new SeatPricingInfo("S3", "H5", 30000, true), new SeatPricingInfo("S4", "A4", 0, false))));
        catalog.put("ST2", new ShowtimePricing("CANCELLED", 90000, List.of(new SeatPricingInfo("S1", "A1", 0, true))));
        bookedSeats.add("ST1:S2");
        List<String> nine = List.of("S1", "S3", "S5", "S6", "S7", "S8", "S9", "S10", "S11");
        show("1 user_k đặt S1,S3,S1 không voucher", () -> createBooking("user_k", new BookingCreateRequest("ST1", List.of("S1", "S3", "S1")), 0));
        show("2 user_k đặt S1,S3 voucher giảm 50000", () -> createBooking("user_k", new BookingCreateRequest("ST1", List.of("S1", "S3")), 50000));
        show("3 voucher giảm 500000 cho 1 ghế", () -> createBooking("user_k", new BookingCreateRequest("ST1", List.of("S1")), 500000));
        show("4 danh sách ghế có null", () -> createBooking("user_k", new BookingCreateRequest("ST1", Arrays.asList("S1", null)), 0));
        show("5 đặt 9 ghế", () -> createBooking("user_k", new BookingCreateRequest("ST1", nine), 0));
        show("6 guest_77 đặt S1", () -> createBooking("guest_77", new BookingCreateRequest("ST1", List.of("S1")), 0));
        show("7 đặt S2 (đã có đơn)", () -> createBooking("user_k", new BookingCreateRequest("ST1", List.of("S1", "S2")), 0));
        show("8 suất ST2 đã hủy", () -> createBooking("user_k", new BookingCreateRequest("ST2", List.of("S1")), 0));
        show("9 ghế S4 bảo trì", () -> createBooking("user_k", new BookingCreateRequest("ST1", List.of("S1", "S4")), 0));
        show("10 ghế S99 không thuộc phòng", () -> createBooking("user_k", new BookingCreateRequest("ST1", List.of("S99")), 0));
        show("11 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("grpc://catalog-service:9090 UNAVAILABLE"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 user_k đặt S1,S3,S1 không voucher -> HTTP 200 Booking[userId=user_k, seatLabels=[A1, H5], totalBaseAmount=210000, discountAmount=0, finalAmount=210000, status=PAYMENT_PENDING]
2 user_k đặt S1,S3 voucher giảm 50000 -> HTTP 200 Booking[userId=user_k, seatLabels=[A1, H5], totalBaseAmount=210000, discountAmount=50000, finalAmount=160000, status=PAYMENT_PENDING]
3 voucher giảm 500000 cho 1 ghế -> HTTP 200 Booking[userId=user_k, seatLabels=[A1], totalBaseAmount=90000, discountAmount=500000, finalAmount=0, status=PAYMENT_PENDING]
4 danh sách ghế có null -> HTTP 400 {errorCode=BAD_REQUEST, message=Suất chiếu và danh sách ghế phải hợp lệ!}
5 đặt 9 ghế -> HTTP 400 {errorCode=BAD_REQUEST, message=Mỗi đơn chỉ được đặt tối đa 8 ghế!}
6 guest_77 đặt S1 -> HTTP 401 {errorCode=UNAUTHENTICATED, message=Vui lòng đăng nhập để đặt vé}
7 đặt S2 (đã có đơn) -> HTTP 409 {errorCode=DUPLICATE, message=Ghế đã có người đặt hoặc đang trong quá trình thanh toán. Vui lòng chọn ghế khác!}
8 suất ST2 đã hủy -> HTTP 400 {errorCode=BAD_REQUEST, message=Suất chiếu không còn mở bán!}
9 ghế S4 bảo trì -> HTTP 400 {errorCode=BAD_REQUEST, message=Ghế A4 đang bảo trì, vui lòng chọn ghế khác!}
10 ghế S99 không thuộc phòng -> HTTP 400 {errorCode=BAD_REQUEST, message=Không tìm thấy thông tin ghế: S99}
11 lỗi bất ngờ (NullPointerException) -> HTTP 500 {errorCode=INTERNAL_ERROR, message=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** Transactional Outbox + CDC (Debezium) giải quyết dual-write giữa PostgreSQL và Kafka.

Báo cáo (Mục 5.2) ghi:
- *"Đổi thứ tự gửi Kafka trước commit cũng có cửa sổ lỗi: consumer nhận sự kiện nhưng transaction database sau đó rollback."*
- *"Mẫu Transactional Outbox ghi trạng thái nghiệp vụ và sự kiện trong cùng một giao dịch cơ sở dữ liệu"*, sau đó Debezium đọc WAL và chuyển tới Kafka.

Cấu hình `debezium/booking-outbox.json`: định tuyến theo `event_type` (ví dụ `BookingCreatedEvent` → topic `booking.created`), key là `aggregate_id`, header `__TypeId__` mang `event_type`.

Hãy viết `createBookingWithOutbox`:
- Ghi đơn và row outbox trong **cùng một** transaction.
- **Không** gọi Kafka.
- Mọi lỗi trước khi commit → rollback cả hai rồi ném `IllegalStateException`.

`createBookingDualWrite` (cách cũ) và `cdcPoll` (Debezium) đã được viết sẵn để so sánh. Quan sát dòng 4: Kafka nhận sự kiện của đơn **không tồn tại**. Quan sát dòng 6–7: Kafka sập không làm mất sự kiện.

Lưu ý: đây là mô phỏng bằng lớp giả, không phải PostgreSQL/Kafka thật.

```java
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
    static String createBookingWithOutbox(FakeDb db, String bookingId, String userId, long amount, boolean failSerialize) { return null; }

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
```

**Kết quả cần thấy:** 7 dòng.
- Tạo đơn chưa gửi Kafka ngay; Debezium gửi sau khi commit.
- Lỗi serialize thì **không có đơn, không có outbox**.
- Dual-write để lại "sự kiện ma" BK3.
- Kafka sập thì đơn vẫn commit, sự kiện chờ và được gửi khi Kafka sống lại.

```text
1 BK1 tạo đơn qua Outbox -> COMMITTED | bookings=1, outbox=1, kafka=[]
2 Debezium đọc WAL -> CDC gửi 1 sự kiện | bookings=1, outbox=1, kafka=[booking.created[key=BK1, __TypeId__=BookingCreatedEvent]]
3 BK2 lỗi serialize payload -> IllegalStateException (có nguyên nhân gốc) | bookings=1, outbox=1, kafka=[booking.created[key=BK1, __TypeId__=BookingCreatedEvent]]
4 [cách cũ] BK3 dual-write, DB rollback -> IllegalStateException: DB rollback (vi phạm UNIQUE seat_claim) | bookings=1, outbox=1, kafka=[booking.created[key=BK1, __TypeId__=BookingCreatedEvent], booking.created[key=BK3, __TypeId__=BookingCreatedEvent]]
5 Kafka sập: BK4 tạo đơn qua Outbox -> COMMITTED | bookings=2, outbox=2, kafka=[booking.created[key=BK1, __TypeId__=BookingCreatedEvent], booking.created[key=BK3, __TypeId__=BookingCreatedEvent]]
6 Debezium đọc WAL khi Kafka sập -> CDC dừng ở lsn=1 (Kafka broker không phản hồi) | bookings=2, outbox=2, kafka=[booking.created[key=BK1, __TypeId__=BookingCreatedEvent], booking.created[key=BK3, __TypeId__=BookingCreatedEvent]]
7 Kafka sống lại, Debezium đọc tiếp -> CDC gửi 1 sự kiện | bookings=2, outbox=2, kafka=[booking.created[key=BK1, __TypeId__=BookingCreatedEvent], booking.created[key=BK3, __TypeId__=BookingCreatedEvent], booking.created[key=BK4, __TypeId__=BookingCreatedEvent]]
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
