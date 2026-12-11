# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 8 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (JWT/Keycloak), PostgreSQL, Flyway, Redis Lua, Kafka/Debezium – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) \| Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: SeatLockService, SeatLockOwnership, GlobalExceptionHandler được rút gọn thành hàm tĩnh, Redis thay bằng `HashMap`; chạy `javac -encoding UTF-8 SeatLockExam.java && java SeatLockExam` \| CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện lát cắt **giữ ghế** của BookingService theo Chương 4 của báo cáo:
- `lock` kiểm tra đăng nhập, giới hạn số ghế và ghi khóa theo kiểu **tất cả hoặc không có gì** như `seat_lock.lua`.
- `release` chỉ xóa khóa của **chính chủ** như `seat_release.lua`.
- `GlobalExceptionHandler` trả mã HTTP và errorCode thống nhất, **không lộ chi tiết lỗi**.

1. **TODO 1 – lock:**
   - `userId` null/rỗng hoặc bắt đầu bằng `guest` thì ném `UnauthenticatedException`.
   - Danh sách ghế null/rỗng, hoặc còn hơn 8 ghế sau khi bỏ trùng, thì ném `IllegalArgumentException`.
   - Có ghế đang do người khác giữ thì ném `SeatConflictException` và **không ghi ghế nào**.
   - Hợp lệ thì ghi owner cho mọi ghế và trả `SeatLock` với danh sách ghế đã bỏ trùng.
2. **TODO 2 – release:**
   - Chỉ xóa key có owner trùng `userId`.
   - Trả danh sách ghế đã nhả thật sự; danh sách này có thể rỗng.
   - Nhả ghế của người khác **không lỗi và không xóa** khóa đó.
3. **TODO 3 – toResponse:**
   - `UnauthenticatedException` → 401 `UNAUTHENTICATED`.
   - `IllegalArgumentException` → 400 `BAD_REQUEST` "Dữ liệu không hợp lệ".
   - `SeatConflictException` → 409 `DUPLICATE`.
   - Còn lại → 500 `INTERNAL_ERROR` "Lỗi hệ thống", không trả thông điệp của ngoại lệ gốc.
4. Chạy chương trình và đối chiếu 8 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Khung mã tự chứa gồm: `SeatLock`, `ApiError`, Redis giả lập và harness 8 kịch bản. **Chỉ viết ba hàm TODO.**

```java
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
```

## 3. Kết quả mong đợi (Output)

Mỗi dòng in kết quả của một kịch bản: thành công (HTTP 200 + dữ liệu) hoặc ApiError (HTTP, errorCode, errorMessage).

```text
1 user_a giữ S1,S2,S1 -> HTTP 200 SeatLock[owner=user_a, showtimeId=st01, seatIds=[S1, S2]]
2 user_b giữ S3,S2 (S2 của A) -> HTTP 409 {errorCode=DUPLICATE, errorMessage=Ghế đã có người khác giữ chỗ}
3 chủ của S3 sau bước 2 -> HTTP 200 owner(S3)=null
4 user_b nhả S1 của A -> HTTP 200 released=[], owner(S1)=user_a
5 guest_123 giữ S5 -> HTTP 401 {errorCode=UNAUTHENTICATED, errorMessage=Vui lòng đăng nhập trước khi giữ ghế}
6 user_c giữ 9 ghế -> HTTP 400 {errorCode=BAD_REQUEST, errorMessage=Dữ liệu không hợp lệ}
7 user_a nhả S1,S2 -> HTTP 200 released=[S1, S2], owner(S1)=null
8 lỗi bất ngờ (NullPointerException) -> HTTP 500 {errorCode=INTERNAL_ERROR, errorMessage=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** khi khóa Redis hết hạn, ràng buộc `UNIQUE(showtime_id, seat_id)` của SeatClaim chặn phân bổ lại ghế đã vào đơn.

Báo cáo ghi rằng khóa Redis chỉ là khóa tạm (TTL 240 giây). Khi đơn đã ở trạng thái `PAYMENT_PENDING`, **PostgreSQL giữ quyền phân bổ ghế** qua bảng `seat_claim` có `CONSTRAINT uk_booking_seat_claim_showtime_seat UNIQUE(showtime_id, seat_id)` (migration V3). `BookingServiceImpl` gọi `seatClaimRepository.saveAndFlush` cho từng ghế (kịch bản `demo.py integrity`).

Hãy viết hàm `claimSeats` làm đúng việc đó:
- Lưu lần lượt từng claim.
- Gặp lỗi ràng buộc thì **hoàn tác các claim đã lưu trong lần gọi** (mô phỏng rollback của `@Transactional`).
- Duyệt chuỗi nguyên nhân. Tìm thấy SQLSTATE `23505` thì trả `SeatConflictException`. Lỗi ràng buộc khác (ví dụ `23503`) thì ném lại nguyên ngoại lệ gốc.

Lưu ý: đây là mô phỏng bằng fake repository, không phải kiểm thử đồng thời trên database thật.

```java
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

    // TODO (Phần B - giữ ghế khi khóa Redis hết hạn): claimSeats(repo, bookingId, showtimeId, seatIds)
    // - saveAndFlush lần lượt từng SeatClaim(showtimeId, seatId, bookingId), trả danh sách đã lưu
    // - nếu gặp DataIntegrityViolationException: xóa các claim ĐÃ lưu trong lần gọi này (mô phỏng rollback @Transactional),
    //   rồi duyệt chuỗi getCause() tìm SQLException có getSQLState() = "23505" (unique_violation)
    //   -> ném new SeatConflictException("Ghế đã thuộc đơn khác", e); SQLSTATE khác (vd 23503) hoặc không có -> ném lại CHÍNH e
    static List<SeatClaim> claimSeats(SeatClaimRepository repo, String bookingId, String showtimeId, List<String> seatIds) { return null; }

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
```

**Kết quả cần thấy:** 5 dòng.
1. A tạo đơn thành công.
2. B tạo đơn S1 sau khi TTL hết → `SeatConflictException` có nguyên nhân gốc.
3. B tạo đơn S3,S1 → `SeatConflictException`.
4. Dòng 4 in `true` (S3 không bị ghi dở).
5. Lỗi 23503 → `DataIntegrityViolationException` (giữ nguyên ngoại lệ gốc).

```text
1 user_a tạo đơn S1,S2 khi đang giữ ghế -> tạo đơn: BK-user_a [S1, S2]
2 TTL hết, user_b giữ lại S1 rồi tạo đơn S1 -> SeatConflictException (có nguyên nhân gốc)
3 user_b tạo đơn S3,S1 (S3 còn trống) -> SeatConflictException (có nguyên nhân gốc)
4 S3 không bị ghi dở sau bước 3: true
5 lỗi khóa ngoại (23503) -> DataIntegrityViolationException (có nguyên nhân gốc)
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT \| Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận \| Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc \| GV ký: ________
