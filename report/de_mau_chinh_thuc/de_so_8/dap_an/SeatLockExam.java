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
    static SeatLock lock(String userId, String showtimeId, List<String> seatIds) {
        if (userId == null || userId.isBlank() || userId.startsWith("guest")) throw new UnauthenticatedException();
        if (seatIds == null || seatIds.isEmpty()) throw new IllegalArgumentException("Danh sách ghế trống");
        List<String> seats = seatIds.stream().distinct().toList();
        if (seats.size() > MAX_SEATS) throw new IllegalArgumentException("Quá 8 ghế");
        for (String s : seats) {
            String holder = REDIS.get(key(showtimeId, s));
            if (holder != null && !holder.equals(userId)) throw new SeatConflictException();
        }
        for (String s : seats) REDIS.put(key(showtimeId, s), userId);
        return new SeatLock(userId, showtimeId, seats);
    }

    // TODO 2 : SeatLockOwnership.release + seat_release.lua
    static List<String> release(String userId, String showtimeId, List<String> seatIds) {
        List<String> released = new ArrayList<>();
        for (String s : seatIds.stream().distinct().toList()) {
            if (userId.equals(REDIS.get(key(showtimeId, s)))) {
                REDIS.remove(key(showtimeId, s));
                released.add(s);
            }
        }
        return released;
    }

    // TODO 3 : GlobalExceptionHandler.toResponse
    static ApiError toResponse(Throwable t) {
        if (t instanceof UnauthenticatedException) return new ApiError(401, "UNAUTHENTICATED", "Vui lòng đăng nhập trước khi giữ ghế");
        if (t instanceof IllegalArgumentException) return new ApiError(400, "BAD_REQUEST", "Dữ liệu không hợp lệ");
        if (t instanceof SeatConflictException) return new ApiError(409, "DUPLICATE", "Ghế đã có người khác giữ chỗ");
        return new ApiError(500, "INTERNAL_ERROR", "Lỗi hệ thống");
    }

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
