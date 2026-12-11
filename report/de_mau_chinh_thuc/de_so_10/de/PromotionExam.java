import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

public class PromotionExam {
    // ----- giả lập các lớp của MarketingService / CommonDTO (đã viết sẵn) -----
    enum DiscountType { PERCENT, FIXED }
    enum ErrorCode {
        BAD_REQUEST(400), NOT_EXISTED(404), DUPLICATE(409);
        final int status; ErrorCode(int s) { status = s; }
    }
    static class BusinessException extends RuntimeException {
        final ErrorCode errorCode;
        BusinessException(ErrorCode c, String m) { super(m); errorCode = c; }
    }
    static class ValidationException extends RuntimeException { // thay cho MethodArgumentNotValidException
        final List<String> errors;
        ValidationException(List<String> errors) { super("validation"); this.errors = errors; }
    }
    record PromotionCreateRequest(String code, String name, DiscountType discountType, BigDecimal discountValue,
                                  BigDecimal maxDiscountAmount, BigDecimal minOrderValue, Instant validFrom, Instant validTo) { }
    record Promotion(String code, String name, DiscountType type, BigDecimal value, BigDecimal maxDiscount, BigDecimal minOrder, boolean active) { }
    record Quote(BigDecimal discount, BigDecimal finalAmount) { }
    record ApiError(int status, String errorCode, String message) {
        @Override public String toString() { return "HTTP " + status + " {errorCode=" + errorCode + ", message=" + message + "}"; }
    }
    // fake PromotionRepository
    static final Map<String, Promotion> promotionRepository = new LinkedHashMap<>();
    static boolean existsByCode(String code) { return promotionRepository.containsKey(code); }
    static Optional<Promotion> findByCode(String code) { return Optional.ofNullable(promotionRepository.get(code)); }
    static Promotion saveAndFlush(Promotion p) { promotionRepository.put(p.code(), p); return p; }

    // TODO 1 : Bean Validation của PromotionCreateRequest (@Pattern, @NotBlank, @Positive, 2 x @AssertTrue)
    // Kiểm ĐỦ cả 5 luật, gom lỗi vào List theo ĐÚNG thứ tự dưới đây; có lỗi -> throw new ValidationException(list)
    // 1. code null hoặc không khớp regex [A-Za-z0-9_-]{1,50} -> "code: Code must contain 1-50 letters, digits, underscores or hyphens"
    // 2. name null/toàn khoảng trắng                     -> "name: must not be blank"
    // 3. discountValue null hoặc <= 0                    -> "discountValue: must be greater than 0"
    // 4. discountType PERCENT và discountValue > 100     -> "Percentage must not exceed 100"
    // 5. validFrom, validTo đều khác null và validFrom KHÔNG trước validTo -> "validFrom must be before validTo"
    static void validate(PromotionCreateRequest r) { }

    // TODO 2a : PromotionServiceImpl.createPromotion(r)
    // - validate(r); code = r.code().toUpperCase(Locale.ROOT); existsByCode(code) -> BusinessException(DUPLICATE, "Promotion code already exists")
    // - minOrderValue null -> 0; name trim; active = true; trả saveAndFlush(new Promotion(...))
    // TODO 2b : computeDiscount(code, orderAmount) – như PromotionGrpcServiceImpl
    // - không có mã hoặc active=false -> BusinessException(NOT_EXISTED, "Mã khuyến mãi không tồn tại hoặc đã ngừng áp dụng")
    // - orderAmount < minOrder -> BusinessException(BAD_REQUEST, "Mã chỉ áp dụng cho đơn từ " + minOrder + " trở lên")
    // - PERCENT: orderAmount * value / 100, làm tròn 0 chữ số HALF_UP; vượt maxDiscount (nếu có) thì lấy maxDiscount
    // - FIXED: discount = value; mọi loại: discount vượt orderAmount thì lấy orderAmount
    // - trả new Quote(discount, orderAmount - discount)
    static Promotion createPromotion(PromotionCreateRequest r) { return null; }
    static Quote computeDiscount(String code, BigDecimal orderAmount) { return null; }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    // ValidationException -> 400, "BAD_REQUEST", "Validation failed: " + các lỗi nối bằng ", "
    // BusinessException   -> errorCode.status, errorCode.name(), message của ngoại lệ
    // còn lại             -> 500, "INTERNAL_ERROR", "Lỗi hệ thống" (KHÔNG trả message gốc)
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, int okStatus, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP " + okStatus + " " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    static BigDecimal bd(String s) { return new BigDecimal(s); }
    public static void main(String[] args) {
        Instant from = Instant.parse("2026-11-01T00:00:00Z"), to = Instant.parse("2026-12-31T23:59:59Z");
        saveAndFlush(new Promotion("WELCOME10", "Chào bạn mới", DiscountType.PERCENT, bd("10"), bd("30000"), bd("0"), true));
        saveAndFlush(new Promotion("FIX50K", "Giảm 50K", DiscountType.FIXED, bd("50000"), null, bd("100000"), true));
        saveAndFlush(new Promotion("OLD20", "Hết đợt", DiscountType.PERCENT, bd("20"), null, bd("0"), false));

        show("1 tạo 'summer_26'", 201, () -> createPromotion(new PromotionCreateRequest("summer_26", "  Hè rực rỡ  ", DiscountType.PERCENT, bd("15"), bd("40000"), null, from, to)));
        show("2 tạo 'welcome10' (trùng)", 201, () -> createPromotion(new PromotionCreateRequest("welcome10", "Trùng", DiscountType.PERCENT, bd("5"), null, null, from, to)));
        show("3 tạo dữ liệu sai", 201, () -> createPromotion(new PromotionCreateRequest("SALE 50%", " ", DiscountType.PERCENT, bd("150"), null, null, to, from)));
        show("4 tạo 'FIX150' giảm cố định 150", 201, () -> createPromotion(new PromotionCreateRequest("FIX150", "Giảm 150đ", DiscountType.FIXED, bd("150"), null, null, from, to)));
        show("5 WELCOME10 đơn 200000", 200, () -> computeDiscount("WELCOME10", bd("200000")));
        show("6 WELCOME10 đơn 450000", 200, () -> computeDiscount("WELCOME10", bd("450000")));
        show("7 WELCOME10 đơn 123455", 200, () -> computeDiscount("WELCOME10", bd("123455")));
        show("8 FIX50K đơn 80000", 200, () -> computeDiscount("FIX50K", bd("80000")));
        show("9 FIX150 đơn 100", 200, () -> computeDiscount("FIX150", bd("100")));
        show("10 OLD20 (đã ngừng)", 200, () -> computeDiscount("OLD20", bd("200000")));
        show("11 lỗi bất ngờ (NullPointerException)", 200, () -> { throw new NullPointerException("redis://10.0.0.9:6379 voucher:WELCOME10"); });
    }
}
