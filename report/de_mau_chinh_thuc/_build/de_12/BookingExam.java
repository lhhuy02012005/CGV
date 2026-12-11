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
    // @STUB return null;
    static List<String> validateRequest(String userId, BookingCreateRequest r) {
        if (r.showtimeId() == null || r.seatIds() == null || r.seatIds().isEmpty() || r.seatIds().stream().anyMatch(Objects::isNull))
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Suất chiếu và danh sách ghế phải hợp lệ!");
        List<String> seats = r.seatIds().stream().distinct().toList();
        if (seats.size() > 8) throw new BusinessException(ErrorCode.BAD_REQUEST, "Mỗi đơn chỉ được đặt tối đa 8 ghế!");
        if (userId == null || userId.isBlank() || userId.startsWith("guest_") || "guest".equalsIgnoreCase(userId))
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "Vui lòng đăng nhập để đặt vé");
        return seats;
    }

    // TODO 2 : createBooking(userId, request, discountAmount) – discountAmount là số tiền Marketing đã duyệt qua gRPC
    // - seats = validateRequest(...)
    // - có ghế nằm trong bookedSeats -> DUPLICATE "Ghế đã có người đặt hoặc đang trong quá trình thanh toán. Vui lòng chọn ghế khác!"
    // - suất không có trong catalog  -> BAD_REQUEST "Không tìm thấy suất chiếu: " + showtimeId
    // - showtimeStatus khác "SCHEDULED" -> BAD_REQUEST "Suất chiếu không còn mở bán!"
    // - từng ghế: không có thông tin -> BAD_REQUEST "Không tìm thấy thông tin ghế: " + seatId
    //             isActive = false    -> BAD_REQUEST "Ghế " + seatLabel + " đang bảo trì, vui lòng chọn ghế khác!"
    //             giá ghế = basePrice + surcharge; cộng vào totalBaseAmount; ghi nhận seatLabel
    // - finalAmount = totalBaseAmount - discountAmount, âm thì lấy 0; trả Booking với status "PAYMENT_PENDING"
    // @STUB return null;
    static Booking createBooking(String userId, BookingCreateRequest r, long discountAmount) {
        List<String> seats = validateRequest(userId, r);
        for (String s : seats) if (bookedSeats.contains(r.showtimeId() + ":" + s))
            throw new BusinessException(ErrorCode.DUPLICATE, "Ghế đã có người đặt hoặc đang trong quá trình thanh toán. Vui lòng chọn ghế khác!");
        ShowtimePricing p = catalog.get(r.showtimeId());
        if (p == null) throw new BusinessException(ErrorCode.BAD_REQUEST, "Không tìm thấy suất chiếu: " + r.showtimeId());
        if (!"SCHEDULED".equals(p.showtimeStatus())) throw new BusinessException(ErrorCode.BAD_REQUEST, "Suất chiếu không còn mở bán!");
        Map<String, SeatPricingInfo> info = new HashMap<>();
        for (SeatPricingInfo i : p.seats()) info.put(i.seatId(), i);
        long total = 0; List<String> labels = new ArrayList<>();
        for (String s : seats) {
            SeatPricingInfo i = info.get(s);
            if (i == null) throw new BusinessException(ErrorCode.BAD_REQUEST, "Không tìm thấy thông tin ghế: " + s);
            if (!i.isActive()) throw new BusinessException(ErrorCode.BAD_REQUEST, "Ghế " + i.seatLabel() + " đang bảo trì, vui lòng chọn ghế khác!");
            total += p.basePrice() + i.surcharge();
            labels.add(i.seatLabel());
        }
        long fin = Math.max(0, total - discountAmount);
        return new Booking(userId, labels, total, discountAmount, fin, "PAYMENT_PENDING");
    }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    // BusinessException -> errorCode.status, errorCode.name(), message của ngoại lệ
    // còn lại           -> 500, "INTERNAL_ERROR", "Lỗi hệ thống" (KHÔNG trả message gốc)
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
