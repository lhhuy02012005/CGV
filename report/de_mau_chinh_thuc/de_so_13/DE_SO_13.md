# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 13 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: BookingServiceImpl.getBookingById/confirmBooking, GlobalExceptionHandler và listener container của Spring Kafka (retry, DLT, commit offset) được rút gọn thành hàm tĩnh. Chạy `javac -encoding UTF-8 PaymentConfirmExam.java && java PaymentConfirmExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện bước **xem đơn và xác nhận thanh toán** của BookingService:
- `getBookingById` chỉ cho **chủ đơn** xem.
- `confirmBooking` (được `PaymentEventConsumer` gọi khi nhận `payment.completed`) phải lũy đẳng, kiểm tra trạng thái và so số tiền đúng cách với `BigDecimal`.
- `GlobalExceptionHandler` trả mã HTTP theo `ErrorCode`.

1. **TODO 1 – getBookingById:** không có đơn → 400; không phải chủ đơn → `UNAUTHORIZED` (403).
2. **TODO 2 – confirmBooking:**
   - Đơn đã `CONFIRMED`/`USED` → trả `ALREADY_CONFIRMED`, không đổi gì.
   - Không còn `PAYMENT_PENDING` → `INVALID_OPERATION`.
   - Số tiền null hoặc khác `finalAmount` → 400. **So bằng `compareTo`**, không dùng `equals`.
   - Hợp lệ → `CONFIRMED` và gán `qrCodeUrl`.
3. **TODO 3 – toResponse:** `BusinessException` → mã HTTP của `ErrorCode`; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 10 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

| Đơn | Chủ | finalAmount | Trạng thái |
|---|---|---|---|
| BK1 | user_k | 180000 | PAYMENT_PENDING |
| BK2 | user_h | 90000 | CANCELLED |
| BK3 | user_v | 120000 | PAYMENT_PENDING |

**Chỉ viết các hàm TODO.**

```java
import java.math.BigDecimal;
import java.util.*;

public class PaymentConfirmExam {
    // ----- giả lập các lớp của BookingService / CommonDTO (đã viết sẵn) -----
    enum BookingStatus { PAYMENT_PENDING, CONFIRMED, CANCELLED, USED }
    enum ErrorCode {
        BAD_REQUEST(400), UNAUTHORIZED(403), INVALID_OPERATION(400);
        final int status; ErrorCode(int s) { status = s; }
    }
    static class BusinessException extends RuntimeException {
        final ErrorCode errorCode;
        BusinessException(ErrorCode c, String m) { super(m); errorCode = c; }
    }
    static class Booking {
        final String id, userId; final BigDecimal finalAmount; BookingStatus status; String qrCodeUrl;
        Booking(String id, String userId, BigDecimal finalAmount, BookingStatus status) { this.id = id; this.userId = userId; this.finalAmount = finalAmount; this.status = status; }
        @Override public String toString() { return "Booking[id=" + id + ", status=" + status + ", qrCodeUrl=" + qrCodeUrl + "]"; }
    }
    record PaymentCompletedEvent(String bookingId, BigDecimal amount, String transactionId) { }
    record ApiError(int status, String errorCode, String message) {
        @Override public String toString() { return "HTTP " + status + " {errorCode=" + errorCode + ", message=" + message + "}"; }
    }
    static final Map<String, Booking> bookingRepository = new LinkedHashMap<>(); // findById / findByIdForUpdate

    // TODO 1 : BookingServiceImpl.getBookingById(bookingId, userId) – chỉ chủ đơn mới xem được
    // - không có đơn -> BAD_REQUEST "Không tìm thấy đơn vé: " + bookingId
    // - booking.userId khác userId -> UNAUTHORIZED "Bạn không có quyền xem đơn vé này!"
    static Booking getBookingById(String bookingId, String userId) { return null; }

    // TODO 2 : BookingServiceImpl.confirmBooking(event) – được PaymentEventConsumer gọi khi nhận "payment.completed"
    // - không có đơn -> BAD_REQUEST "Không tìm thấy đơn đặt vé: " + bookingId
    // - đơn đã CONFIRMED hoặc USED -> KHÔNG đổi gì, trả "ALREADY_CONFIRMED" (lũy đẳng)
    // - đơn không phải PAYMENT_PENDING -> INVALID_OPERATION "Đơn vé không còn chờ thanh toán!"
    // - amount null hoặc KHÁC finalAmount (so bằng compareTo, vì 180000 và 180000.00 là cùng số tiền)
    //       -> BAD_REQUEST "Số tiền thanh toán không khớp đơn vé!"
    // - hợp lệ: status = CONFIRMED, qrCodeUrl = "https://api.cgv.vn/api/v1/tickets/qr/" + id; trả "CONFIRMED"
    static String confirmBooking(PaymentCompletedEvent e) { return null; }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    // BusinessException -> errorCode.status, errorCode.name(), message; còn lại -> 500, "INTERNAL_ERROR", "Lỗi hệ thống"
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    static BigDecimal bd(String s) { return new BigDecimal(s); }
    public static void main(String[] args) {
        bookingRepository.put("BK1", new Booking("BK1", "user_k", bd("180000"), BookingStatus.PAYMENT_PENDING));
        bookingRepository.put("BK2", new Booking("BK2", "user_h", bd("90000"), BookingStatus.CANCELLED));
        bookingRepository.put("BK3", new Booking("BK3", "user_v", bd("120000"), BookingStatus.PAYMENT_PENDING));
        show("1 user_k xem BK1", () -> getBookingById("BK1", "user_k"));
        show("2 user_h xem BK1", () -> getBookingById("BK1", "user_h"));
        show("3 xem BK404", () -> getBookingById("BK404", "user_k"));
        show("4 thanh toán BK1 số tiền 180000.00", () -> confirmBooking(new PaymentCompletedEvent("BK1", bd("180000.00"), "TX1")) + " " + bookingRepository.get("BK1"));
        show("5 sự kiện BK1 giao lại", () -> confirmBooking(new PaymentCompletedEvent("BK1", bd("180000"), "TX1")));
        show("6 thanh toán BK2 đã hủy", () -> confirmBooking(new PaymentCompletedEvent("BK2", bd("90000"), "TX2")));
        show("7 thanh toán BK3 thiếu tiền", () -> confirmBooking(new PaymentCompletedEvent("BK3", bd("12000"), "TX3")));
        show("8 thanh toán BK3 amount null", () -> confirmBooking(new PaymentCompletedEvent("BK3", null, "TX3")));
        show("9 thanh toán BK404", () -> confirmBooking(new PaymentCompletedEvent("BK404", bd("1"), "TX4")));
        show("10 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("kafka://broker-2:9094 offset=42"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 user_k xem BK1 -> HTTP 200 Booking[id=BK1, status=PAYMENT_PENDING, qrCodeUrl=null]
2 user_h xem BK1 -> HTTP 403 {errorCode=UNAUTHORIZED, message=Bạn không có quyền xem đơn vé này!}
3 xem BK404 -> HTTP 400 {errorCode=BAD_REQUEST, message=Không tìm thấy đơn vé: BK404}
4 thanh toán BK1 số tiền 180000.00 -> HTTP 200 CONFIRMED Booking[id=BK1, status=CONFIRMED, qrCodeUrl=https://api.cgv.vn/api/v1/tickets/qr/BK1]
5 sự kiện BK1 giao lại -> HTTP 200 ALREADY_CONFIRMED
6 thanh toán BK2 đã hủy -> HTTP 400 {errorCode=INVALID_OPERATION, message=Đơn vé không còn chờ thanh toán!}
7 thanh toán BK3 thiếu tiền -> HTTP 400 {errorCode=BAD_REQUEST, message=Số tiền thanh toán không khớp đơn vé!}
8 thanh toán BK3 amount null -> HTTP 400 {errorCode=BAD_REQUEST, message=Số tiền thanh toán không khớp đơn vé!}
9 thanh toán BK404 -> HTTP 400 {errorCode=BAD_REQUEST, message=Không tìm thấy đơn đặt vé: BK404}
10 lỗi bất ngờ (NullPointerException) -> HTTP 500 {errorCode=INTERNAL_ERROR, message=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** thử lại có backoff và hàng đợi thư chết (DLT) cho consumer Kafka; giữ thứ tự theo message key.

Báo cáo ghi:
- Mục 5.1: *"bên gọi cần chính sách thử lại phù hợp"*.
- Mục 5.1: *"các bản ghi cùng key đi vào cùng partition và được đọc theo thứ tự trong partition đó"*.
- `scripts/init-kafka-topics.sh` tạo sẵn các topic `*.DLT` (ví dụ `payment.completed.DLT`).

Hãy viết `handle`, mô phỏng `DefaultErrorHandler` + `DeadLetterPublishingRecoverer` của Spring Kafka:
- **Lỗi tạm thời** (`TransientDataAccessException`): thử tối đa 3 lần, chờ 1000 ms giữa hai lần.
- **Lỗi dữ liệu** (`BusinessException`, `DeserializationException`): **không** thử lại, đưa vào DLT ngay.
- Hết lượt thử: đưa vào `<topic>.DLT` cùng partition, cùng key, header `x-exception` là tên lớp lỗi.
- Sau khi đưa vào DLT vẫn **commit offset** để partition không bị kẹt.

Dòng 6 (viết sẵn) cho thấy hai sự kiện cùng key `BK7` luôn vào cùng một partition.

Lưu ý: đây là mô phỏng, không chạy Kafka thật. `sleeps` ghi lại thời gian chờ thay cho `Thread.sleep`.

```java
import java.util.*;

public class RetryDltExam {
    // ----- giả lập Spring Kafka listener container (đã viết sẵn) -----
    record ConsumerRecord(String topic, int partition, long offset, String key, String value) { }
    record DltRecord(String topic, int partition, String key, String exceptionHeader) {
        @Override public String toString() { return topic + "[p=" + partition + ", key=" + key + ", x-exception=" + exceptionHeader + "]"; }
    }
    static class BusinessException extends RuntimeException { BusinessException(String m) { super(m); } }                       // lỗi dữ liệu: thử lại cũng vô ích
    static class DeserializationException extends RuntimeException { DeserializationException(String m) { super(m); } }         // payload hỏng
    static class TransientDataAccessException extends RuntimeException { TransientDataAccessException(String m) { super(m); } } // DB/mạng chập chờn
    interface Listener { void onMessage(ConsumerRecord r); }

    static final int MAX_ATTEMPTS = 3;          // 1 lần đầu + 2 lần thử lại  (FixedBackOff(1000, 2))
    static final long BACKOFF_MS = 1000;
    static final List<Long> sleeps = new ArrayList<>();          // thay cho Thread.sleep: ghi lại thời gian chờ
    static final List<DltRecord> dlt = new ArrayList<>();         // DeadLetterPublishingRecoverer gửi vào đây
    static final Map<Integer, Long> committed = new TreeMap<>();  // partition -> offset đã commit (ack)
    static void commit(ConsumerRecord r) { committed.put(r.partition(), r.offset()); }
    static void sleep(long ms) { sleeps.add(ms); }
    static int partitionFor(String key, int partitions) { return Math.floorMod(key.hashCode(), partitions); } // mô phỏng partitioner theo key

    // TODO (Phần B): handle(record, listener) – DefaultErrorHandler + DeadLetterPublishingRecoverer
    // - gọi listener.onMessage(record) tối đa MAX_ATTEMPTS lần; giữa hai lần gọi sleep(BACKOFF_MS)
    // - thành công -> commit(record); trả "OK sau " + n + " lần"
    // - BusinessException hoặc DeserializationException: KHÔNG thử lại -> gửi DLT ngay
    // - hết MAX_ATTEMPTS lần vẫn lỗi -> gửi DLT
    // - gửi DLT: dlt.add(new DltRecord(record.topic() + ".DLT", record.partition(), record.key(), tên lớp ngoại lệ (getSimpleName)));
    //   rồi commit(record) (để partition chạy tiếp, không kẹt); trả "DLT sau " + n + " lần"
    static String handle(ConsumerRecord record, Listener listener) { return null; }

    static void show(String label, ConsumerRecord r, Listener l) {
        sleeps.clear();
        String res = handle(r, l);
        System.out.println(label + " -> " + res + " | sleeps=" + sleeps + ", committed=" + committed + ", dlt=" + dlt);
    }
    public static void main(String[] args) {
        String t = "payment.completed";
        int[] calls = new int[1];
        show("1 BK1 xử lý ngay được", new ConsumerRecord(t, 0, 10, "BK1", "{...}"), r -> { });
        calls[0] = 0;
        show("2 BK2 DB chập chờn 1 lần", new ConsumerRecord(t, 1, 20, "BK2", "{...}"),
                r -> { if (++calls[0] == 1) throw new TransientDataAccessException("DB timeout"); });
        show("3 BK3 DB lỗi mãi", new ConsumerRecord(t, 2, 30, "BK3", "{...}"), r -> { throw new TransientDataAccessException("DB timeout"); });
        show("4 BK4 số tiền không khớp", new ConsumerRecord(t, 0, 11, "BK4", "{...}"), r -> { throw new BusinessException("Số tiền thanh toán không khớp đơn vé!"); });
        show("5 BK5 payload hỏng", new ConsumerRecord(t, 1, 21, "BK5", "{oops"), r -> { throw new DeserializationException("Unexpected character"); });
        System.out.println("6 hai sự kiện của BK7 (created, confirmed) -> partition " + partitionFor("BK7", 3) + " và " + partitionFor("BK7", 3)
                + " | BK8 -> partition " + partitionFor("BK8", 3));
    }
}
```

**Kết quả cần thấy:** 6 dòng.
1. Thành công ngay, không chờ.
2. Lỗi tạm thời một lần → thành công ở lần 2, chờ 1 lần.
3. Lỗi mãi → vào DLT sau 3 lần, chờ 2 lần.
4. Số tiền không khớp → DLT ngay sau 1 lần.
5. Payload hỏng → DLT ngay sau 1 lần.
6. Mọi trường hợp đều đã commit offset.

```text
1 BK1 xử lý ngay được -> OK sau 1 lần | sleeps=[], committed={0=10}, dlt=[]
2 BK2 DB chập chờn 1 lần -> OK sau 2 lần | sleeps=[1000], committed={0=10, 1=20}, dlt=[]
3 BK3 DB lỗi mãi -> DLT sau 3 lần | sleeps=[1000, 1000], committed={0=10, 1=20, 2=30}, dlt=[payment.completed.DLT[p=2, key=BK3, x-exception=TransientDataAccessException]]
4 BK4 số tiền không khớp -> DLT sau 1 lần | sleeps=[], committed={0=11, 1=20, 2=30}, dlt=[payment.completed.DLT[p=2, key=BK3, x-exception=TransientDataAccessException], payment.completed.DLT[p=0, key=BK4, x-exception=BusinessException]]
5 BK5 payload hỏng -> DLT sau 1 lần | sleeps=[], committed={0=11, 1=21, 2=30}, dlt=[payment.completed.DLT[p=2, key=BK3, x-exception=TransientDataAccessException], payment.completed.DLT[p=0, key=BK4, x-exception=BusinessException], payment.completed.DLT[p=1, key=BK5, x-exception=DeserializationException]]
6 hai sự kiện của BK7 (created, confirmed) -> partition 1 và 1 | BK8 -> partition 2
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
