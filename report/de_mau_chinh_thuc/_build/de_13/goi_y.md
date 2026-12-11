# Gợi ý chấm và vấn đáp – Đề số 13 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_13.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A – TODO 1 | Tầng 1 chọn thêm: Spring Security (kiểm tra quyền sở hữu dữ liệu) | `BookingServiceImpl.getBookingById` (`UNAUTHORIZED` → 403) |
| A – TODO 2 | Tầng 1 lõi: tầng service + transaction (`findByIdForUpdate`) | `BookingServiceImpl.confirmBooking` |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `ErrorCode` của CommonDTO |
| B | Tầng 3 – C2.2 Xử lý nền và hàng đợi (thử lại và backoff, hàng đợi thư chết) + partition theo key | `PaymentEventConsumer`, `KafkaConsumerConfig` (MANUAL_IMMEDIATE ack, concurrency 3), `init-kafka-topics.sh`, báo cáo 5.1 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-4 | So tiền bằng `equals` | `180000.00` khác `180000` (khác scale) → báo "không khớp", khách mất tiền mà vé không xác nhận |
| A-5 | Ném lỗi khi đơn đã CONFIRMED | Sự kiện giao lại bị coi là lỗi → retry/DLT vô ích. Phải lũy đẳng |
| A-6 | Kiểm tra số tiền trước trạng thái | Đơn đã hủy báo "không khớp tiền", sai nghĩa |
| A-2 | Trả 404 cho người không phải chủ | Cũng là một lựa chọn (giấu sự tồn tại của đơn). Source dùng 403. Hỏi: ưu và nhược? |
| B-2 | `sleep` cả sau lần thử cuối | `sleeps=[1000, 1000, 1000]` ở dòng 3 |
| B-4/5 | Thử lại cả lỗi dữ liệu | Thử 3 lần vô ích rồi mới vào DLT |
| B-3 | Không commit sau khi đưa vào DLT | Partition kẹt mãi ở offset 30 |

## Câu hỏi vấn đáp gợi ý
1. **Điểm yếu thật:** `init-kafka-topics.sh` tạo các topic `*.DLT`, nhưng `KafkaConsumerConfig` **không** cấu hình `DefaultErrorHandler`/`DeadLetterPublishingRecoverer`. Mặc định Spring Kafka thử lại 10 lần không chờ rồi log và **bỏ qua** bản ghi, nên DLT không bao giờ có dữ liệu. Sửa thế nào? (Đúng như code Phần B: `factory.setCommonErrorHandler(new DefaultErrorHandler(new DeadLetterPublishingRecoverer(template), new FixedBackOff(1000L, 2)))` cộng `addNotRetryableExceptions(...)`.)
2. Ngoài ra `payment.failed` **không có** topic DLT trong script. Nhánh hủy đơn khi thanh toán thất bại lỗi thì sao?
3. `PaymentEventConsumer` bọc mọi lỗi thành `IllegalStateException` rồi ném lại. Hệ quả: error handler không phân biệt được lỗi dữ liệu với lỗi tạm thời. Cần sửa ở đâu?
4. **(Báo cáo 5.1)** Payment dùng `paymentId` làm key. Hai giao dịch của **cùng một đơn** (thanh toán lại sau khi hủy) có thể vào **khác partition** → thứ tự giữa `payment.failed` và `payment.completed` không được đảm bảo. Cách nào đỡ? (`confirmBooking` kiểm trạng thái, `REFUND_PENDING`.)
5. `concurrency = 3` với topic 3 partition nghĩa là gì? Thêm instance Booking thứ hai thì chuyện gì xảy ra (rebalance)?
6. Vì sao `confirmBooking` dùng `findByIdForUpdate` (khóa dòng)? Hai sự kiện của cùng một đơn đến cùng lúc thì sao?
