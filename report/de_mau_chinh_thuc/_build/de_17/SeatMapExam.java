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
    // @STUB return null;
    static SeatStatus statusOf(SeatInfo seat, Set<String> booked, String lockOwner, String userId) {
        if (!seat.isActive()) return SeatStatus.MAINTENANCE;
        if (booked.contains(seat.seatId())) return SeatStatus.BOOKED;
        if (lockOwner != null) return lockOwner.equals(userId) ? SeatStatus.HELD_BY_ME : SeatStatus.HELD;
        return SeatStatus.AVAILABLE;
    }

    // TODO 2 : getSeatMap(showtimeId, userId) – API đề xuất GET /bookings/seat-map/{showtimeId}
    // - showtimeId null/rỗng -> BAD_REQUEST "Thiếu mã suất chiếu"
    // - catalogSeats không có showtimeId -> NOT_EXISTED "Không tìm thấy suất chiếu: " + showtimeId
    // - với mỗi ghế: lockOwner = redisLocks.get("showtime:lock:" + showtimeId + ":" + seatId); booked = bookedSeats (không có -> rỗng)
    // - sắp theo HÀNG (chữ cái đầu) rồi SỐ GHẾ theo GIÁ TRỊ SỐ (A2 trước A10), trả List<SeatView>
    // @STUB return null;
    static List<SeatView> getSeatMap(String showtimeId, String userId) {
        if (showtimeId == null || showtimeId.isBlank()) throw new BusinessException(ErrorCode.BAD_REQUEST, "Thiếu mã suất chiếu");
        List<SeatInfo> seats = catalogSeats.get(showtimeId);
        if (seats == null) throw new BusinessException(ErrorCode.NOT_EXISTED, "Không tìm thấy suất chiếu: " + showtimeId);
        Set<String> booked = bookedSeats.getOrDefault(showtimeId, Set.of());
        return seats.stream()
                .sorted(Comparator.comparing((SeatInfo s) -> s.label().substring(0, 1)).thenComparingInt(s -> Integer.parseInt(s.label().substring(1))))
                .map(s -> new SeatView(s.label(), statusOf(s, booked, redisLocks.get("showtime:lock:" + showtimeId + ":" + s.seatId()), userId)))
                .toList();
    }

    // TODO 3 : toResponse – BusinessException -> errorCode.status, errorCode.name(), message; còn lại -> 500 "INTERNAL_ERROR" "Lỗi hệ thống"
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
