# Gợi ý chấm và vấn đáp – Đề số 9 (đọc SAU khi tự giải)

Lời giải mẫu nằm trong `dap_an/`. Cả hai file đã được biên dịch và chạy bằng JDK 25 (`javac -encoding UTF-8`), output khớp đúng `DE_SO_9.md`. Khung mã trong `de/` biên dịch được và khi chưa làm thì in `null`.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Mục trong tài liệu | Bám vào source/báo cáo |
|---|---|---|---|
| A – TODO 1, 2 | Tầng 1 – BẮT BUỘC LÕI của Spring Boot | REST controller **và tầng service**; Spring Data JPA (Repository, `Optional`) | `SlugUtils`, `GenreServiceImpl.createGenre`, lab Phụ lục F |
| A – TODO 3 | Tầng 1 – CHỌN THÊM | Exception handler toàn cục | `catalogservice/.../GlobalExceptionHandler` |
| B | Tầng 3 – C2.2 Xử lý nền và hàng đợi | Tính lũy đẳng, hàng đợi thư chết | `BookingConfirmedConsumer`, `promotion_usage.booking_id UNIQUE`, báo cáo Mục 5.2 |

## Bẫy hay gặp ở Phần A
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| 1 | Quên `trim` | Slug vẫn đúng nhờ bước bỏ `-` ở hai đầu. GV hỏi: bỏ `trim` đi có sao không? |
| 2 | Thay từng khoảng trắng bằng `-` (`replace(" ", "-")`) | `khoa---hoc-vien-tuong!`, không tìm thấy → 404 |
| 3 | Không kiểm tra rỗng trước khi gọi repo | Fake repo ném `IllegalStateException` → 500 thay vì 400 (giống `verifyNoInteractions` trong lab) |
| 4 | Không kiểm tra kết quả rỗng sau khi chuẩn hóa | Gọi repo với slug `""` → 500 |
| 6 | Chỉ bỏ dấu bằng NFD, quên `đ` | `oi-thuong` (`đ` không phải ký tự + dấu nên NFD không tách) |
| 7 | So tên bằng `equals` | Không phát hiện trùng → đi tiếp xuống bước slug → 409 nhưng **sai message** |
| 9 | Trả `t.getMessage()` | Lộ chuỗi kết nối `jdbc:postgresql://…` |

## Bẫy hay gặp ở Phần B
- **Trừ lượt trước khi lưu** (đúng như thứ tự dễ viết): dòng 3 thành `usageLimit=8`, tức race làm trừ hai lần.
- Chỉ kiểm tra `e.getCause() instanceof SQLException`: SQLException nằm ở tầng thứ hai, nên dòng 3 rơi vào nhánh ném lại.
- Ack cả khi lỗi 23503: dòng 5 thành `ack=5`. Offset bị commit nên sự kiện **mất luôn**, không vào DLT.

## Câu hỏi vấn đáp gợi ý
1. **(Câu hỏi tự kiểm của Spring Boot, Phần F)** `GenreServiceImpl` được tạo lúc nào và ai tạo? Nếu Controller tự `new GenreServiceImpl(...)` thì mất gì? Gợi ý: không được tiêm dependency, mất proxy `@Transactional(readOnly = true)` và `@CacheEvict("genres:all")`.
2. Vì sao lab đặt `toSlug` và kiểm tra trùng trong Service, không đặt trong Controller?
3. `createGenre` đã có `existsBySlug` thì còn cần `UNIQUE(slug)` trong DB không? Liên hệ ngay với Phần B: đây là cùng một bài toán kiểm tra trước rồi mới ghi.
4. **Điểm yếu thật trong source** `BookingConfirmedConsumer`: mọi lỗi đều bị `catch (Exception e)` bọc thành `BusinessException(BAD_REQUEST)`. Lỗi 23505 do race không được nhận diện là trùng, nên sự kiện bị giao lại và chỉ được ack ở lần sau (khi `exists` đã thấy bản ghi). Lần giao lại đó có trừ lượt hai lần không? Phân tích dựa trên việc `save` + `decrementUsageLimit` nằm cùng một `@Transactional`.
5. `decrementUsageLimit` có `WHERE usage_limit > 0`. Khi voucher hết lượt mà vẫn có đơn xác nhận thì sao? Nên giữ lượt ở bước nào? Liên hệ Redis giữ lượt voucher và `k6-voucher-race-condition.js`.
6. Header id sự kiện của Outbox có đủ để chống lặp không? Gợi ý: phải **lưu** id đã xử lý (dấu vết) trong cùng transaction với tác động nghiệp vụ.

## Dữ liệu GV có thể đưa thêm
```java
// Phần A
show("10 resolve 'ĐỜI   thường '", 200, () -> resolveByName("ĐỜI   thường "));     // 200 id=3 (sau dòng 6)
show("11 create '  '", 201, () -> createGenre("  "));                              // 400 chuỗi rỗng
show("12 resolve 'Phim 18+'", 200, () -> resolveByName("Phim 18+"));               // 404 slug: phim-18
// Phần B: voucher còn 1 lượt, hai đơn khác nhau
promotions.usageLimit.put("P1", 1); // BK5 -> APPLIED (0), BK6 -> APPLIED nhưng usageLimit giữ 0 -> hỏi: có đúng nghiệp vụ không?
```
