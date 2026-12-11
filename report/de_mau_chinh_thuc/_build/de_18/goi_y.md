# Gợi ý chấm và vấn đáp – Đề số 18 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_18.md` được script lấy trực tiếp từ việc chạy lời giải. Chữ ký trong `VNPAY_SIG` được tính bằng lời giải đúng rồi ghi cứng, nên `buildHashData` sai sẽ bị `97`.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A – TODO 1, 2 | Tầng 1 lõi: tầng service; Tầng 1 chọn thêm: Security (xác thực người dùng); Tầng 2: OWASP (chống dò mã) | `AuthenticationServiceImpl.initiateRegistration/verifyAndRegister` (`OTP:` + TTL 5 phút, topic `notification.send`), `docs/OTP_VERIFY.md` |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `ErrorCode.TOO_MANY_REQUESTS` → 429 (CommonDTO) |
| B | Tầng 3 – C2.5 Tích hợp bên thứ ba (webhook và xác thực chữ ký, nhận trùng hai lần) | `VnpayPayment.callback`, `VnpayConfig.hashAllFields/hmacSHA512`, `PaymentController.vnpayIpn`, README mục 12, báo cáo 7.3 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-3 | `phone != null` mà không kiểm rỗng | `" "` bị coi là số điện thoại; tùy dữ liệu có thể báo trùng sai |
| A-4 | Không đếm lần sai | Dòng 10 vẫn 400 → dò được 10⁶ mã |
| A-6 | Không xóa OTP sau khi dùng | OTP cũ dùng lại được, đăng ký trùng |
| A-8 | Tự so thời gian bằng tay mà quên TTL | OTP hết hạn vẫn dùng được |
| A-11 | Không xóa OTP khi đã khóa | Lần thứ 6 nhập đúng vẫn thành công → giới hạn vô nghĩa |
| B-0 | Không bỏ trường rỗng hoặc không sắp xếp | Mọi IPN thành `97` |
| B-2 | Không kiểm trạng thái | IPN gửi lại tạo **hai** `PaymentCompletedEvent` → Booking xác nhận hai lần, voucher bị trừ hai lần (liên hệ đề 9) |
| B-3 | So chữ ký bằng `equals` | Kết quả đúng nhưng hở **timing attack**. Source đúng là đã dùng `MessageDigest.isEqual` |
| B-4 | So `vnp_Amount` với `amount` (quên × 100) | Mọi IPN thành `04` |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm C2.5)** *"Thanh toán xong mà webhook không về thì đơn ở trạng thái nào?"* Payment ở `PENDING`, đơn ở `PAYMENT_PENDING`. `rollbackBooking` thấy còn payment chưa đối soát nên **giữ ghế** (đề 14). Dự án **chưa** gọi QUERYDR để chủ động hỏi VNPay (báo cáo 7.3).
2. Vì sao Return URL không đủ? (Đi qua trình duyệt nên người dùng sửa được hoặc đóng tab; IPN là server gọi server.)
3. **Điểm yếu thật:** `PaymentController.vnpayIpn` trả `"97"` cho **mọi** `BusinessException`: không tìm thấy đơn, sai số tiền, sai merchant đều thành "sai chữ ký". IPN gửi lại trả `"00"` chứ không phải `"02"`. VNPay dựa vào `RspCode` để quyết định có gửi lại IPN hay không.
4. **Điểm yếu thật – OTP:**
   - `generateOTP()` dùng `new Random().nextInt(999999)`, không phải `SecureRandom`, nên **không bao giờ sinh ra `999999`**.
   - Không giới hạn số lần nhập sai.
   - `storedOtp.equals(...)` không so hằng thời gian.
5. Vì sao OTP gửi qua **Kafka** (`notification.send`) mà không gọi Brevo trực tiếp? (Không chặn request vì chờ email; Notification lỗi thì sự kiện còn nằm trong Kafka.) Nhưng `kafkaTemplate.send` gọi trực tiếp thì đây chính là dual-write (đề 12).
6. HMAC khác hash thường (SHA-512) ở đâu? Vì sao phải sắp xếp tên trường trước khi ký?
