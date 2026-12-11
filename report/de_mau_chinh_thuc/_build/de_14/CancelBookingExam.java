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
    // @STUB return false;
    static boolean hasUnsettledPayment(String bookingId) {
        Set<String> unsettled = Set.of("PENDING", "SUCCESS", "REFUND_PENDING");
        return payments.stream().anyMatch(p -> p.bookingId().equals(bookingId) && "VNPAY".equals(p.provider()) && unsettled.contains(p.status()));
    }

    // TODO 2a : BookingServiceImpl.cancelBooking(bookingId, userId) – kiểm theo ĐÚNG thứ tự:
    // - không có đơn            -> BAD_REQUEST "Không tìm thấy đơn đặt vé: " + bookingId
    // - không phải chủ đơn       -> UNAUTHORIZED "Bạn không có quyền hủy đơn vé này!"
    // - không phải PAYMENT_PENDING -> BAD_REQUEST "Chỉ có thể hủy đơn vé đang chờ thanh toán!"
    // - còn giao dịch VNPay chưa đối soát -> INVALID_OPERATION "Giao dịch VNPay còn chờ đối soát; không thể hủy vé"
    // - hợp lệ: releaseByBookingId(bookingId), status = CANCELLED, trả booking
    // @STUB return null;
    static Booking cancelBooking(String bookingId, String userId) {
        Booking b = bookingRepository.get(bookingId);
        if (b == null) throw new BusinessException(ErrorCode.BAD_REQUEST, "Không tìm thấy đơn đặt vé: " + bookingId);
        if (!b.userId.equals(userId)) throw new BusinessException(ErrorCode.UNAUTHORIZED, "Bạn không có quyền hủy đơn vé này!");
        if (b.status != BookingStatus.PAYMENT_PENDING) throw new BusinessException(ErrorCode.BAD_REQUEST, "Chỉ có thể hủy đơn vé đang chờ thanh toán!");
        if (hasUnsettledPayment(bookingId)) throw new BusinessException(ErrorCode.INVALID_OPERATION, "Giao dịch VNPay còn chờ đối soát; không thể hủy vé");
        releaseByBookingId(bookingId);
        b.status = BookingStatus.CANCELLED;
        return b;
    }

    // TODO 2b : getPendingBooking(userId, showtimeId) – GET /bookings/my-pending
    // đơn PAYMENT_PENDING MỚI NHẤT (createdAt lớn nhất) của CHÍNH userId tại showtimeId; không có -> null (HTTP 200, data null)
    // @STUB return null;
    static Booking getPendingBooking(String userId, String showtimeId) {
        return bookingRepository.values().stream()
                .filter(b -> b.userId.equals(userId) && b.showtimeId.equals(showtimeId) && b.status == BookingStatus.PAYMENT_PENDING)
                .max(Comparator.comparingLong(b -> b.createdAt)).orElse(null);
    }

    // TODO 3 : toResponse – BusinessException -> errorCode.status, errorCode.name(), message; còn lại -> 500 "INTERNAL_ERROR" "Lỗi hệ thống"
    // @STUB return null;
    static ApiError toResponse(Throwable t) {
        if (t instanceof BusinessException b) return new ApiError(b.errorCode.status, b.errorCode.name(), b.getMessage());
        return new ApiError(500, "INTERNAL_ERROR", "Lỗi hệ thống");
    }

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
