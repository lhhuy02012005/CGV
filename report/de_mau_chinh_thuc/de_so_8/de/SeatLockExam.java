import java.util.*;

public class SeatLockExam {
    static class UnauthenticatedException extends RuntimeException { }
    static class SeatConflictException extends RuntimeException { }
    record SeatLock(String owner, String showtimeId, List<String> seatIds) { }
    record ApiError(int status, String errorCode, String errorMessage) {
        @Override public String toString() { return "HTTP " + status + " {errorCode=" + errorCode + ", errorMessage=" + errorMessage + "}"; }
    }
    static final int MAX_SEATS = 8;
    // Giả lập Redis (bỏ qua TTL): key "showtime:lock:<showtimeId>:<seatId>" -> owner
    static final Map<String, String> REDIS = new HashMap<>();
    static String key(String showtimeId, String seatId) { return "showtime:lock:" + showtimeId + ":" + seatId; }

    // TODO 1 : SeatLockService.lockSeats + seat_lock.lua
    // - userId null/rỗng hoặc bắt đầu bằng "guest" -> UnauthenticatedException
    // - seatIds null/rỗng, hoặc sau khi bỏ trùng còn > MAX_SEATS (8) ghế -> IllegalArgumentException
    // - nếu MỘT ghế bất kỳ đang do người KHÁC giữ -> SeatConflictException và KHÔNG ghi ghế nào (all-or-nothing)
    // - hợp lệ: ghi owner cho mọi ghế, trả new SeatLock(userId, showtimeId, danh sách ghế đã bỏ trùng)
    static SeatLock lock(String userId, String showtimeId, List<String> seatIds) { return null; }

    // TODO 2 : SeatLockOwnership.release + seat_release.lua
    // - chỉ xóa key mà owner hiện tại == userId (so sánh rồi xóa); ghế của người khác giữ nguyên
    // - trả danh sách seatId thực sự đã nhả (có thể rỗng) - KHÔNG ném lỗi khi nhả ghế người khác
    static List<String> release(String userId, String showtimeId, List<String> seatIds) { return null; }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable): KHÔNG lộ chi tiết lỗi cho client
    // UnauthenticatedException  -> 401, "UNAUTHENTICATED", "Vui lòng đăng nhập trước khi giữ ghế"
    // IllegalArgumentException  -> 400, "BAD_REQUEST",     "Dữ liệu không hợp lệ"
    // SeatConflictException     -> 409, "DUPLICATE",       "Ghế đã có người khác giữ chỗ"
    // còn lại                   -> 500, "INTERNAL_ERROR",  "Lỗi hệ thống"
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        String st = "st01";
        show("1 user_a giữ S1,S2,S1", () -> lock("user_a", st, List.of("S1", "S2", "S1")));
        show("2 user_b giữ S3,S2 (S2 của A)", () -> lock("user_b", st, List.of("S3", "S2")));
        show("3 chủ của S3 sau bước 2", () -> "owner(S3)=" + REDIS.get(key(st, "S3")));
        show("4 user_b nhả S1 của A", () -> "released=" + release("user_b", st, List.of("S1")) + ", owner(S1)=" + REDIS.get(key(st, "S1")));
        show("5 guest_123 giữ S5", () -> lock("guest_123", st, List.of("S5")));
        show("6 user_c giữ 9 ghế", () -> lock("user_c", st, List.of("C1", "C2", "C3", "C4", "C5", "C6", "C7", "C8", "C9")));
        show("7 user_a nhả S1,S2", () -> "released=" + release("user_a", st, List.of("S1", "S2")) + ", owner(S1)=" + REDIS.get(key(st, "S1")));
        show("8 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("redis://10.0.0.5:6379 timeout"); });
    }
}
