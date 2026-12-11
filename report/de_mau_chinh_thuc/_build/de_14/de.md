<!--ENV: BookingServiceImpl.cancelBooking/getPendingBooking/rollbackBooking, GlobalExceptionHandler, Redis và MarketingService (gRPC) được rút gọn thành hàm tĩnh/lớp giả.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 14 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện chức năng **khách tự hủy đơn và tra cứu đơn đang chờ thanh toán** của BookingService:
- Chỉ **chủ đơn** được hủy.
- Chỉ đơn `PAYMENT_PENDING` mới hủy được.
- Đơn còn giao dịch VNPay chưa đối soát thì **không được** nhả ghế.
- `GET /bookings/my-pending` chỉ trả đơn chờ thanh toán **mới nhất của chính chủ**.

1. **TODO 1 – hasUnsettledPayment:** có payment `VNPAY` của đơn với trạng thái `PENDING`, `SUCCESS` hoặc `REFUND_PENDING`.
2. **TODO 2a – cancelBooking:**
   - Kiểm theo thứ tự: không tồn tại → 400; không phải chủ → 403; không còn chờ thanh toán → 400; VNPay chưa đối soát → `INVALID_OPERATION`.
   - Hợp lệ → xóa claim ghế, chuyển `CANCELLED`.
3. **TODO 2b – getPendingBooking:** đơn `PAYMENT_PENDING` có `createdAt` lớn nhất của đúng người dùng và suất chiếu; không có → `null`.
4. **TODO 3 – toResponse:** `BusinessException` → mã HTTP của `ErrorCode`; còn lại → 500 "Lỗi hệ thống".
5. Chạy chương trình và đối chiếu 10 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

| Đơn | Chủ | Suất | createdAt | Trạng thái | Claim | Payment |
|---|---|---|---|---|---|---|
| BK1 | user_k | ST1 | 100 | PAYMENT_PENDING | A1 | – |
| BK2 | user_k | ST1 | 200 | PAYMENT_PENDING | A2 | VNPAY **FAILED** |
| BK3 | user_h | ST1 | 150 | CONFIRMED | B1 | – |
| BK4 | user_v | ST2 | 300 | PAYMENT_PENDING | C1 | VNPAY **PENDING** |

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** Saga – các bước bù trừ khi hủy đơn phải lũy đẳng, và bước gọi sang service khác thất bại thì **không được nuốt lỗi**.

Báo cáo (Mục 5.4) ghi:
- `rollbackBooking` *"xóa SeatClaim, chuyển CANCELLED, nhả khóa Redis, trả voucher qua gRPC"*.
- Còn payment VNPay chưa đối soát thì *"giữ claim ghế và dừng bù trừ"*.
- Báo cáo tự nêu giới hạn: *"client trả voucher giữ ngoại lệ ở mức log … booking có thể đã hủy trong khi voucher chưa trả"*, và *"chưa có bộ máy Saga lưu tiến độ và lịch thử lại bền vững"*.

Hãy viết hai hàm để khắc phục giới hạn đó:
- `runCompensation`: chạy một bước bù trừ; nếu lỗi thì **lưu** bước đó vào `pending` để job thử lại (`retryPending`, viết sẵn).
- `rollbackBooking`: gọi lặp thì trả `SKIP`; còn VNPay chưa đối soát thì trả `HOLD`; giao dịch cục bộ trước, rồi mới tới các bước bù trừ (nhả khóa Redis, trả voucher).

Lưu ý: đây là mô phỏng bằng lớp giả, không gọi gRPC thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 7 dòng.
- BK1 hủy xong: lượt voucher P1 từ 4 → 5.
- Gọi lặp → `SKIP`, lượt không tăng thêm.
- BK2 → `HOLD`, claim B1 còn nguyên.
- Marketing sập: đơn vẫn hủy, bước `releaseVoucher:BK3` nằm trong `pending`.
- Thử lại khi Marketing vẫn sập → số lần tăng.
- Marketing sống lại → trả lượt (6) và `pending` rỗng.
- Chạy thêm không thay đổi gì.

```text
{{B_OUT}}
```

{{FOOTER}}