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
    // @STUB return null;
    static Booking getBookingById(String bookingId, String userId) {
        Booking b = bookingRepository.get(bookingId);
        if (b == null) throw new BusinessException(ErrorCode.BAD_REQUEST, "Không tìm thấy đơn vé: " + bookingId);
        if (!Objects.equals(b.userId, userId)) throw new BusinessException(ErrorCode.UNAUTHORIZED, "Bạn không có quyền xem đơn vé này!");
        return b;
    }

    // TODO 2 : BookingServiceImpl.confirmBooking(event) – được PaymentEventConsumer gọi khi nhận "payment.completed"
    // - không có đơn -> BAD_REQUEST "Không tìm thấy đơn đặt vé: " + bookingId
    // - đơn đã CONFIRMED hoặc USED -> KHÔNG đổi gì, trả "ALREADY_CONFIRMED" (lũy đẳng)
    // - đơn không phải PAYMENT_PENDING -> INVALID_OPERATION "Đơn vé không còn chờ thanh toán!"
    // - amount null hoặc KHÁC finalAmount (so bằng compareTo, vì 180000 và 180000.00 là cùng số tiền)
    //       -> BAD_REQUEST "Số tiền thanh toán không khớp đơn vé!"
    // - hợp lệ: status = CONFIRMED, qrCodeUrl = "https://api.cgv.vn/api/v1/tickets/qr/" + id; trả "CONFIRMED"
    // @STUB return null;
    static String confirmBooking(PaymentCompletedEvent e) {
        Booking b = bookingRepository.get(e.bookingId());
        if (b == null) throw new BusinessException(ErrorCode.BAD_REQUEST, "Không tìm thấy đơn đặt vé: " + e.bookingId());
        if (b.status == BookingStatus.CONFIRMED || b.status == BookingStatus.USED) return "ALREADY_CONFIRMED";
        if (b.status != BookingStatus.PAYMENT_PENDING) throw new BusinessException(ErrorCode.INVALID_OPERATION, "Đơn vé không còn chờ thanh toán!");
        if (e.amount() == null || e.amount().compareTo(b.finalAmount) != 0) throw new BusinessException(ErrorCode.BAD_REQUEST, "Số tiền thanh toán không khớp đơn vé!");
        b.status = BookingStatus.CONFIRMED;
        b.qrCodeUrl = "https://api.cgv.vn/api/v1/tickets/qr/" + b.id;
        return "CONFIRMED";
    }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    // BusinessException -> errorCode.status, errorCode.name(), message; còn lại -> 500, "INTERNAL_ERROR", "Lỗi hệ thống"
    // @STUB return null;
    static ApiError toResponse(Throwable t) {
        if (t instanceof BusinessException b) return new ApiError(b.errorCode.status, b.errorCode.name(), b.getMessage());
        return new ApiError(500, "INTERNAL_ERROR", "Lỗi hệ thống");
    }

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
