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
    // @STUB
    static void runCompensation(String name, Runnable action) {
        try { action.run(); }
        catch (RuntimeException e) { Task t = new Task(name, action); t.attempts = 1; pending.add(t); }
    }

    // TODO (Phần B) 2 : rollbackBooking(bookingId) – bước bù trừ của Saga (PaymentFailedEvent hoặc hết hạn thanh toán)
    // - đơn không còn PAYMENT_PENDING -> trả "SKIP" (đã bù trừ rồi; hàm có thể bị gọi lặp)
    // - unsettled chứa bookingId -> trả "HOLD" (giữ claim ghế, KHÔNG làm gì thêm)
    // - giao dịch cục bộ: xóa mọi seatClaims của đơn ("bookingId:seat"), status = CANCELLED
    // - sau đó các bước bù trừ, mỗi bước qua runCompensation:
    //     "releaseSeats:" + id   -> xóa redisLocks "seat" của đơn
    //     "releaseVoucher:" + id -> marketing.releasePromotion(promotionId, userId)  (chỉ khi promotionId != null)
    // - trả "CANCELLED"
    // @STUB return null;
    static String rollbackBooking(String bookingId) {
        Booking b = bookings.get(bookingId);
        if (b.status != BookingStatus.PAYMENT_PENDING) return "SKIP";
        if (unsettled.contains(bookingId)) return "HOLD";
        seatClaims.removeIf(c -> c.startsWith(bookingId + ":"));
        b.status = BookingStatus.CANCELLED;
        runCompensation("releaseSeats:" + bookingId, () -> b.seats.forEach(redisLocks::remove));
        if (b.promotionId != null) runCompensation("releaseVoucher:" + bookingId, () -> marketing.releasePromotion(b.promotionId, b.userId));
        return "CANCELLED";
    }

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
