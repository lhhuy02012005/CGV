import java.sql.SQLException;
import java.util.*;

public class SeatClaimExam {
    // ----- giả lập các lớp của BookingService (đã viết sẵn) -----
    static class SeatConflictException extends RuntimeException { SeatConflictException(String m, Throwable cause) { super(m, cause); } }
    static class DataIntegrityViolationException extends RuntimeException { DataIntegrityViolationException(String m, Throwable cause) { super(m, cause); } } // Spring
    static class ConstraintViolationException extends RuntimeException { ConstraintViolationException(String m, Throwable cause) { super(m, cause); } } // Hibernate bọc SQLException
    record SeatClaim(String showtimeId, String seatId, String bookingId) { }

    interface SeatClaimRepository {
        SeatClaim saveAndFlush(SeatClaim c); // ném DataIntegrityViolationException khi vi phạm UNIQUE/FK
        void delete(SeatClaim c);
    }
    // fake bảng seat_claim với CONSTRAINT uk_booking_seat_claim_showtime_seat UNIQUE(showtime_id, seat_id) (V3)
    static class FakeSeatClaimRepo implements SeatClaimRepository {
        final Map<String, SeatClaim> rows = new LinkedHashMap<>();
        String forcedSqlState; // dựng lỗi ràng buộc khác, ví dụ 23503
        public SeatClaim saveAndFlush(SeatClaim c) {
            String k = c.showtimeId() + ":" + c.seatId();
            String state = forcedSqlState != null ? forcedSqlState : (rows.containsKey(k) ? "23505" : null);
            if (state != null) throw new DataIntegrityViolationException("could not execute statement",
                    new ConstraintViolationException("constraint violation", new SQLException("violates constraint", state)));
            rows.put(k, c);
            return c;
        }
        public void delete(SeatClaim c) { rows.remove(c.showtimeId() + ":" + c.seatId()); }
        boolean has(String showtimeId, String seatId) { return rows.containsKey(showtimeId + ":" + seatId); }
    }
    static final Map<String, String> REDIS = new HashMap<>(); // seatId -> owner (suất st01, bỏ qua TTL)

    // TODO (Phần B): claimSeats
    static List<SeatClaim> claimSeats(SeatClaimRepository repo, String bookingId, String showtimeId, List<String> seatIds) {
        List<SeatClaim> saved = new ArrayList<>();
        try {
            for (String s : seatIds) saved.add(repo.saveAndFlush(new SeatClaim(showtimeId, s, bookingId)));
            return saved;
        } catch (DataIntegrityViolationException e) {
            saved.forEach(repo::delete); // mô phỏng rollback của @Transactional
            for (Throwable c = e; c != null; c = c.getCause()) {
                if (c instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                    throw new SeatConflictException("Ghế đã thuộc đơn khác", e);
                }
            }
            throw e;
        }
    }

    // BookingService.createBooking (đã viết sẵn, giống báo cáo): khóa Redis chỉ là cổng vào, SeatClaim quyết định
    static String createBooking(SeatClaimRepository repo, String userId, String showtimeId, List<String> seatIds) {
        for (String s : seatIds) if (!userId.equals(REDIS.get(s))) throw new IllegalStateException("Chưa giữ ghế " + s);
        String bookingId = "BK-" + userId;
        claimSeats(repo, bookingId, showtimeId, seatIds);
        return bookingId + " " + seatIds;
    }

    static void show(String label, SeatClaimRepository repo, String userId, List<String> seats) {
        try { System.out.println(label + " -> tạo đơn: " + createBooking(repo, userId, "st01", seats)); }
        catch (RuntimeException e) { System.out.println(label + " -> " + e.getClass().getSimpleName() + (e.getCause() != null ? " (có nguyên nhân gốc)" : "")); }
    }
    public static void main(String[] args) {
        FakeSeatClaimRepo repo = new FakeSeatClaimRepo();
        REDIS.put("S1", "user_a"); REDIS.put("S2", "user_a");
        show("1 user_a tạo đơn S1,S2 khi đang giữ ghế", repo, "user_a", List.of("S1", "S2"));
        REDIS.clear();                                        // khóa Redis 240s hết hạn, đơn A vẫn PAYMENT_PENDING
        REDIS.put("S1", "user_b"); REDIS.put("S3", "user_b"); // B giữ được S1 trên Redis
        show("2 TTL hết, user_b giữ lại S1 rồi tạo đơn S1", repo, "user_b", List.of("S1"));
        show("3 user_b tạo đơn S3,S1 (S3 còn trống)", repo, "user_b", List.of("S3", "S1"));
        System.out.println("4 S3 không bị ghi dở sau bước 3: " + !repo.has("st01", "S3"));
        FakeSeatClaimRepo fk = new FakeSeatClaimRepo(); fk.forcedSqlState = "23503";
        show("5 lỗi khóa ngoại (23503)", fk, "user_b", List.of("S3"));
    }
}
