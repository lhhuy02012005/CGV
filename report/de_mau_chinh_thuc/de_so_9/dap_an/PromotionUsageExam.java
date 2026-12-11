import java.sql.SQLException;
import java.util.*;

public class PromotionUsageExam {
    // ----- giả lập các lớp của MarketingService (đã viết sẵn) -----
    static class DataIntegrityViolationException extends RuntimeException { DataIntegrityViolationException(String m, Throwable cause) { super(m, cause); } } // Spring
    static class ConstraintViolationException extends RuntimeException { ConstraintViolationException(String m, Throwable cause) { super(m, cause); } }     // Hibernate bọc SQLException
    record BookingConfirmedEvent(String bookingId, String promotionId, String userId, long discountAmount) { }
    record PromotionUsage(String bookingId, String promotionId, String userId, long discountApplied) { }
    static class Acknowledgment { int count; void acknowledge() { count++; } } // Kafka: chỉ ack thì offset mới được commit

    // fake promotion_usage: cột booking_id UUID NOT NULL UNIQUE (Marketing V1)
    static class FakeUsageRepo {
        final Map<String, PromotionUsage> rows = new LinkedHashMap<>();
        boolean hideNextExists;  // dựng race: consumer khác vừa lưu SAU khi ta kiểm tra exists
        String forcedSqlState;   // dựng lỗi ràng buộc khác, ví dụ 23503
        boolean existsByBookingId(String bookingId) {
            if (hideNextExists) { hideNextExists = false; return false; }
            return rows.containsKey(bookingId);
        }
        PromotionUsage save(PromotionUsage u) {
            String state = forcedSqlState != null ? forcedSqlState : (rows.containsKey(u.bookingId()) ? "23505" : null);
            if (state != null) throw new DataIntegrityViolationException("could not execute statement",
                    new ConstraintViolationException("constraint violation", new SQLException("violates constraint", state)));
            rows.put(u.bookingId(), u);
            return u;
        }
    }
    // fake PromotionRepository.decrementUsageLimit: UPDATE ... SET usage_limit = usage_limit - 1 WHERE id = ? AND usage_limit > 0
    static class FakePromotionRepo {
        final Map<String, Integer> usageLimit = new HashMap<>();
        int decrementUsageLimit(String id) {
            Integer left = usageLimit.get(id);
            if (left == null || left <= 0) return 0;
            usageLimit.put(id, left - 1);
            return 1;
        }
    }

    // TODO (Phần B): onBookingConfirmed
    static String onBookingConfirmed(FakeUsageRepo usages, FakePromotionRepo promotions, BookingConfirmedEvent event, Acknowledgment ack) {
        if (event.promotionId() == null) { ack.acknowledge(); return "SKIP"; }
        if (usages.existsByBookingId(event.bookingId())) { ack.acknowledge(); return "DUPLICATE"; }
        try {
            usages.save(new PromotionUsage(event.bookingId(), event.promotionId(), event.userId(), event.discountAmount()));
        } catch (DataIntegrityViolationException e) {
            for (Throwable c = e; c != null; c = c.getCause()) {
                if (c instanceof SQLException sql && "23505".equals(sql.getSQLState())) { ack.acknowledge(); return "DUPLICATE"; }
            }
            throw e; // không ack -> Kafka giao lại / đưa vào DLT
        }
        promotions.decrementUsageLimit(event.promotionId());
        ack.acknowledge();
        return "APPLIED";
    }

    static void show(String label, FakeUsageRepo usages, FakePromotionRepo promotions, BookingConfirmedEvent e, Acknowledgment ack) {
        String r;
        try { r = onBookingConfirmed(usages, promotions, e, ack); }
        catch (RuntimeException ex) { r = ex.getClass().getSimpleName() + (ex.getCause() != null ? " (có nguyên nhân gốc)" : ""); }
        System.out.println(label + " -> " + r + " | usages=" + usages.rows.size() + ", usageLimit(P1)=" + promotions.usageLimit.get("P1") + ", ack=" + ack.count);
    }
    public static void main(String[] args) {
        FakeUsageRepo usages = new FakeUsageRepo();
        FakePromotionRepo promotions = new FakePromotionRepo();
        promotions.usageLimit.put("P1", 10);
        Acknowledgment ack = new Acknowledgment();
        BookingConfirmedEvent bk1 = new BookingConfirmedEvent("BK1", "P1", "user_k", 20000);
        show("1 BK1 dùng voucher P1, giao lần đầu", usages, promotions, bk1, ack);
        show("2 CDC phát lại đúng sự kiện BK1", usages, promotions, bk1, ack);
        usages.rows.put("BK2", new PromotionUsage("BK2", "P1", "user_h", 20000)); usages.hideNextExists = true;
        show("3 BK2: exists=false nhưng save đụng UNIQUE (23505)", usages, promotions, new BookingConfirmedEvent("BK2", "P1", "user_h", 20000), ack);
        show("4 BK3 không dùng voucher", usages, promotions, new BookingConfirmedEvent("BK3", null, "user_v", 0), ack);
        usages.forcedSqlState = "23503";
        show("5 BK4 lỗi ràng buộc khác (23503)", usages, promotions, new BookingConfirmedEvent("BK4", "P1", "user_k", 20000), ack);
    }
}
