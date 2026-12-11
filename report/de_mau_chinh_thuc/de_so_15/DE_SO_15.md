# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 15 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC, WebSocket (STOMP) – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Redis/Kafka: ShowtimeServiceImpl.createShowtime, GlobalExceptionHandler và CatalogGrpcClient (gRPC stub) được rút gọn thành hàm tĩnh/lớp giả; đồng hồ cố định ở 10:00 ngày 13/11/2026 giờ Việt Nam. Chạy `javac -encoding UTF-8 ShowtimeExam.java && java ShowtimeExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện chức năng **tạo suất chiếu** của CatalogService:
- Kiểm tra thời gian theo **múi giờ Việt Nam** (`Asia/Ho_Chi_Minh`).
- Kiểm tra suất chiếu nằm trong thời gian phát hành của phim.
- Chặn **trùng lịch** trong cùng phòng (bỏ qua suất đã `CANCELLED`).
- `GlobalExceptionHandler` trả 400/404/500.

1. **TODO 1 – validateShowtimeTime:** kiểm theo thứ tự:
   1. ngày chiếu không trước hôm nay;
   2. giờ kết thúc sau giờ bắt đầu;
   3. ngày của giờ bắt đầu **theo giờ Việt Nam** phải bằng ngày chiếu;
   4. giờ bắt đầu không ở quá khứ.
2. **TODO 2 – createShowtime:**
   - Thứ tự: phim (404) → khoảng phát hành của phim (400) → phòng (404) → thời gian → trùng lịch (400) → lưu.
   - Hai suất trùng lịch khi `start₁ < end₂` **và** `end₁ > start₂` (so sánh **chặt**).
3. **TODO 3 – toResponse:** `IllegalArgumentException` → 400; `EntityNotFoundException` → 404; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 11 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

- Bây giờ: **10:00 ngày 13/11/2026** (giờ Việt Nam).
- Phim **M1**: phát hành 01/11/2026, kết thúc 31/12/2026. Phim **M2**: phát hành 18/12/2026.
- Phòng **R1** đã có:
  - **SH1** ngày 20/11, 19:00–21:46, `SCHEDULED`;
  - **SH2** ngày 20/11, 22:00–23:30, `CANCELLED`.

**Chỉ viết các hàm TODO.**

```java
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class ShowtimeExam {
    // ----- giả lập các lớp của CatalogService (đã viết sẵn) -----
    static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static final Instant NOW = Instant.parse("2026-11-13T03:00:00Z"); // 10:00 ngày 13/11/2026 giờ Việt Nam (đồng hồ giả)
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    record Movie(String id, LocalDate releaseDate, LocalDate endDate) { }
    record Showtime(String id, String roomId, LocalDate showDate, Instant startTime, Instant endTime, String status) {
        static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm").withZone(VIETNAM_ZONE);
        @Override public String toString() { return "Showtime[" + id + ", " + roomId + ", " + showDate + " " + HM.format(startTime) + "-" + HM.format(endTime) + ", " + status + "]"; }
    }
    record ShowtimeCreateRequest(String movieId, String roomId, LocalDate showDate, Instant startTime, Instant endTime) { }
    record ApiError(int status, String error, String message) {
        @Override public String toString() { return "HTTP " + status + " {error=" + error + ", message=" + message + "}"; }
    }
    static final Map<String, Movie> movieRepository = new HashMap<>();
    static final Set<String> roomRepository = new HashSet<>();
    static final List<Showtime> showtimeRepository = new ArrayList<>();
    static Instant vn(String dateTime) { return LocalDateTime.parse(dateTime.replace(' ', 'T')).atZone(VIETNAM_ZONE).toInstant(); }

    // TODO 1 : ShowtimeServiceImpl.validateShowtimeTime(showDate, startTime, endTime) – theo ĐÚNG thứ tự, lỗi -> IllegalArgumentException
    // - showDate trước ngày hôm nay (theo VIETNAM_ZONE, dùng NOW) -> "Ngày chiếu không được nhỏ hơn ngày hiện tại"
    // - endTime không sau startTime                              -> "Thời gian kết thúc phải sau thời gian bắt đầu"
    // - ngày của startTime theo VIETNAM_ZONE khác showDate       -> "Ngày chiếu phải trùng với ngày bắt đầu suất chiếu"
    // - startTime trước NOW                                       -> "Thời gian bắt đầu suất chiếu không được ở trong quá khứ"
    static void validateShowtimeTime(LocalDate showDate, Instant startTime, Instant endTime) { }

    // TODO 2 : ShowtimeServiceImpl.createShowtime(request) – theo ĐÚNG thứ tự trong source:
    // 1. movie không có -> EntityNotFoundException("Không tìm thấy movie với id: " + movieId)
    // 2. showDate trước releaseDate -> IAE "Ngày chiếu không được trước ngày phát hành phim";
    //    endDate != null và showDate sau endDate -> IAE "Ngày chiếu không được sau ngày kết thúc chiếu phim"
    // 3. room không có -> EntityNotFoundException("Không tìm thấy phòng với id: " + roomId)
    // 4. validateShowtimeTime(...)
    // 5. trùng lịch: cùng roomId, cùng showDate, status khác "CANCELLED", và s.start < end && s.end > start
    //    -> IAE "Phòng đã có suất chiếu trong khoảng thời gian này"
    // 6. lưu Showtime mới id = "SH" + (số suất hiện có + 1), status "SCHEDULED"; trả về
    static Showtime createShowtime(ShowtimeCreateRequest r) { return null; }

    // TODO 3 : toResponse – IAE -> 400 "Bad Request"; EntityNotFoundException -> 404 "Not Found" (trả message);
    //          còn lại -> 500 "Internal Server Error", "Lỗi hệ thống"
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 201 " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    static ShowtimeCreateRequest req(String movie, String room, String date, String start, String end) {
        return new ShowtimeCreateRequest(movie, room, LocalDate.parse(date), vn(start), vn(end));
    }
    public static void main(String[] args) {
        movieRepository.put("M1", new Movie("M1", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 31)));
        movieRepository.put("M2", new Movie("M2", LocalDate.of(2026, 12, 18), null));
        roomRepository.add("R1");
        showtimeRepository.add(new Showtime("SH1", "R1", LocalDate.of(2026, 11, 20), vn("2026-11-20 19:00"), vn("2026-11-20 21:46"), "SCHEDULED"));
        showtimeRepository.add(new Showtime("SH2", "R1", LocalDate.of(2026, 11, 20), vn("2026-11-20 22:00"), vn("2026-11-20 23:30"), "CANCELLED"));
        show("1 R1 20/11 14:00-16:46", () -> createShowtime(req("M1", "R1", "2026-11-20", "2026-11-20 14:00", "2026-11-20 16:46")));
        show("2 R1 20/11 20:00-22:00 (đè SH1)", () -> createShowtime(req("M1", "R1", "2026-11-20", "2026-11-20 20:00", "2026-11-20 22:00")));
        show("3 R1 20/11 21:46-22:50 (sát giờ kết thúc SH1)", () -> createShowtime(req("M1", "R1", "2026-11-20", "2026-11-20 21:46", "2026-11-20 22:50")));
        show("4 R1 20/11 23:00-23:50 (chỉ đè SH2 đã hủy)", () -> createShowtime(req("M1", "R1", "2026-11-20", "2026-11-20 23:00", "2026-11-20 23:50")));
        show("5 phòng R2 không tồn tại", () -> createShowtime(req("M1", "R2", "2026-11-20", "2026-11-20 09:00", "2026-11-20 11:00")));
        show("6 ngày chiếu 12/11 (hôm qua)", () -> createShowtime(req("M1", "R1", "2026-11-12", "2026-11-12 19:00", "2026-11-12 21:00")));
        show("7 hôm nay 08:00 (đã qua 10:00)", () -> createShowtime(req("M1", "R1", "2026-11-13", "2026-11-13 08:00", "2026-11-13 09:30")));
        show("8 kết thúc trước bắt đầu", () -> createShowtime(req("M1", "R1", "2026-11-21", "2026-11-21 19:00", "2026-11-21 18:00")));
        show("9 showDate 20/11 nhưng bắt đầu 00:30 ngày 21/11 giờ VN", () -> createShowtime(req("M1", "R1", "2026-11-20", "2026-11-21 00:30", "2026-11-21 02:30")));
        show("10 M2 chiếu 01/12, phát hành 18/12", () -> createShowtime(req("M2", "R1", "2026-12-01", "2026-12-01 19:00", "2026-12-01 21:00")));
        show("11 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("jdbc:postgresql://10.0.0.7:5432/cgv"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

```text
1 R1 20/11 14:00-16:46 -> HTTP 201 Showtime[SH3, R1, 2026-11-20 14:00-16:46, SCHEDULED]
2 R1 20/11 20:00-22:00 (đè SH1) -> HTTP 400 {error=Bad Request, message=Phòng đã có suất chiếu trong khoảng thời gian này}
3 R1 20/11 21:46-22:50 (sát giờ kết thúc SH1) -> HTTP 201 Showtime[SH4, R1, 2026-11-20 21:46-22:50, SCHEDULED]
4 R1 20/11 23:00-23:50 (chỉ đè SH2 đã hủy) -> HTTP 201 Showtime[SH5, R1, 2026-11-20 23:00-23:50, SCHEDULED]
5 phòng R2 không tồn tại -> HTTP 404 {error=Not Found, message=Không tìm thấy phòng với id: R2}
6 ngày chiếu 12/11 (hôm qua) -> HTTP 400 {error=Bad Request, message=Ngày chiếu không được nhỏ hơn ngày hiện tại}
7 hôm nay 08:00 (đã qua 10:00) -> HTTP 400 {error=Bad Request, message=Thời gian bắt đầu suất chiếu không được ở trong quá khứ}
8 kết thúc trước bắt đầu -> HTTP 400 {error=Bad Request, message=Thời gian kết thúc phải sau thời gian bắt đầu}
9 showDate 20/11 nhưng bắt đầu 00:30 ngày 21/11 giờ VN -> HTTP 400 {error=Bad Request, message=Ngày chiếu phải trùng với ngày bắt đầu suất chiếu}
10 M2 chiếu 01/12, phát hành 18/12 -> HTTP 400 {error=Bad Request, message=Ngày chiếu không được trước ngày phát hành phim}
11 lỗi bất ngờ (NullPointerException) -> HTTP 500 {error=Internal Server Error, message=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** gọi gRPC giữa các service có deadline, thử lại có kiểm soát và ánh xạ lỗi đúng loại.

Báo cáo (Mục 3.2) ghi: Booking *"lấy thông tin suất chiếu qua Catalog gRPC"* trước khi tạo đơn. Mục 6.4 ghi một lần chạy k6 *"thất bại 2 HTTP 400 vì Catalog gRPC đang khởi động"*. Catalog chưa sẵn sàng là **lỗi tạm thời của hạ tầng**, không phải lỗi dữ liệu của người dùng, nên trả 400 là sai.

Hãy viết `getShowtimePricing`:
- Mỗi lần gọi có **deadline 2000 ms**.
- Lỗi nghiệp vụ (`INVALID_ARGUMENT`, `NOT_FOUND`, `FAILED_PRECONDITION`) → 400 với thông điệp Catalog trả, **không** thử lại.
- Lỗi tạm thời (`UNAVAILABLE`, `DEADLINE_EXCEEDED`) → thử tối đa 3 lần, chờ 200 ms × số lần đã thử; vẫn lỗi → **503**.
- Lỗi khác (`INTERNAL`) → 503 ngay, **không lộ** stack trace của Catalog.

Lưu ý: `FakeStub` mô phỏng gRPC theo kịch bản cho trước; `calls` đếm số lần gọi thật.

```java
import java.util.*;

public class GrpcClientExam {
    // ----- giả lập gRPC stub của CatalogService (đã viết sẵn) -----
    enum Code { OK, INVALID_ARGUMENT, NOT_FOUND, FAILED_PRECONDITION, UNAVAILABLE, DEADLINE_EXCEEDED, INTERNAL }
    static class StatusRuntimeException extends RuntimeException {
        final Code code; final String description;
        StatusRuntimeException(Code c, String d) { super(c + ": " + d); code = c; description = d; }
    }
    record ShowtimePricing(String showtimeId, long basePrice) { }
    // Mỗi phần tử kịch bản là kết quả của một lần gọi: "OK:<latencyMs>" hoặc "<CODE>:<description>"
    static class FakeStub {
        final Deque<String> script; int calls = 0;
        FakeStub(String... s) { script = new ArrayDeque<>(List.of(s)); }
        ShowtimePricing getShowtimePricing(String showtimeId, long deadlineMs) {
            calls++;
            String[] p = script.removeFirst().split(":", 2);
            if (p[0].equals("OK")) {
                if (Long.parseLong(p[1]) > deadlineMs) throw new StatusRuntimeException(Code.DEADLINE_EXCEEDED, "deadline exceeded after " + deadlineMs + "ms");
                return new ShowtimePricing(showtimeId, 90000);
            }
            throw new StatusRuntimeException(Code.valueOf(p[0]), p[1]);
        }
    }
    static class BusinessException extends RuntimeException { BusinessException(String m) { super(m); } }                     // -> HTTP 400
    static class ServiceUnavailableException extends RuntimeException { ServiceUnavailableException(String m) { super(m); } } // -> HTTP 503
    static final List<Long> sleeps = new ArrayList<>();
    static void sleep(long ms) { sleeps.add(ms); }

    static final long DEADLINE_MS = 2000;
    static final int MAX_ATTEMPTS = 3;

    // TODO (Phần B): CatalogGrpcClient.getShowtimePricing – có deadline, thử lại đúng loại lỗi, ánh xạ lỗi đúng
    // - gọi stub.getShowtimePricing(showtimeId, DEADLINE_MS), tối đa MAX_ATTEMPTS lần
    // - INVALID_ARGUMENT / NOT_FOUND / FAILED_PRECONDITION: lỗi nghiệp vụ -> KHÔNG thử lại,
    //       ném BusinessException(description) (thông điệp do Catalog chủ động trả, được phép hiện cho client)
    // - UNAVAILABLE / DEADLINE_EXCEEDED: lỗi tạm thời -> sleep(200L * lần_thứ) rồi thử lại;
    //       hết MAX_ATTEMPTS lần -> ServiceUnavailableException("Hệ thống Catalog tạm thời không phản hồi, vui lòng thử lại")
    // - mã khác (INTERNAL...) -> KHÔNG thử lại, ném ServiceUnavailableException với CÙNG thông điệp trên (không lộ chi tiết)
    static ShowtimePricing getShowtimePricing(FakeStub stub, String showtimeId) { return null; }

    // GlobalExceptionHandler của Booking (đã viết sẵn)
    static String toHttp(RuntimeException e) {
        if (e instanceof BusinessException) return "HTTP 400 {message=" + e.getMessage() + "}";
        if (e instanceof ServiceUnavailableException) return "HTTP 503 {message=" + e.getMessage() + "}";
        return "HTTP 500 {message=Lỗi hệ thống}";
    }
    static void show(String label, FakeStub stub) {
        sleeps.clear();
        String r;
        try { r = "HTTP 200 " + getShowtimePricing(stub, "ST1"); } catch (RuntimeException e) { r = toHttp(e); }
        System.out.println(label + " -> " + r + " | calls=" + stub.calls + ", sleeps=" + sleeps);
    }
    public static void main(String[] args) {
        show("1 Catalog trả ngay (50ms)", new FakeStub("OK:50"));
        show("2 Catalog đang khởi động lại 1 lần", new FakeStub("UNAVAILABLE:io exception", "OK:80"));
        show("3 Catalog treo (2500ms) cả 3 lần", new FakeStub("OK:2500", "OK:2500", "OK:2500"));
        show("4 suất chiếu không tồn tại", new FakeStub("NOT_FOUND:Không tìm thấy suất chiếu ST1"));
        show("5 suất chiếu đã kết thúc", new FakeStub("FAILED_PRECONDITION:Suất chiếu đã kết thúc, không thể đặt vé"));
        show("6 Catalog lỗi nội bộ", new FakeStub("INTERNAL:java.lang.NullPointerException at ShowtimeGrpcService.java:88"));
        show("7 chậm 1 lần rồi lỗi nghiệp vụ", new FakeStub("OK:3000", "NOT_FOUND:Không tìm thấy suất chiếu ST1"));
    }
}
```

**Kết quả cần thấy:** 7 dòng.
1. Gọi thành công ngay, 1 lần.
2. `UNAVAILABLE` rồi thành công: 2 lần gọi, chờ `[200]`.
3. Treo cả 3 lần → 503: 3 lần gọi, chờ `[200, 400]`.
4. `NOT_FOUND` → 400, gọi 1 lần.
5. `FAILED_PRECONDITION` → 400, gọi 1 lần.
6. `INTERNAL` → 503, thông điệp chung, gọi 1 lần.
7. Chậm rồi lỗi nghiệp vụ → 400 sau 2 lần gọi.

```text
1 Catalog trả ngay (50ms) -> HTTP 200 ShowtimePricing[showtimeId=ST1, basePrice=90000] | calls=1, sleeps=[]
2 Catalog đang khởi động lại 1 lần -> HTTP 200 ShowtimePricing[showtimeId=ST1, basePrice=90000] | calls=2, sleeps=[200]
3 Catalog treo (2500ms) cả 3 lần -> HTTP 503 {message=Hệ thống Catalog tạm thời không phản hồi, vui lòng thử lại} | calls=3, sleeps=[200, 400]
4 suất chiếu không tồn tại -> HTTP 400 {message=Không tìm thấy suất chiếu ST1} | calls=1, sleeps=[]
5 suất chiếu đã kết thúc -> HTTP 400 {message=Suất chiếu đã kết thúc, không thể đặt vé} | calls=1, sleeps=[]
6 Catalog lỗi nội bộ -> HTTP 503 {message=Hệ thống Catalog tạm thời không phản hồi, vui lòng thử lại} | calls=1, sleeps=[]
7 chậm 1 lần rồi lỗi nghiệp vụ -> HTTP 400 {message=Không tìm thấy suất chiếu ST1} | calls=2, sleeps=[200]
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
