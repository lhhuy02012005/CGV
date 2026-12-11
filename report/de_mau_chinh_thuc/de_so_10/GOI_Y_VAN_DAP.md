# Gợi ý chấm và vấn đáp – Đề số 10 (đọc SAU khi tự giải)

Lời giải mẫu nằm trong `dap_an/`. Cả hai file đã được biên dịch và chạy bằng JDK 25 (`javac -encoding UTF-8`), output khớp `DE_SO_10.md`. Dòng 1 của Phần B chạy 4 lần đều ra `success=3`. Khung mã trong `de/` biên dịch được và khi chưa làm thì in `null`/`0`.

**Bằng chứng harness bắt được lỗi bán lố:** lời giải viết `reserve` **không** bọc trong `eval` đã chạy thử 3 lần, cho `success=34/36/36` và `slots=-31/-33/-33`. Tức là voucher chỉ có 3 lượt mà phát cho khoảng 35 người.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Mục trong tài liệu | Bám vào source/báo cáo |
|---|---|---|---|
| A – TODO 1 | Tầng 1 – CHỌN THÊM | Bean Validation | `PromotionCreateRequest` (`@Pattern`, `@NotBlank`, `@Positive`, 2 × `@AssertTrue`) |
| A – TODO 2 | Tầng 1 – BẮT BUỘC LÕI | Tầng service + Spring Data JPA | `PromotionServiceImpl.createPromotion`, `PromotionGrpcServiceImpl` (đoạn tính `discount`) |
| A – TODO 3 | Tầng 1 – CHỌN THÊM | Exception handler toàn cục | `ErrorCode` trong CommonDTO (`DUPLICATE` → 409, `NOT_EXISTED` → 404) |
| B | Tầng 3 – C2.1/C2.2 (Redis, xử lý đồng thời), B2 Event-driven (bù trừ) | Thao tác nguyên tử, chống bán lố, bù trừ lũy đẳng | `voucher_reserve.lua`, `voucher_release.lua`, `k6-voucher-race-condition.js`, báo cáo 1.3 + 5.4 |

## Bẫy hay gặp ở Phần A
| Dòng | Lời giải sai | Kết quả sai |
|---|---|---|
| 1 | Quên `trim` tên, hoặc quên mặc định `minOrder = 0` | `name=  Hè rực rỡ  ` hoặc `minOrder=null` |
| 2 | Kiểm tra `existsByCode` **trước** khi chuyển sang chữ hoa | Tạo được `welcome10` → 201 |
| 3 | `throw` ngay ở lỗi đầu tiên | Chỉ còn `code: …`. Bean Validation thật gom **mọi** lỗi |
| 4 | Áp luật "≤ 100" cho mọi loại giảm giá | `FIX150` bị 400 |
| 6 | Quên chặn trần `maxDiscount` | `discount=45000` |
| 7 | `divide(100)` không đặt scale, hoặc dùng `RoundingMode.DOWN` | `12345.5` / `12345` |
| 9 | Quên chặn tiền giảm ≤ giá trị đơn | `finalAmount=-50` |
| 10 | Quên kiểm tra `active` | Vẫn tính giảm cho mã đã ngừng |
| 11 | Trả `t.getMessage()` | Lộ `redis://10.0.0.9:6379` |

## Bẫy hay gặp ở Phần B
- Không bọc trong `eval` thì bán lố (đã chứng minh ở trên).
- Bọc **từng lệnh** trong một `eval` riêng thì vẫn sai: giữa hai lần `eval` luồng khác vẫn chen vào. Phải là **một** script cho cả chuỗi kiểm tra rồi ghi.
- Quên khởi tạo key số lượt từ `initialSlotsIfAbsent` thì gặp `NullPointerException` khi unbox.
- Dùng `ConcurrentHashMap` rồi cho rằng "đã an toàn luồng": từng lệnh an toàn, **chuỗi lệnh** thì không.

## Câu hỏi vấn đáp gợi ý
1. **(Câu hỏi tự kiểm Tầng 1)** `@Valid` + `@AssertTrue` chạy ở đâu trong luồng request: trước hay sau khi vào Service? Lỗi trả về lớp ngoại lệ nào? (`MethodArgumentNotValidException`, chạy trước Controller method.)
2. Vì sao tiền dùng `BigDecimal`, không dùng `double`? `0.1 + 0.2` ra bao nhiêu?
3. Vì sao Lua chạy nguyên tử trong Redis? (Redis xử lý lệnh trên một luồng chính, script chạy trọn không xen lệnh.) Khi nào cách này **không** đủ? (Redis Cluster với key khác slot. Đó là lý do key có hash tag `{promo:ID}`, để hai key của cùng một voucher rơi vào cùng slot.)
4. **Điểm yếu thật trong source – lộ lỗi:** nhánh `catch` của `PromotionGrpcServiceImpl` trả `"Lỗi hệ thống khi kiểm tra khuyến mãi: " + e.getMessage()` về Booking, ngược với quy tắc của TODO 3.
5. **Điểm yếu thật – rò lượt:** `voucher_reserve.lua` chỉ đặt `EXPIRE` cho key người dùng, còn key số lượt bị trừ vĩnh viễn. Nếu bước bù trừ `release` không chạy (báo cáo 5.4: *"client trả voucher giữ ngoại lệ ở mức log"*) hoặc chạy sau khi key người dùng đã hết TTL 900 giây, thì lượt đó **mất luôn** trên Redis. Sửa thế nào? Gợi ý: lưu phiên giữ có hạn và có job hoàn lượt, hoặc đối soát định kỳ với DB.
6. **Điểm yếu thật – trừ lượt hai lần khi khởi tạo lại:** `initialSlots = usageLimit - countByPromotionId(...)`, trong khi `BookingConfirmedConsumer` cũng đã giảm `usageLimit` mỗi lần dùng. Nếu key Redis bị mất (restart, eviction), số lượt khởi tạo lại bị trừ hai lần. Ví dụ: `usageLimit` 10, đã dùng 3 → DB còn `usageLimit=7` → `initialSlots = 7 - 3 = 4` (đúng ra là 7).
7. Vì sao `release` phải lũy đẳng (dòng 4–5)? Bước bù trừ của Saga có thể bị gọi nhiều lần: PaymentFailedEvent và `BookingTimeoutScheduler` cùng gọi `rollbackBooking`.

## Dữ liệu GV có thể đưa thêm
```java
// Phần A
show("12 WELCOME10 đơn 5", 200, () -> computeDiscount("WELCOME10", bd("5")));          // 5*10/100 = 0.5 -> HALF_UP = 1 -> Quote[discount=1, finalAmount=4]
show("13 tạo code dài 51 ký tự", 201, () -> createPromotion(new PromotionCreateRequest("A".repeat(51), "x", DiscountType.FIXED, bd("1"), null, null, from, to))); // 400 code
show("14 tạo PERCENT đúng 100", 201, () -> createPromotion(new PromotionCreateRequest("FREE", "Miễn phí", DiscountType.PERCENT, bd("100"), null, null, from, to))); // 201
show("15 tạo validFrom == validTo", 201, () -> createPromotion(new PromotionCreateRequest("SAME", "x", DiscountType.FIXED, bd("1"), null, null, from, from))); // 400 validFrom
// Phần B: maxUsesPerUser = 2 -> user giữ được 2 lần, lần 3 mới -2
```
