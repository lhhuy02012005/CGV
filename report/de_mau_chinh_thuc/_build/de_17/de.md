<!--ENV: BookingService (sơ đồ ghế, cancelBooking), Redis, TransactionSynchronizationManager và SimpMessagingTemplate/simple broker STOMP được rút gọn thành hàm tĩnh/lớp giả.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 17 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Xây dựng API **sơ đồ ghế của một suất chiếu** cho BookingService.

**Phân biệt:** đây là tính năng **đề xuất** (giống bài Hands-on Lab). Hiện source có hai endpoint tách rời là `GET /bookings/seat-locks/{showtimeId}` (ghế đang giữ, không kèm chủ) và `GET /bookings/seat-locks/booked/{showtimeId}` (ghế đã đặt). API mới ghép ba nguồn: ghế của phòng (Catalog gRPC), ghế đã thuộc đơn (PostgreSQL) và khóa giữ tạm (Redis).

1. **TODO 1 – statusOf:** thứ tự ưu tiên: bảo trì → đã đặt (**DB thắng Redis**) → mình đang giữ → người khác đang giữ → trống. Khách chưa đăng nhập (`userId = null`) vẫn xem được.
2. **TODO 2 – getSeatMap:**
   - Thiếu mã suất chiếu → 400; suất không tồn tại → 404.
   - Sắp theo hàng rồi theo **giá trị số** của ghế (A2 trước A10).
3. **TODO 3 – toResponse:** `BusinessException` → mã HTTP của `ErrorCode`; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 6 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Suất **ST1** có 6 ghế: A1, A2, A10, B1 (bảo trì), B2, B3.

| Ghế | Đã thuộc đơn | Khóa Redis |
|---|---|---|
| A1 | có | – |
| A2 | – | user_k |
| B1 (bảo trì) | – | user_k |
| B2 | có | user_v (**khóa còn sót**) |
| B3 | – | user_h |

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** realtime phía máy chủ bằng WebSocket/STOMP, chỉ phát thông báo **sau khi transaction commit**.

Báo cáo (Mục 4.4) ghi:
- *"WebSocketConfig mở /ws/seats, cấu hình simple broker /topic; client theo dõi topic của suất chiếu."*
- *"BookingServiceImpl phát BOOKED sau khi xác nhận booking và commit."*

Báo cáo (Mục 5.4) cũng tự nêu: *"rollbackBooking còn gọi Redis/gRPC/thông báo trước commit, khác với nhánh xác nhận đã dùng AfterCommit"*. Như vậy nếu commit thất bại, client vẫn thấy RELEASE cho một ghế thực ra **chưa** được nhả.

Hãy viết:
- `topicFor`: đích STOMP của sơ đồ ghế.
- `afterCommit`: giống `AfterCommit.java`.
  - Đang có transaction → đăng ký chạy **sau commit** (rollback thì không chạy).
  - Không có transaction → chạy ngay.
  - Lỗi khi gửi chỉ ghi cảnh báo, **không** làm hỏng nghiệp vụ đã commit.

Hàm `cancel` (viết sẵn) dùng `afterCommit` để phát RELEASE.

Lưu ý: đây là mô phỏng, không mở WebSocket thật. `inbox` là các tin mỗi client đã nhận.

```java
{{B_CODE}}
```

**Kết quả cần thấy:**
- Trong transaction chưa ai nhận tin; commit xong thì **chỉ** clientA (theo dõi ST1) nhận RELEASE [A1].
- Commit thất bại: DB giữ nguyên `PAYMENT_PENDING` và **không ai** nhận RELEASE [A2].
- Ngoài transaction: clientB nhận LOCK ngay.
- Broker lỗi sau commit: BK3 vẫn `CANCELLED`, chỉ có cảnh báo.

```text
{{B_OUT}}
```

{{FOOTER}}