# Gợi ý chấm và vấn đáp – Đề số 8 (không phát cho sinh viên)

Lời giải mẫu nằm trong `dap_an/`. Cả hai file đã được biên dịch và chạy bằng JDK 25 (`javac -encoding UTF-8`). Output in ra khớp đúng mục 3 và Phần B trong `DE_SO_8.md`.

## Bẫy hay gặp ở Phần A
| Dòng | Lời giải sai thường gặp | Hậu quả |
|---|---|---|
| 1 | Không `distinct()` | `seatIds=[S1, S2, S1]` |
| 2–3 | Vừa kiểm tra vừa ghi trong cùng một vòng lặp | S3 bị ghi cho B trước khi phát hiện S2 xung đột, nên dòng 3 in `owner(S3)=user_b` (ghi dở) |
| 4 | `remove` không so owner, hoặc ném lỗi khi nhả ghế người khác | Mất khóa của A, hoặc trả 409/400 |
| 6 | Kiểm tra giới hạn 8 ghế **trước** khi bỏ trùng | Dòng 1 vẫn đúng, nhưng GV có thể thử 9 phần tử có trùng (ví dụ 8 ghế + 1 trùng) để bắt lỗi |
| 8 | Trả `t.getMessage()` | Lộ `redis://10.0.0.5:6379` cho client |

## Bẫy hay gặp ở Phần B
- Chỉ kiểm tra `e.getCause() instanceof SQLException`. SQLException nằm ở tầng thứ 2 (DataIntegrityViolation → ConstraintViolation → SQLException), nên phải duyệt cả chuỗi nguyên nhân.
- Không hoàn tác claim đã lưu thì dòng 4 in `false`. Câu hỏi vấn đáp: trong source thật, ai làm việc hoàn tác này? Đáp án: `@Transactional` trên `createBooking`, nhờ proxy AOP (Chương 2.4).
- Bọc mọi lỗi thành `SeatConflictException` thì dòng 5 sai.

## Câu hỏi vấn đáp gợi ý
1. Vì sao `seat_lock.lua` phải tách thành 2 vòng (kiểm tra hết rồi mới ghi)? Nếu viết bằng Java với `GET` rồi `SET` riêng lẻ trên Redis thật thì sai ở đâu khi có 1.000 request cùng lúc (k6)?
2. Redis đã có khóa ghế, vậy cần thêm `UNIQUE` của SeatClaim để làm gì? Gợi ý: TTL 240 giây so với hạn thanh toán 10 phút.
3. **Điểm yếu thật trong source:** `GlobalExceptionHandler.handleDataIntegrityViolation` (BookingService) trả **409 "Dữ liệu xung đột"** cho **mọi** `DataIntegrityViolationException`, kể cả lỗi khóa ngoại hay NOT NULL. Phần B chính là cách sửa: chỉ `23505` mới là xung đột ghế.
4. `SeatLockServiceImpl.releaseSeats` dùng `redisTemplate.keys(pattern)`. Lệnh này có vấn đề gì khi Redis lớn? Gợi ý: `KEYS` là O(N) và chặn Redis; nên dùng `SCAN` hoặc Set chỉ mục.
5. Chặn `guest_` bằng tiền tố chuỗi thì có an toàn không, khi `userId` đã lấy từ `sub` của JWT? Giải thích vì sao `X-User-Id` không được cấp quyền.

## Dữ liệu GV có thể đưa thêm (Phần A)
```java
show("9 user_b giữ lại S2 sau khi A nhả", () -> lock("user_b", st, List.of("S2")));       // 200
show("10 user_a giữ lại S1,S1 của chính mình", () -> lock("user_a", st, List.of("S1","S1"))); // 200, seatIds=[S1]
show("11 userId rỗng", () -> lock("  ", st, List.of("S9")));                                // 401
show("12 9 phần tử nhưng chỉ 8 ghế khác nhau", () -> lock("user_d", st, List.of("D1","D2","D3","D4","D5","D6","D7","D8","D1"))); // 200
```
