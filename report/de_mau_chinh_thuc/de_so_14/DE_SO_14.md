# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 14 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: BookingServiceImpl.cancelBooking/getPendingBooking/rollbackBooking, GlobalExceptionHandler, Redis và MarketingService (gRPC) được rút gọn thành hàm tĩnh/lớp giả. Chạy `javac -encoding UTF-8 CancelBookingExam.java && java CancelBookingExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện chức năng **khách tự hủy đơn và tra cứu đơn đang chờ thanh toán** của BookingService:
- Chỉ **chủ đơn** được hủy.
- Chỉ đơn `PAYMENT_PENDING` mới hủy được.
- Đơn còn giao dịch VNPay chưa đối soát thì **không được** nhả ghế.
- `GET /bookings/my-pending` chỉ trả đơn chờ thanh toán **mới nhất của chính chủ**.

1. **TODO 1 – hasUnsettledPayment:** có payment `VNPAY` của đơn với trạng thái `PENDING`, `SUCCESS` hoặc `REFUND_PENDING`.
2. **TODO 2a – cancelBooking:**
   - Kiểm theo thứ tự: không tồn tại → 400; không phải chủ → 403; không còn chờ thanh toán → 400; VNPay chưa đối soát → `INVALID_OPERATION`.
   - Hợp lệ → xóa claim ghế, chuyển `CANCELLED`.
3. **TODO 2b – getPendingBooking:** đơn `PAYMENT_PENDING` có `createdAt` lớn nhất của đúng người dùng và suất chiếu; không có → `null`.
4. **TODO 3 – toResponse:** `BusinessException` → mã HTTP của `ErrorCode`; còn lại → 500 "Lỗi hệ thống".
5. Chạy chương trình và đối chiếu 10 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

| Đơn | Chủ | Suất | createdAt | Trạng thái | Claim | Payment |
|---|---|---|---|---|---|---|
| BK1 | user_k | ST1 | 100 | PAYMENT_PENDING | A1 | – |
| BK2 | user_k | ST1 | 200 | PAYMENT_PENDING | A2 | VNPAY **FAILED** |
| BK3 | user_h | ST1 | 150 | CONFIRMED | B1 | – |
| BK4 | user_v | ST2 | 300 | PAYMENT_PENDING | C1 | VNPAY **PENDING** |

**Chỉ viết các hàm TODO.**

```java
import java.util.*;

public class CancelBookingExam {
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
        final String id, userId, showtimeId; final long createdAt; BookingStatus status;
        Booking(String id, String userId, String showtimeId, long createdAt, BookingStatus s) { this.id = id; this.userId = userId; this.showtimeId = showtimeId; this.createdAt = createdAt; status = s; }
        @Override public String toString() { return "Booking[id=" + id + ", status=" + status + "]"; }
    }
    record Payment(String bookingId, String provider, String status) { }
    record ApiError(int status, String errorCode, String message) {
        @Override public String toString() { return "HTTP " + status + " {errorCode=" + errorCode + ", message=" + message + "}"; }
    }
    static final Map<String, Booking> bookingRepository = new LinkedHashMap<>();
    static final List<Payment> payments = new ArrayList<>();       // bảng payments (thuộc PaymentService, Booking đọc bằng JDBC)
    static final Set<String> seatClaims = new TreeSet<>();          // "bookingId:seat"
    static void releaseByBookingId(String bookingId) { seatClaims.removeIf(c -> c.startsWith(bookingId + ":")); }

    // TODO 1 : hasUnsettledPayment(bookingId)
    // true nếu có payment của đơn này với provider "VNPAY" và status thuộc {PENDING, SUCCESS, REFUND_PENDING}
    // (giao dịch VNPay chưa đối soát xong thì KHÔNG được nhả ghế)
    static boolean hasUnsettledPayment(String bookingId) { return false; }

    // TODO 2a : BookingServiceImpl.cancelBooking(bookingId, userId) – kiểm theo ĐÚNG thứ tự:
    // - không có đơn            -> BAD_REQUEST "Không tìm thấy đơn đặt vé: " + bookingId
    // - không phải chủ đơn       -> UNAUTHORIZED "Bạn không có quyền hủy đơn vé này!"
    // - không phải PAYMENT_PENDING -> BAD_REQUEST "Chỉ có thể hủy đơn vé đang chờ thanh toán!"
    // - còn giao dịch VNPay chưa đối soát -> INVALID_OPERATION "Giao dịch VNPay còn chờ đối soát; không thể hủy vé"
    // - hợp lệ: releaseByBookingId(bookingId), status = CANCELLED, trả booking
    static Booking cancelBooking(String bookingId, String userId) { return null; }

    // TODO 2b : getPendingBooking(userId, showtimeId) – GET /bookings/my-pending
    // đơn PAYMENT_PENDING MỚI NHẤT (createdAt lớn nhất) của CHÍNH userId tại showtimeId; không có -> null (HTTP 200, data null)
    static Booking getPendingBooking(String userId, String showtimeId) { return null; }

    // TODO 3 : toResponse – BusinessException -> errorCode.status, errorCode.name(), message; còn lại -> 500 "INTERNAL_ERROR" "Lỗi hệ thống"
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r + " | seatClaims=" + seatClaims); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t) + " | seatClaims=" + seatClaims); }
    }
    public static void main(String[] args) {
        bookingRepository.put("BK1", new Booking("BK1", "user_k", "ST1", 100, BookingStatus.PAYMENT_PENDING));
        bookingRepository.put("BK2", new Booking("BK2", "user_k", "ST1", 200, BookingStatus.PAYMENT_PENDING));
        bookingRepository.put("BK3", new Booking("BK3", "user_h", "ST1", 150, BookingStatus.CONFIRMED));
        bookingRepository.put("BK4", new Booking("BK4", "user_v", "ST2", 300, BookingStatus.PAYMENT_PENDING));
        seatClaims.addAll(List.of("BK1:A1", "BK2:A2", "BK3:B1", "BK4:C1"));
        payments.add(new Payment("BK4", "VNPAY", "PENDING"));
        payments.add(new Payment("BK2", "VNPAY", "FAILED"));
        show("1 user_k xem đơn chờ ở ST1", () -> getPendingBooking("user_k", "ST1"));
        show("2 user_h xem đơn chờ ở ST1", () -> getPendingBooking("user_h", "ST1"));
        show("3 user_h hủy BK1 của user_k", () -> cancelBooking("BK1", "user_h"));
        show("4 user_h hủy BK3 đã CONFIRMED", () -> cancelBooking("BK3", "user_h"));
        show("5 user_v hủy BK4 (VNPay PENDING)", () -> cancelBooking("BK4", "user_v"));
        show("6 user_k hủy BK2 (VNPay FAILED)", () -> cancelBooking("BK2", "user_k"));
        show("7 user_k xem đơn chờ ở ST1 sau khi hủy", () -> getPendingBooking("user_k", "ST1"));
        show("8 user_k hủy lại BK2", () -> cancelBooking("BK2", "user_k"));
        show("9 hủy BK404", () -> cancelBooking("BK404", "user_k"));
        show("10 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("jdbc: SELECT ... FROM payments"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 user_k xem đơn chờ ở ST1 -> HTTP 200 Booking[id=BK2, status=PAYMENT_PENDING] | seatClaims=[BK1:A1, BK2:A2, BK3:B1, BK4:C1]
2 user_h xem đơn chờ ở ST1 -> HTTP 200 null | seatClaims=[BK1:A1, BK2:A2, BK3:B1, BK4:C1]
3 user_h hủy BK1 của user_k -> HTTP 403 {errorCode=UNAUTHORIZED, message=Bạn không có quyền hủy đơn vé này!} | seatClaims=[BK1:A1, BK2:A2, BK3:B1, BK4:C1]
4 user_h hủy BK3 đã CONFIRMED -> HTTP 400 {errorCode=BAD_REQUEST, message=Chỉ có thể hủy đơn vé đang chờ thanh toán!} | seatClaims=[BK1:A1, BK2:A2, BK3:B1, BK4:C1]
5 user_v hủy BK4 (VNPay PENDING) -> HTTP 400 {errorCode=INVALID_OPERATION, message=Giao dịch VNPay còn chờ đối soát; không thể hủy vé} | seatClaims=[BK1:A1, BK2:A2, BK3:B1, BK4:C1]
6 user_k hủy BK2 (VNPay FAILED) -> HTTP 200 Booking[id=BK2, status=CANCELLED] | seatClaims=[BK1:A1, BK3:B1, BK4:C1]
7 user_k xem đơn chờ ở ST1 sau khi hủy -> HTTP 200 Booking[id=BK1, status=PAYMENT_PENDING] | seatClaims=[BK1:A1, BK3:B1, BK4:C1]
8 user_k hủy lại BK2 -> HTTP 400 {errorCode=BAD_REQUEST, message=Chỉ có thể hủy đơn vé đang chờ thanh toán!} | seatClaims=[BK1:A1, BK3:B1, BK4:C1]
9 hủy BK404 -> HTTP 400 {errorCode=BAD_REQUEST, message=Không tìm thấy đơn đặt vé: BK404} | seatClaims=[BK1:A1, BK3:B1, BK4:C1]
10 lỗi bất ngờ (NullPointerException) -> HTTP 500 {errorCode=INTERNAL_ERROR, message=Lỗi hệ thống} | seatClaims=[BK1:A1, BK3:B1, BK4:C1]
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** Saga – các bước bù trừ khi hủy đơn phải lũy đẳng, và bước gọi sang service khác thất bại thì **không được nuốt lỗi**.

Báo cáo (Mục 5.4) ghi:
- `rollbackBooking` *"xóa SeatClaim, chuyển CANCELLED, nhả khóa Redis, trả voucher qua gRPC"*.
- Còn payment VNPay chưa đối soát thì *"giữ claim ghế và dừng bù trừ"*.
- Báo cáo tự nêu giới hạn: *"client trả voucher giữ ngoại lệ ở mức log … booking có thể đã hủy trong khi voucher chưa trả"*, và *"chưa có bộ máy Saga lưu tiến độ và lịch thử lại bền vững"*.

Hãy viết hai hàm để khắc phục giới hạn đó:
- `runCompensation`: chạy một bước bù trừ; nếu lỗi thì **lưu** bước đó vào `pending` để job thử lại (`retryPending`, viết sẵn).
- `rollbackBooking`: gọi lặp thì trả `SKIP`; còn VNPay chưa đối soát thì trả `HOLD`; giao dịch cục bộ trước, rồi mới tới các bước bù trừ (nhả khóa Redis, trả voucher).

Lưu ý: đây là mô phỏng bằng lớp giả, không gọi gRPC thật.

```java
import java.util.*;

public class SagaRollbackExam {
    // ----- giả lập Booking DB, Redis khóa ghế và MarketingService qua gRPC (đã viết sẵn) -----
    enum BookingStatus { PAYMENT_PENDING, CONFIRMED, CANCELLED }
    static class Booking {
        final String id, userId, promotionId; final List<String> seats; BookingStatus status;
        Booking(String id, String userId, String promotionId, List<String> seats) { this.id = id; this.userId = userId; this.promotionId = promotionId; this.seats = seats; status = BookingStatus.PAYMENT_PENDING; }
    }
    static class StatusRuntimeException extends RuntimeException { StatusRuntimeException(String m) { super(m); } } // lỗi gRPC
    // MarketingService.releasePromotion – giống voucher_release.lua: chỉ trả khi user còn giữ lượt (lũy đẳng)
    static class FakeMarketing {
        boolean down; int slots = 4; final Map<String, Integer> held = new HashMap<>();
        void releasePromotion(String promotionId, String userId) {
            if (down) throw new StatusRuntimeException("UNAVAILABLE: io exception");
            String k = promotionId + ":" + userId;
            if (held.getOrDefault(k, 0) > 0) { held.merge(k, -1, Integer::sum); slots++; }
        }
    }
    static final Map<String, Booking> bookings = new HashMap<>();
    static final Set<String> seatClaims = new TreeSet<>();   // bảng booking_seat_claims
    static final Set<String> redisLocks = new TreeSet<>();   // khóa ghế Redis
    static final Set<String> unsettled = new HashSet<>();    // bookingId còn payment VNPay chưa đối soát
    static final FakeMarketing marketing = new FakeMarketing();

    // bảng compensation_tasks: bước bù trừ thất bại được LƯU lại để thử lại (không nuốt lỗi)
    static class Task { final String name; final Runnable action; int attempts; Task(String n, Runnable a) { name = n; action = a; } public String toString() { return name + "(lần " + attempts + ")"; } }
    static final List<Task> pending = new ArrayList<>();

    // TODO (Phần B) 1 : runCompensation(name, action)
    // - chạy action; thành công thì thôi
    // - ném RuntimeException -> KHÔNG nuốt lỗi: tạo Task(name, action), attempts = 1, thêm vào pending
    static void runCompensation(String name, Runnable action) { }

    // TODO (Phần B) 2 : rollbackBooking(bookingId) – bước bù trừ của Saga (PaymentFailedEvent hoặc hết hạn thanh toán)
    // - đơn không còn PAYMENT_PENDING -> trả "SKIP" (đã bù trừ rồi; hàm có thể bị gọi lặp)
    // - unsettled chứa bookingId -> trả "HOLD" (giữ claim ghế, KHÔNG làm gì thêm)
    // - giao dịch cục bộ: xóa mọi seatClaims của đơn ("bookingId:seat"), status = CANCELLED
    // - sau đó các bước bù trừ, mỗi bước qua runCompensation:
    //     "releaseSeats:" + id   -> xóa redisLocks "seat" của đơn
    //     "releaseVoucher:" + id -> marketing.releasePromotion(promotionId, userId)  (chỉ khi promotionId != null)
    // - trả "CANCELLED"
    static String rollbackBooking(String bookingId) { return null; }

    // job định kỳ thử lại các bước bù trừ còn treo (đã viết sẵn)
    static String retryPending() {
        int done = 0;
        for (Iterator<Task> it = pending.iterator(); it.hasNext(); ) {
            Task t = it.next();
            try { t.action.run(); it.remove(); done++; } catch (RuntimeException e) { t.attempts++; }
        }
        return "retry xong " + done + " bước";
    }

    static void show(String label, String result) {
        System.out.println(label + " -> " + result + " | claims=" + seatClaims + ", redis=" + redisLocks + ", slots(P1)=" + marketing.slots + ", pending=" + pending);
    }
    public static void main(String[] args) {
        bookings.put("BK1", new Booking("BK1", "user_k", "P1", List.of("A1", "A2")));
        bookings.put("BK2", new Booking("BK2", "user_h", null, List.of("B1")));
        bookings.put("BK3", new Booking("BK3", "user_v", "P1", List.of("C1")));
        seatClaims.addAll(List.of("BK1:A1", "BK1:A2", "BK2:B1", "BK3:C1"));
        redisLocks.addAll(List.of("A1", "A2", "B1", "C1"));
        marketing.held.put("P1:user_k", 1); marketing.held.put("P1:user_v", 1);
        unsettled.add("BK2");
        show("1 BK1 hết hạn thanh toán", rollbackBooking("BK1"));
        show("2 PaymentFailed BK1 tới sau (gọi lặp)", rollbackBooking("BK1"));
        show("3 BK2 còn VNPay chưa đối soát", rollbackBooking("BK2"));
        marketing.down = true;
        show("4 BK3 hết hạn, Marketing sập", rollbackBooking("BK3"));
        show("5 job thử lại, Marketing vẫn sập", retryPending());
        marketing.down = false;
        show("6 Marketing sống lại, job thử lại", retryPending());
        show("7 job chạy thêm lần nữa", retryPending());
    }
}
```

**Kết quả cần thấy:** 7 dòng.
- BK1 hủy xong: lượt voucher P1 từ 4 → 5.
- Gọi lặp → `SKIP`, lượt không tăng thêm.
- BK2 → `HOLD`, claim B1 còn nguyên.
- Marketing sập: đơn vẫn hủy, bước `releaseVoucher:BK3` nằm trong `pending`.
- Thử lại khi Marketing vẫn sập → số lần tăng.
- Marketing sống lại → trả lượt (6) và `pending` rỗng.
- Chạy thêm không thay đổi gì.

```text
1 BK1 hết hạn thanh toán -> CANCELLED | claims=[BK2:B1, BK3:C1], redis=[B1, C1], slots(P1)=5, pending=[]
2 PaymentFailed BK1 tới sau (gọi lặp) -> SKIP | claims=[BK2:B1, BK3:C1], redis=[B1, C1], slots(P1)=5, pending=[]
3 BK2 còn VNPay chưa đối soát -> HOLD | claims=[BK2:B1, BK3:C1], redis=[B1, C1], slots(P1)=5, pending=[]
4 BK3 hết hạn, Marketing sập -> CANCELLED | claims=[BK2:B1], redis=[B1], slots(P1)=5, pending=[releaseVoucher:BK3(lần 1)]
5 job thử lại, Marketing vẫn sập -> retry xong 0 bước | claims=[BK2:B1], redis=[B1], slots(P1)=5, pending=[releaseVoucher:BK3(lần 2)]
6 Marketing sống lại, job thử lại -> retry xong 1 bước | claims=[BK2:B1], redis=[B1], slots(P1)=6, pending=[]
7 job chạy thêm lần nữa -> retry xong 0 bước | claims=[BK2:B1], redis=[B1], slots(P1)=6, pending=[]
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
