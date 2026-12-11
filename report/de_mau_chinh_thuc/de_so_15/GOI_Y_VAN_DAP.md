# Gợi ý chấm và vấn đáp – Đề số 15 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_15.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A – TODO 1, 2 | Tầng 1 lõi: tầng service + Spring Data JPA (`Specification` kiểm tra trùng lịch) | `ShowtimeServiceImpl.createShowtime`, `validateShowtimeTime`, `hasOverlappingShowtime`, `validateShowDateWithinMoviePeriod` |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `catalogservice/.../GlobalExceptionHandler` |
| B | Tầng 3 – C2.7 Kiến trúc nhiều dịch vụ (gọi giữa các dịch vụ, xử lý khi dịch vụ khác chậm hoặc chết) | `CatalogGrpcClient`, `ShowtimePricingGrpcServiceImpl`, báo cáo 3.2 + 6.4 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-3 | Dùng `<=`/`>=` khi so trùng lịch | Suất bắt đầu đúng 21:46 (lúc SH1 kết thúc) bị báo trùng |
| A-4 | Quên bỏ qua `CANCELLED` | Không dùng lại được khung giờ của suất đã hủy |
| A-6/7 | Lấy "hôm nay" bằng `LocalDate.now()` | Phụ thuộc máy chạy; đề dùng `NOW` cố định. Hỏi: source dùng `LocalDate.now(VIETNAM_ZONE)` để làm gì? |
| A-9 | Lấy ngày bằng `ZoneOffset.UTC` hoặc múi giờ máy | 00:30 ngày 21/11 giờ VN là 17:30 ngày 20/11 UTC → lọt qua kiểm tra |
| A-5 | Kiểm phòng trước phim | Thứ tự lỗi khác source |
| B-3 | Không đặt deadline (giống source) | Request treo theo Catalog; tài nguyên luồng của Booking cạn dần |
| B-4/5 | Thử lại cả `NOT_FOUND` | Gọi 3 lần vô ích, chậm hơn |
| B-6 | Trả `e.getMessage()` của `INTERNAL` | Lộ `NullPointerException at ShowtimeGrpcService.java:88` |
| B-3 | Chờ cả sau lần cuối | `sleeps=[200, 400, 600]` |

## Câu hỏi vấn đáp gợi ý
1. **Điểm yếu thật – `CatalogGrpcClient`:**
   - Không đặt `withDeadlineAfter(...)`.
   - Khi lỗi thì **tự mở kênh tới `127.0.0.1:9090` và `9098`**: chỉ hợp ở máy dev, sai khi chạy Docker/K8s.
   - Cuối cùng ném `BusinessException(BAD_REQUEST, ...)`. Chính lỗi này cho ra "2 HTTP 400 vì Catalog gRPC đang khởi động" trong báo cáo.
2. **Điểm yếu thật – phía server:** `ShowtimePricingGrpcServiceImpl` gọi `responseObserver.onError(e)` với một `Exception` thường, nên client nhận `UNKNOWN` thay vì mã có nghĩa. Nên đổi thành `Status.NOT_FOUND.withDescription(...).asRuntimeException()`.
3. Vì sao giữa các service dùng **gRPC** mà không dùng REST? (Hợp đồng Protobuf trong CommonDTO, HTTP/2, nhị phân.) Còn giữa FE và BE thì sao?
4. Thử lại có thể gây hại khi nào? Khi lời gọi **không lũy đẳng**. Ví dụ `applyPromotion` có giữ lượt voucher: thử lại có thể giữ hai lượt. Liên hệ đề 10.
5. Thử lại + backoff vẫn chưa đủ khi Catalog chết lâu. Kỹ thuật tiếp theo là gì? (Circuit breaker, ví dụ Resilience4j: ngắt mạch, trả 503 ngay, không dồn tải vào Catalog.)
6. **Điểm yếu thật – Catalog:** `updateShowtime` ném `IllegalStateException`, nhưng `GlobalExceptionHandler` không có handler cho lớp này nên client nhận 500. Đề 11 đã luyện cách sửa.
