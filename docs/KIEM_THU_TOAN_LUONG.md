# Kết quả kiểm thử toàn luồng (05/12/2026)

Chạy trên một máy Windows 11 (16 luồng CPU, 16 GB RAM; Docker Desktop cấp 6 CPU / 12,5 GB), toàn bộ stack `docker-compose-dev.yml`, FE người dùng và FE admin chạy dev server. Mỗi mục ghi đúng những gì đã quan sát; mục nào chưa làm được ghi rõ lý do.

## 1. Luồng đặt vé và thanh toán VNPay

Thanh toán thật trên VNPay sandbox với merchant của nhóm (`3DGV00B5`), thẻ test NCB do VNPay công bố:

| Bước | Kết quả |
| --- | --- |
| Đặt vé (Đấu Trường Sinh Tử, Vincom Đồng Khởi, 17:30 05/12, ghế A5, 110.000đ) | Đơn `PAYMENT_PENDING`, chuyển sang trang VNPay sandbox |
| Thanh toán thẻ NCB + OTP trên VNPay sandbox | VNPay trả về mã 00, mã giao dịch VNPay 15759903; FE hiện "Vé Đã Xác Nhận!" kèm QR |
| Kiểm tra chữ ký Return URL thật | Đạt, Payment `SUCCESS` (sau khi sửa lỗi `vnp_CurrCode` bên dưới) |
| CDC Debezium → Kafka → BookingService | Booking `CONFIRMED` sau ≈0,9 giây, `BookingConfirmedEvent` được ghi vào outbox |
| Return URL bị gọi lại lần hai | Bỏ qua ("đã được xử lý trước đó"), không phát hành vé trùng |
| Email vé có QR | **Không gửi được**: `BREVO_API_KEY` để trống ở môi trường local (NotificationService log `brevo.ApiException`) |
| Soát vé ở FE admin (nhập mã thủ công) | Thành công, vé chuyển `USED`; quét lại bị chặn: "đã được soát vé vào phòng chiếu lúc 08:01 05/12/2026 bởi superadmin…" |
| Quét QR bằng camera | Không thử được trong trình duyệt tự động (bị chặn camera) |

Merchant mẫu `CGVTEST1` trong `docker-compose-dev.yml` và một merchant mới đăng ký đều bị VNPay báo mã 71 (website chưa được phê duyệt): VNPay trả 71 trước cả bước kiểm tra chữ ký, còn mã không tồn tại thì trả 72. Chạy local cần đặt `VNPAY_TMNCODE`/`VNPAY_SECRECTKEY` của merchant đã kích hoạt.

**Lỗi tìm thấy và đã sửa**
- PaymentService từ chối mọi callback thật của VNPay vì bắt buộc có `vnp_CurrCode`, trong khi VNPay không gửi tham số này về Return URL/IPN. Đã sửa: chỉ từ chối khi tham số có mặt mà khác `VND` (test `realVnpayCallbackWithoutCurrencyCodeIsAccepted`).
- Đơn có giao dịch VNPay `PENDING` không bao giờ nhận callback (khách đóng trang VNPay, chạy local không có IPN) giữ ghế vĩnh viễn và khóa khách khỏi mọi suất chiếu khác. Đã thêm job tự đối soát (`StalePaymentReconcileJob`, 5 phút/lần): giao dịch quá hạn thanh toán + 2 phút mà VNPay xác nhận chưa thanh toán (mã 91, hoặc trạng thái 01/02) thì chuyển `FAILED` để BookingService nhả ghế. Giao dịch VNPay báo đã thanh toán, giao dịch đảo (04) hay nghi gian lận (07) vẫn giữ `PENDING` cho admin xử lý.

## 2. Đối soát và hoàn tiền

| Bước | Kết quả |
| --- | --- |
| Admin bấm "Đối soát" trên giao dịch vừa thanh toán thật | VNPay trả **99 "Unexpected error"**; hệ thống ghi log `RECONCILE MISMATCH`, không đổi trạng thái giao dịch |
| Khách gửi yêu cầu hủy vé | Đơn hiện "Đang chờ rạp xử lý"; bộ lọc `REFUND_REQUESTED` ở admin thấy đơn |
| Admin "Hoàn" | VNPay trả 99: hệ thống ghi log `REFUND FAILED - code 99`, giữ đơn `CONFIRMED` và giao dịch `SUCCESS` (đúng nhánh lỗi) |
| Admin "Từ chối" | Thành công, khách thấy lý do từ chối |

**API merchant (querydr/refund) của VNPay sandbox trả 99 cho mọi yêu cầu của merchant `3DGV00B5`**: kể cả mã giao dịch không tồn tại (lẽ ra 91) và chữ ký sai (lẽ ra 97); đã thử đổi IP, Content-Type, độ dài mã yêu cầu, ngày giao dịch ±2 giây. Yêu cầu đúng định dạng trong tài liệu VNPay (`/apis/docs/truy-van-hoan-tien/querydr&refund.html`), nên lỗi nằm phía VNPay (nhiều khả năng merchant chưa được mở API này). Đối soát và hoàn tiền thật chưa kiểm chứng được; cần liên hệ `hotrovnpay@vnpay.vn` hoặc thử trong Merchant Admin.

## 3. Lưu dữ liệu ở các form

| Form | Thao tác | Kết quả |
| --- | --- | --- |
| Sửa voucher (admin) | Giới hạn lượt dùng MEGASALE 2000 → 2001 → 2000 | `PUT` 200, dữ liệu lưu đúng |
| Sửa loại ghế (admin) | Phụ thu VIP 15.000 → 16.000 → 15.000 | `PATCH` 200 |
| Hồ sơ khách | Địa chỉ → Đà Nẵng → TP. Hồ Chí Minh | Lưu và hiện lại đúng sau khi tải lại |
| Đổi mật khẩu | Sai mật khẩu hiện tại; đổi sang mật khẩu tạm rồi đổi lại | Sai bị từ chối với thông báo rõ; hai lần đổi đều thành công |

## 4. Giao diện điện thoại (375 px)

Trang chủ, phim, rạp, khuyến mãi, hồ sơ, chọn ghế, thanh toán, vé của tôi, modal vé điện tử: không tràn ngang; menu di động hoạt động; thanh thanh toán dính đáy hoạt động.

Lỗi đã sửa ở FE người dùng: trang chi tiết phim rộng 711 px ở màn 375 px (cột lưới không co được) làm mất nút menu; đặt vé nhanh liệt kê cả ngày/suất đã qua.

## 5. Test tự động

`mvn -B -fae test` trên máy Windows:

| Module | Test | Lỗi | Ghi chú |
| --- | --- | --- | --- |
| commondto | 1 | 0 | |
| identityservice | 16 | 1 | `contextLoads` |
| catalogservice | 7 | 1 | `contextLoads` |
| bookingservice | 53 | 8 | `contextLoads` + 7 test SeatLock cần `redis-server` |
| paymentservice | 30 | 0 | |
| marketingservice | 12 | 1 | `contextLoads` |
| notificationservice | 2 | 1 | `contextLoads` |
| mediaservice | 3 | 0 | |

- Các `contextLoads` khởi động toàn bộ ứng dụng và cần PostgreSQL/Kafka/gRPC thật trên `localhost`. Máy thử có một PostgreSQL cài trực tiếp trên Windows chiếm cổng 5432 (trùng với container), nên test kết nối nhầm vào CSDL cũ. Đây là lỗi môi trường, không phải lỗi mã.
- `SeatLockLuaIntegrationTest` và `SeatLockHttpIntegrationTest` tự bật Redis riêng bằng `redis-server`, không có trên Windows. Chạy lại trong container Linux (`maven:3.9-eclipse-temurin-17` + `redis-server`): **7/7 đạt**.
  - 50 chủ khác nhau tranh một ghế bằng Lua thật: 1 thành công, 49 xung đột.
  - Qua HTTP controller + service + Redis thật: 1 HTTP 200, 49 HTTP 409; p95 677 ms, p99 708 ms.
  - Độ trễ một lần gọi Lua: trung bình 11,7 ms, p95 21,5 ms, p99 38,4 ms (500 mẫu).

```bash
docker run --rm -v "$PWD:/src" -v "$HOME/.m2:/root/.m2" -w /src maven:3.9-eclipse-temurin-17 bash -c \
  "apt-get update -qq && apt-get install -y -qq redis-server && mvn -B -pl bookingservice -am \
   -Dtest=SeatLockLuaIntegrationTest,SeatLockHttpIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false test"
```

## 6. k6: 1.000 tài khoản tranh một ghế

RUN_ID `20261204T181939Z-f17ccee9` (output trong `target/demo-runs/`), JAR BookingService trong container khớp bản build local (sha256 `dff1ab6b7c585c7a…`). 1.000 JWT của 1.000 tài khoản Keycloak tạm, đã xóa sau khi đo.

| Chỉ số | Giá trị |
| --- | --- |
| Request | 1.000 (1 lượt/VU, 1.000 VU) |
| Thành công / xung đột / bất thường | **1 / 999 / 0** |
| Chủ khóa trong Redis sau khi đo | Trùng `sub` của VU thắng (VU 264), TTL còn 231 s |
| http_req_duration | min 1.611 ms · trung vị 4.990 ms · p95 8.452 ms · p99 8.765 ms · max 9.030 ms |
| Thông lượng | 105,5 request/giây |
| Threshold k6 | Đạt, exit code 0 |

Độ trễ cao vì 1.000 VU bắn cùng lúc qua Kong và giải mã JWT trên một máy chạy cả hệ thống (k6 cũng chạy trong Docker cùng máy). Kết quả chứng minh tính đúng (chỉ một người giữ được ghế), không đại diện năng lực của môi trường triển khai thật.

Hai lỗi tương thích Windows đã sửa trong script: `k6-test-users.py` hết hạn token admin Keycloak (60 s) khi tạo 1.000 tài khoản, `demo.py load` gọi `os.getuid`/`os.sysconf` không có trên Windows.

## 7. Việc còn lại

- Đề nghị VNPay mở API querydr/refund cho merchant sandbox để thử đối soát và hoàn tiền thật; IPN cần URL public (khi deploy).
- Điền `BREVO_API_KEY` để thử email vé có QR.
- Lỗi nhỏ chưa sửa: phòng IMAX in "2D Digital" trên vé; banner phim sắp chiếu vẫn có nút "Đặt vé ngay"; yêu cầu hủy vé dùng hộp thoại `prompt` của trình duyệt; nút "Yêu cầu hủy vé" hiện lại sau khi bị từ chối.
