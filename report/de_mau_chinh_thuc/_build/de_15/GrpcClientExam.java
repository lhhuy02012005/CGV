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
    // @STUB return null;
    static ShowtimePricing getShowtimePricing(FakeStub stub, String showtimeId) {
        String unavailable = "Hệ thống Catalog tạm thời không phản hồi, vui lòng thử lại";
        for (int attempt = 1; ; attempt++) {
            try {
                return stub.getShowtimePricing(showtimeId, DEADLINE_MS);
            } catch (StatusRuntimeException e) {
                switch (e.code) {
                    case INVALID_ARGUMENT, NOT_FOUND, FAILED_PRECONDITION -> throw new BusinessException(e.description);
                    case UNAVAILABLE, DEADLINE_EXCEEDED -> {
                        if (attempt >= MAX_ATTEMPTS) throw new ServiceUnavailableException(unavailable);
                        sleep(200L * attempt);
                    }
                    default -> throw new ServiceUnavailableException(unavailable);
                }
            }
        }
    }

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
