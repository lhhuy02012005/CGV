<!--ENV: BookingServiceImpl.createBooking, CatalogGrpcClient, GlobalExceptionHandler, PostgreSQL/WAL, Kafka và Debezium được rút gọn thành hàm tĩnh/lớp giả.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 12 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện bước **tạo đơn đặt vé** của BookingService:
- Kiểm tra đầu vào theo đúng thứ tự trong `BookingServiceImpl.createBooking`.
- Chặn ghế đã thuộc đơn khác.
- Lấy giá từ Catalog qua gRPC (ở đây là `catalog` giả) và tính tiền.
- `GlobalExceptionHandler` trả mã HTTP theo `ErrorCode` của CommonDTO.

1. **TODO 1 – validateRequest:**
   - Suất hoặc danh sách ghế không hợp lệ → 400.
   - Bỏ ghế trùng; còn hơn 8 ghế → 400.
   - Chưa đăng nhập hoặc là khách (`guest`) → 401.
   - Trả danh sách ghế đã bỏ trùng.
2. **TODO 2 – createBooking:**
   - Ghế đã có đơn → 409.
   - Suất không tồn tại hoặc không còn `SCHEDULED` → 400.
   - Ghế không thuộc phòng hoặc đang bảo trì → 400.
   - Giá ghế = `basePrice + surcharge`. `finalAmount = total − discount`, nhỏ nhất là 0.
3. **TODO 3 – toResponse:**
   - `BusinessException` → mã HTTP của `ErrorCode`.
   - Còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 11 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Suất **ST1** (`SCHEDULED`, giá gốc 90 000):

| seatId | Nhãn | Phụ thu | Trạng thái |
|---|---|---|---|
| S1 | A1 | 0 | hoạt động |
| S2 | A2 | 0 | hoạt động, **đã thuộc đơn khác** |
| S3 | H5 | 30 000 | hoạt động |
| S4 | A4 | 0 | **bảo trì** |

Suất **ST2** đã `CANCELLED`.

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** Transactional Outbox + CDC (Debezium) giải quyết dual-write giữa PostgreSQL và Kafka.

Báo cáo (Mục 5.2) ghi:
- *"Đổi thứ tự gửi Kafka trước commit cũng có cửa sổ lỗi: consumer nhận sự kiện nhưng transaction database sau đó rollback."*
- *"Mẫu Transactional Outbox ghi trạng thái nghiệp vụ và sự kiện trong cùng một giao dịch cơ sở dữ liệu"*, sau đó Debezium đọc WAL và chuyển tới Kafka.

Cấu hình `debezium/booking-outbox.json`: định tuyến theo `event_type` (ví dụ `BookingCreatedEvent` → topic `booking.created`), key là `aggregate_id`, header `__TypeId__` mang `event_type`.

Hãy viết `createBookingWithOutbox`:
- Ghi đơn và row outbox trong **cùng một** transaction.
- **Không** gọi Kafka.
- Mọi lỗi trước khi commit → rollback cả hai rồi ném `IllegalStateException`.

`createBookingDualWrite` (cách cũ) và `cdcPoll` (Debezium) đã được viết sẵn để so sánh. Quan sát dòng 4: Kafka nhận sự kiện của đơn **không tồn tại**. Quan sát dòng 6–7: Kafka sập không làm mất sự kiện.

Lưu ý: đây là mô phỏng bằng lớp giả, không phải PostgreSQL/Kafka thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 7 dòng.
- Tạo đơn chưa gửi Kafka ngay; Debezium gửi sau khi commit.
- Lỗi serialize thì **không có đơn, không có outbox**.
- Dual-write để lại "sự kiện ma" BK3.
- Kafka sập thì đơn vẫn commit, sự kiện chờ và được gửi khi Kafka sống lại.

```text
{{B_OUT}}
```

{{FOOTER}}