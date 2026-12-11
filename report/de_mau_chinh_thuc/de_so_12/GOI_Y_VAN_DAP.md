# Gợi ý chấm và vấn đáp – Đề số 12 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_12.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A – TODO 1, 2 | Tầng 1 lõi: tầng service (quy tắc nghiệp vụ không đặt ở Controller) | `BookingServiceImpl.createBooking` (thứ tự kiểm tra, tối đa 8 ghế, giá = base + surcharge, `finalAmount` ≥ 0) |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `ErrorCode` (CommonDTO): `UNAUTHENTICATED` → 401, `DUPLICATE` → 409 |
| B | Tầng 3 – C2.2 Xử lý nền và hàng đợi + C2.7 Kiến trúc nhiều dịch vụ (nhất quán cuối cùng) | `OutboxEvent`, `outbox_booking_events`, `debezium/booking-outbox.json`, báo cáo 5.2–5.3 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-1 | Không bỏ ghế trùng | Tính tiền A1 hai lần (`totalBaseAmount=300000`) |
| A-3 | Không chặn `finalAmount` âm | `finalAmount=-410000` |
| A-4 | Kiểm tra `userId` trước | Thứ tự lỗi khác source. GV hỏi: vì sao source kiểm request trước? |
| A-7 | Chỉ kiểm tra ghế đã có đơn **sau** khi gọi Catalog | Vẫn đúng kết quả, nhưng tốn một lời gọi gRPC. Đáng nói khi vấn đáp |
| B-1 | Gọi `kafka.send` trong hàm Outbox | `kafka` có BK1 ngay ở dòng 1, nghĩa là quay về dual-write |
| B-3 | Ghi đơn trong một tx, outbox trong tx khác | Lỗi serialize để lại `bookings=2, outbox=1` (đơn không có sự kiện) |
| B-3 | `catch` rồi nuốt lỗi, không rollback | Đơn được commit mà không có sự kiện |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm C2.7)** *"Vì sao không gửi Kafka ngay sau `save()`?"* Phân tích hai thứ tự: gửi trước commit (dòng 4, sự kiện ma) và gửi sau commit (tiến trình chết giữa chừng thì mất sự kiện).
2. Vì sao dự án dùng **Debezium đọc WAL** thay vì job polling bảng outbox? (Báo cáo 5.2: không dùng OutboxRelay polling; replication slot ghi nhớ vị trí đã đọc, giống `cdcOffset`.) Các cột `is_published`, `retry_count` còn ý nghĩa không? (Báo cáo: kế thừa từ cách polling, CDC không cập nhật.)
3. Kafka nhận `key = aggregate_id` để làm gì? Sự kiện `BookingCreatedEvent` và `BookingConfirmedEvent` của cùng một đơn sẽ vào cùng partition nên giữ được thứ tự.
4. Outbox đảm bảo **at-least-once**. Phía consumer phải làm gì? Liên hệ đề 9: consumer lũy đẳng.
5. **Điểm yếu thật:** khi serialize thất bại, `createBooking` ném `BusinessException(BAD_REQUEST, "Lỗi khi tạo sự kiện đặt vé!")`. Đây là lỗi hệ thống nhưng client lại nhận 400. Còn `confirmBooking` thì ném `IllegalStateException`. Nên thống nhất ra sao?
6. Trong `createBooking`, `seatLockOwnership.claim` (Redis) và gọi gRPC sang Marketing chạy **trước** khi transaction DB commit. Nếu commit thất bại thì lượt voucher đã giữ xử lý thế nào? Liên hệ đề 10 và Saga.
