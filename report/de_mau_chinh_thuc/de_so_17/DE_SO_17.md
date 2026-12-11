# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 17 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: BookingService (sơ đồ ghế, cancelBooking), Redis, TransactionSynchronizationManager và SimpMessagingTemplate/simple broker STOMP được rút gọn thành hàm tĩnh/lớp giả. Chạy `javac -encoding UTF-8 SeatMapExam.java && java SeatMapExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Xây dựng API **sơ đồ ghế của một suất chiếu** cho BookingService.

**Phân biệt:** đây là tính năng **đề xuất** (giống bài Hands-on Lab). Hiện source có hai endpoint tách rời là `GET /bookings/seat-locks/{showtimeId}` (ghế đang giữ, không kèm chủ) và `GET /bookings/seat-locks/booked/{showtimeId}` (ghế đã đặt). API mới ghép ba nguồn: ghế của phòng (Catalog gRPC), ghế đã thuộc đơn (PostgreSQL) và khóa giữ tạm (Redis).

1. **TODO 1 – statusOf:** thứ tự ưu tiên: bảo trì → đã đặt (**DB thắng Redis**) → mình đang giữ → người khác đang giữ → trống. Khách chưa đăng nhập (`userId = null`) vẫn xem được.
2. **TODO 2 – getSeatMap:**
   - Thiếu mã suất chiếu → 400; suất không tồn tại → 404.
   - Sắp theo hàng rồi theo **giá trị số** của ghế (A2 trước A10).
3. **TODO 3 – toResponse:** `BusinessException` → mã HTTP của `ErrorCode`; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 6 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Suất **ST1** có 6 ghế: A1, A2, A10, B1 (bảo trì), B2, B3.

| Ghế | Đã thuộc đơn | Khóa Redis |
|---|---|---|
| A1 | có | – |
| A2 | – | user_k |
| B1 (bảo trì) | – | user_k |
| B2 | có | user_v (**khóa còn sót**) |
| B3 | – | user_h |

**Chỉ viết các hàm TODO.**

```java
import java.util.*;

public class SeatMapExam {
    // ----- giả lập các lớp của BookingService (đã viết sẵn) -----
    enum SeatStatus { MAINTENANCE, BOOKED, HELD_BY_ME, HELD, AVAILABLE }
    enum ErrorCode {
        BAD_REQUEST(400), NOT_EXISTED(404);
        final int status; ErrorCode(int s) { status = s; }
    }
    static class BusinessException extends RuntimeException {
        final ErrorCode errorCode;
        BusinessException(ErrorCode c, String m) { super(m); errorCode = c; }
    }
    record SeatInfo(String seatId, String label, boolean isActive) { }           // từ Catalog gRPC (SeatPricingInfo)
    record SeatView(String label, SeatStatus status) { @Override public String toString() { return label + ":" + status; } }
    record ApiError(int status, String errorCode, String message) {
        @Override public String toString() { return "HTTP " + status + " {errorCode=" + errorCode + ", message=" + message + "}"; }
    }
    static final Map<String, List<SeatInfo>> catalogSeats = new HashMap<>();   // showtimeId -> ghế của phòng
    static final Map<String, Set<String>> bookedSeats = new HashMap<>();       // getBookedSeatIds (CONFIRMED, PAYMENT_PENDING, SEAT_RESERVED, USED)
    static final Map<String, String> redisLocks = new HashMap<>();             // "showtime:lock:<st>:<seat>" -> owner

    // TODO 1 : statusOf(seat, booked, lockOwner, userId) – thứ tự ưu tiên:
    // ghế không active -> MAINTENANCE; ghế thuộc booked -> BOOKED (DB thắng Redis);
    // lockOwner khác null: bằng userId -> HELD_BY_ME, khác -> HELD; còn lại -> AVAILABLE
    // (userId có thể null: khách chưa đăng nhập vẫn được xem sơ đồ, khi đó không bao giờ là HELD_BY_ME)
    static SeatStatus statusOf(SeatInfo seat, Set<String> booked, String lockOwner, String userId) { return null; }

    // TODO 2 : getSeatMap(showtimeId, userId) – API đề xuất GET /bookings/seat-map/{showtimeId}
    // - showtimeId null/rỗng -> BAD_REQUEST "Thiếu mã suất chiếu"
    // - catalogSeats không có showtimeId -> NOT_EXISTED "Không tìm thấy suất chiếu: " + showtimeId
    // - với mỗi ghế: lockOwner = redisLocks.get("showtime:lock:" + showtimeId + ":" + seatId); booked = bookedSeats (không có -> rỗng)
    // - sắp theo HÀNG (chữ cái đầu) rồi SỐ GHẾ theo GIÁ TRỊ SỐ (A2 trước A10), trả List<SeatView>
    static List<SeatView> getSeatMap(String showtimeId, String userId) { return null; }

    // TODO 3 : toResponse – BusinessException -> errorCode.status, errorCode.name(), message; còn lại -> 500 "INTERNAL_ERROR" "Lỗi hệ thống"
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        catalogSeats.put("ST1", List.of(new SeatInfo("s10", "A10", true), new SeatInfo("s2", "A2", true), new SeatInfo("s1", "A1", true),
                new SeatInfo("b1", "B1", false), new SeatInfo("b2", "B2", true), new SeatInfo("b3", "B3", true)));
        bookedSeats.put("ST1", Set.of("s1", "b2"));
        redisLocks.put("showtime:lock:ST1:s2", "user_k");
        redisLocks.put("showtime:lock:ST1:b3", "user_h");
        redisLocks.put("showtime:lock:ST1:b2", "user_v");   // khóa Redis còn sót, nhưng ghế đã vào đơn
        redisLocks.put("showtime:lock:ST1:b1", "user_k");   // ghế bảo trì
        show("1 user_k xem sơ đồ ST1", () -> getSeatMap("ST1", "user_k"));
        show("2 user_h xem sơ đồ ST1", () -> getSeatMap("ST1", "user_h"));
        show("3 khách chưa đăng nhập xem ST1", () -> getSeatMap("ST1", null));
        show("4 xem ST9", () -> getSeatMap("ST9", "user_k"));
        show("5 thiếu showtimeId", () -> getSeatMap(" ", "user_k"));
        show("6 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("redis://10.0.0.5:6379 KEYS showtime:lock:*"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 user_k xem sơ đồ ST1 -> HTTP 200 [A1:BOOKED, A2:HELD_BY_ME, A10:AVAILABLE, B1:MAINTENANCE, B2:BOOKED, B3:HELD]
2 user_h xem sơ đồ ST1 -> HTTP 200 [A1:BOOKED, A2:HELD, A10:AVAILABLE, B1:MAINTENANCE, B2:BOOKED, B3:HELD_BY_ME]
3 khách chưa đăng nhập xem ST1 -> HTTP 200 [A1:BOOKED, A2:HELD, A10:AVAILABLE, B1:MAINTENANCE, B2:BOOKED, B3:HELD]
4 xem ST9 -> HTTP 404 {errorCode=NOT_EXISTED, message=Không tìm thấy suất chiếu: ST9}
5 thiếu showtimeId -> HTTP 400 {errorCode=BAD_REQUEST, message=Thiếu mã suất chiếu}
6 lỗi bất ngờ (NullPointerException) -> HTTP 500 {errorCode=INTERNAL_ERROR, message=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** realtime phía máy chủ bằng WebSocket/STOMP, chỉ phát thông báo **sau khi transaction commit**.

Báo cáo (Mục 4.4) ghi:
- *"WebSocketConfig mở /ws/seats, cấu hình simple broker /topic; client theo dõi topic của suất chiếu."*
- *"BookingServiceImpl phát BOOKED sau khi xác nhận booking và commit."*

Báo cáo (Mục 5.4) cũng tự nêu: *"rollbackBooking còn gọi Redis/gRPC/thông báo trước commit, khác với nhánh xác nhận đã dùng AfterCommit"*. Như vậy nếu commit thất bại, client vẫn thấy RELEASE cho một ghế thực ra **chưa** được nhả.

Hãy viết:
- `topicFor`: đích STOMP của sơ đồ ghế.
- `afterCommit`: giống `AfterCommit.java`.
  - Đang có transaction → đăng ký chạy **sau commit** (rollback thì không chạy).
  - Không có transaction → chạy ngay.
  - Lỗi khi gửi chỉ ghi cảnh báo, **không** làm hỏng nghiệp vụ đã commit.

Hàm `cancel` (viết sẵn) dùng `afterCommit` để phát RELEASE.

Lưu ý: đây là mô phỏng, không mở WebSocket thật. `inbox` là các tin mỗi client đã nhận.

```java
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
    static String topicFor(String showtimeId) { return null; }

    // TODO (Phần B) 2 : AfterCommit.run(action) – giống bookingservice/.../service/AfterCommit.java
    // - guarded = chạy action trong try/catch; lỗi thì warnings.add("Post-commit notification failed: " + message), KHÔNG ném ra
    // - đang có transaction (TxManager.isSynchronizationActive()) -> registerSynchronization, guarded chạy trong afterCommit()
    // - không có transaction -> chạy guarded ngay
    static void afterCommit(Runnable action) { }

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
```

**Kết quả cần thấy:**
- Trong transaction chưa ai nhận tin; commit xong thì **chỉ** clientA (theo dõi ST1) nhận RELEASE [A1].
- Commit thất bại: DB giữ nguyên `PAYMENT_PENDING` và **không ai** nhận RELEASE [A2].
- Ngoài transaction: clientB nhận LOCK ngay.
- Broker lỗi sau commit: BK3 vẫn `CANCELLED`, chỉ có cảnh báo.

```text
   (trong transaction, trước commit) inbox={clientA=[], clientB=[]}
1 hủy BK1 (ST1, ghế A1) – commit thành công -> COMMIT | db={BK1=CANCELLED, BK2=PAYMENT_PENDING, BK3=PAYMENT_PENDING}, inbox={clientA=[RELEASE [A1]], clientB=[]}
   (trong transaction, trước commit) inbox={clientA=[RELEASE [A1]], clientB=[]}
2 hủy BK2 (ST1, ghế A2) – commit thất bại -> ROLLBACK | db={BK1=CANCELLED, BK2=PAYMENT_PENDING, BK3=PAYMENT_PENDING}, inbox={clientA=[RELEASE [A1]], clientB=[]}
3 gửi LOCK ngoài transaction (ST2) -> sent | db={BK1=CANCELLED, BK2=PAYMENT_PENDING, BK3=PAYMENT_PENDING}, inbox={clientA=[RELEASE [A1]], clientB=[LOCK [C5]]}
   (trong transaction, trước commit) inbox={clientA=[RELEASE [A1]], clientB=[LOCK [C5]]}
4 hủy BK3 (ST1) – broker lỗi sau commit -> COMMIT | db={BK1=CANCELLED, BK2=PAYMENT_PENDING, BK3=CANCELLED}, inbox={clientA=[RELEASE [A1]], clientB=[LOCK [C5]]}, warn=[Post-commit notification failed: broker channel closed]
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
