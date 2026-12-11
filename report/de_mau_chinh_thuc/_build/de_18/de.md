<!--ENV: AuthenticationServiceImpl (đăng ký OTP), Redis, Kafka, VnpayPayment.callback và VnpayConfig.hashAllFields được rút gọn thành hàm tĩnh/lớp giả; HMAC-SHA512 dùng `javax.crypto` có sẵn trong JDK.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 18 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện **đăng ký tài khoản bằng OTP** của IdentityService:
- `initiateRegistration` chặn email/số điện thoại trùng, lưu OTP vào Redis với TTL 5 phút (key `OTP:<email>`), rồi gửi sự kiện tới Kafka topic `notification.send` để NotificationService gửi email.
- `verifyAndRegister` kiểm tra OTP.
- **Bổ sung** so với source: khóa OTP sau **5 lần nhập sai** (chống dò mã 6 chữ số).

1. **TODO 1 – initiateRegistration:**
   - Email đã có → 400; số điện thoại (nếu có) đã có → 400.
   - Lưu OTP với TTL, xóa bộ đếm sai cũ, gửi sự kiện Kafka.
2. **TODO 2 – verifyAndRegister:**
   - Không có OTP hoặc đã hết hạn → 400.
   - Sai → tăng bộ đếm: lần thứ 5 → xóa OTP, trả **429 `TOO_MANY_REQUESTS`**; các lần trước → 400.
   - Đúng → tạo tài khoản, xóa OTP và bộ đếm.
3. **TODO 3 – toResponse:** `BusinessException` → mã HTTP của `ErrorCode`; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 12 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

- Đã có tài khoản `old@cgv.vn`, số điện thoại `0901234567`.
- Thứ tự OTP sinh ra: `482915`, `730264`, `115908`. Thay cho `SecureRandom` để kết quả cố định.

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** tích hợp bên thứ ba qua webhook, gồm xác thực chữ ký và xử lý trùng lặp. Cụ thể là IPN của VNPay.

Báo cáo (Mục 7.3) ghi: *"Payment kiểm chữ ký và dữ liệu callback VNPay, ghi sự kiện Outbox"*. README ghi: *"Return URL không thay thế IPN"*.

Theo đặc tả IPN của VNPay, server phải trả `RspCode`:

| RspCode | Ý nghĩa |
|---|---|
| `00` | Đã nhận |
| `01` | Không tìm thấy đơn |
| `02` | Đơn đã xác nhận |
| `04` | Sai số tiền |
| `97` | Sai chữ ký |

Hãy viết:
- **`buildHashData`**: chuỗi dữ liệu để ký, như `VnpayConfig.hashAllFields`. Bỏ trường rỗng, sắp tên trường tăng dần, URL-encode giá trị, nối bằng `&`.
- **`handleIpn`**, kiểm tra theo thứ tự:
  1. Chữ ký HMAC-SHA512, so **hằng thời gian**.
  2. Merchant (`vnp_TmnCode`).
  3. Giao dịch có tồn tại.
  4. Số tiền (VNPay gửi **× 100**).
  5. **Đã xử lý thì trả `02`**, không xử lý lại.
  6. Ghi trạng thái và sự kiện Outbox.

Chữ ký trong harness do "VNPay" tính sẵn (`VNPAY_SIG`). Nếu `buildHashData` sai, mọi IPN đều bị `97`.

Lưu ý: `SECRET` là khóa giả cho bài tập, không phải khóa thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 8 dòng.
- Dòng 0 là chuỗi ký đã sắp xếp, đã bỏ `vnp_BankCode` rỗng.
- IPN hợp lệ → `00`, ghi `PaymentCompletedEvent`.
- IPN gửi lại → `02`, **không** ghi sự kiện thứ hai.
- Sửa số tiền mà giữ chữ ký cũ → `97`.
- Ký đúng nhưng số tiền lệch → `04`.
- Giao dịch không tồn tại → `01`.
- Merchant khác → `97`.
- Khách hủy → `00`, ghi `PaymentFailedEvent`.

```text
{{B_OUT}}
```

{{FOOTER}}