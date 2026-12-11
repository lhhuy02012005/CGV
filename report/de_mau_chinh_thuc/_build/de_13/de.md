<!--ENV: BookingServiceImpl.getBookingById/confirmBooking, GlobalExceptionHandler và listener container của Spring Kafka (retry, DLT, commit offset) được rút gọn thành hàm tĩnh.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 13 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện bước **xem đơn và xác nhận thanh toán** của BookingService:
- `getBookingById` chỉ cho **chủ đơn** xem.
- `confirmBooking` (được `PaymentEventConsumer` gọi khi nhận `payment.completed`) phải lũy đẳng, kiểm tra trạng thái và so số tiền đúng cách với `BigDecimal`.
- `GlobalExceptionHandler` trả mã HTTP theo `ErrorCode`.

1. **TODO 1 – getBookingById:** không có đơn → 400; không phải chủ đơn → `UNAUTHORIZED` (403).
2. **TODO 2 – confirmBooking:**
   - Đơn đã `CONFIRMED`/`USED` → trả `ALREADY_CONFIRMED`, không đổi gì.
   - Không còn `PAYMENT_PENDING` → `INVALID_OPERATION`.
   - Số tiền null hoặc khác `finalAmount` → 400. **So bằng `compareTo`**, không dùng `equals`.
   - Hợp lệ → `CONFIRMED` và gán `qrCodeUrl`.
3. **TODO 3 – toResponse:** `BusinessException` → mã HTTP của `ErrorCode`; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 10 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

| Đơn | Chủ | finalAmount | Trạng thái |
|---|---|---|---|
| BK1 | user_k | 180000 | PAYMENT_PENDING |
| BK2 | user_h | 90000 | CANCELLED |
| BK3 | user_v | 120000 | PAYMENT_PENDING |

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** thử lại có backoff và hàng đợi thư chết (DLT) cho consumer Kafka; giữ thứ tự theo message key.

Báo cáo ghi:
- Mục 5.1: *"bên gọi cần chính sách thử lại phù hợp"*.
- Mục 5.1: *"các bản ghi cùng key đi vào cùng partition và được đọc theo thứ tự trong partition đó"*.
- `scripts/init-kafka-topics.sh` tạo sẵn các topic `*.DLT` (ví dụ `payment.completed.DLT`).

Hãy viết `handle`, mô phỏng `DefaultErrorHandler` + `DeadLetterPublishingRecoverer` của Spring Kafka:
- **Lỗi tạm thời** (`TransientDataAccessException`): thử tối đa 3 lần, chờ 1000 ms giữa hai lần.
- **Lỗi dữ liệu** (`BusinessException`, `DeserializationException`): **không** thử lại, đưa vào DLT ngay.
- Hết lượt thử: đưa vào `<topic>.DLT` cùng partition, cùng key, header `x-exception` là tên lớp lỗi.
- Sau khi đưa vào DLT vẫn **commit offset** để partition không bị kẹt.

Dòng 6 (viết sẵn) cho thấy hai sự kiện cùng key `BK7` luôn vào cùng một partition.

Lưu ý: đây là mô phỏng, không chạy Kafka thật. `sleeps` ghi lại thời gian chờ thay cho `Thread.sleep`.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 6 dòng.
1. Thành công ngay, không chờ.
2. Lỗi tạm thời một lần → thành công ở lần 2, chờ 1 lần.
3. Lỗi mãi → vào DLT sau 3 lần, chờ 2 lần.
4. Số tiền không khớp → DLT ngay sau 1 lần.
5. Payload hỏng → DLT ngay sau 1 lần.
6. Mọi trường hợp đều đã commit offset.

```text
{{B_OUT}}
```

{{FOOTER}}