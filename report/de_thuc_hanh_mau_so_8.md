# ĐỀ THỰC HÀNH TẠI CHỖ – ĐỀ SỐ 8 (mẫu tự luyện)

| | |
|---|---|
| **Dành cho** | Nhóm 6 – CineMatrix |
| **Công nghệ** | Spring Boot 4.1.1 (Java 17) |
| **Đề tài** | Hệ thống đặt vé xem phim – MarketingService |
| **Thời gian** | 45 phút \| Chỉ dùng mã nguồn và báo cáo của chính nhóm |

---

## 1. Đề bài

**Mục tiêu:** Mở rộng API tra cứu voucher khả dụng đã xây dựng:
`GET /api/v1/marketings/promotions/available`.

Hiện API chỉ lọc theo hạng thành viên (`tier`) và tổng tiền (`totalAmount`). API chưa biết người gọi là ai, nên vẫn trả về những voucher mà người dùng **đã dùng hết lượt**. Nó cũng trả về những voucher **đã hết lượt toàn hệ thống** nhưng vẫn còn `isActive = true`. Nhiệm vụ là chỉnh API để đáp ứng thêm 2 tiêu chí.

**Các bước thực hiện:**

1. Nếu request có JWT hợp lệ, lấy `sub` làm `userId`. Loại các voucher mà số lần người này đã dùng (bảng `promotion_usage`) **≥ `maxUsesPerUser`**.
2. Loại voucher có `usageLimit = 0`. `usageLimit = null` nghĩa là không giới hạn, nên vẫn giữ lại.
3. Giữ nguyên các yêu cầu cũ:
   - lọc theo `tier` và `minOrderValue`;
   - sắp xếp theo `discountValue` giảm dần;
   - **không có JWT vẫn gọi được** (endpoint vẫn `permitAll`). Khi đó bỏ qua bước 1.

---

## 2. Dữ liệu đầu vào (Input)

Người đăng nhập là **Khanh** (`sub = user_k`), hạng **SILVER**.

**Bảng `promotion`** (tất cả `isActive = true`, đang trong thời hạn):

| code | applicableTier | minOrderValue | discountValue | usageLimit | maxUsesPerUser |
|---|---|---|---|---|---|
| WELCOME10 | ALL | 0 | 10 | 100 | 1 |
| SILVER20 | SILVER | 100000 | 20 | 50 | 1 |
| GOLD30 | GOLD | 0 | 30 | 20 | 1 |
| FLASH50 | ALL | 0 | 50 | **0** | 1 |
| WEEKEND15 | MEMBER | 150000 | 15 | **null** | 3 |

**Bảng `promotion_usage`** của `user_k`: đã dùng **SILVER20 × 1** và **WEEKEND15 × 2**.

```http
GET /api/v1/marketings/promotions/available?totalAmount=200000&tier=SILVER
Authorization: Bearer <JWT của user_k>
```

---

## 3. Yêu cầu kết quả (Output)

Mảng `data` chỉ gồm **2 voucher**, theo đúng thứ tự:

- **WEEKEND15**: được giữ vì hạng MEMBER ≤ SILVER, đơn đủ 150000 và Khanh mới dùng 2/3 lượt.
- **WELCOME10**: được giữ vì áp dụng cho mọi hạng và Khanh chưa dùng lần nào.

Các voucher bị loại:

- **SILVER20**: Khanh đã dùng 1/1 lượt.
- **FLASH50**: `usageLimit = 0`, dù voucher vẫn `isActive`.
- **GOLD30**: hạng SILVER không đủ (yêu cầu cũ).

Kết quả cần nhìn thấy (ví dụ):

```json
{ "status": 200, "data": [ { "code": "WEEKEND15" }, { "code": "WELCOME10" } ] }
```

Gọi lại cùng request **không kèm JWT**: kết quả gồm **SILVER20, WEEKEND15, WELCOME10**. FLASH50 vẫn bị loại vì `usageLimit = 0`.

---

## 4. Tham chiếu

- `marketingservice/.../controller/PromotionController.java`: hàm `getAvailablePromotions`.
- `marketingservice/.../service/impl/PromotionServiceImpl.java`.
- `marketingservice/.../repository/PromotionRepository.java`: hàm `findAvailablePromotions`.
- `marketingservice/.../repository/PromotionUsageRepository.java`.
- `marketingservice/.../config/SecurityConfig.java`: endpoint `/available` đang `permitAll`.
- Entity `Promotion` (`usageLimit`, `maxUsesPerUser`) và `PromotionUsage`.

> **Quy định**
> Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm.
> Làm trên mã nguồn đã nộp; không tạo dự án mới.
> Xong thì chạy với dữ liệu mục 2 cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV ghi:** ☐ ĐẠT  ☐ KHÔNG ĐẠT  Giảng viên ký: ____________

---
---

## Phụ lục cho người ôn tập (không phát cho sinh viên)

### Gợi ý hướng làm
1. **Controller:** thêm tham số `@AuthenticationPrincipal Jwt jwt`. Tham số này nhận giá trị `null` khi không có token và truyền `jwt.getSubject()` xuống service.
   - Endpoint `permitAll` nhưng request có Bearer token thì resource server vẫn xác thực token đó. Token sai sẽ bị trả 401, không bị bỏ qua.
2. **Repository:** điều kiện mới trong JPQL:
   ```sql
   AND (p.usageLimit IS NULL OR p.usageLimit > 0)
   AND (:userId IS NULL OR
        (SELECT COUNT(u) FROM PromotionUsage u
          WHERE u.promotionId = p.id AND u.userId = :userId) < p.maxUsesPerUser)
   ```
   Cách khác là lọc trong service bằng `countByPromotionIdAndUserId`. Cách này gây N+1, nên giảng viên có thể hỏi vì sao không nên làm.
3. **Cache:** nếu thêm `@Cacheable` cho hàm này thì key phải có `userId`. Nếu không, user khác sẽ nhận nhầm kết quả.

### Câu hỏi phụ giảng viên có thể hỏi
- Vì sao `decrementUsageLimit` đã tự set `isActive = false` khi về 0 mà vẫn cần điều kiện `usageLimit > 0`? (Gợi ý: admin `PUT` cập nhật `usageLimit = 0` mà không đổi `isActive`.)
- Kết quả "khả dụng" có phải là bảo đảm dùng được khi thanh toán không? Hai người dùng đồng thời thì sao? (Liên hệ Redis Lua giữ lượt voucher và `k6-voucher-race-condition.js`.)
- Bộ dữ liệu khác giảng viên có thể thử: user hạng `MEMBER`, hoặc `totalAmount` bỏ trống, hoặc `tier=VIP` (`fromCode` ánh xạ thành GOLD).

### Các điểm yếu khác trong source có thể ra đề tương tự
| Đề | Chỗ cần sửa |
|---|---|
| Lọc đơn admin theo `cinemaId`/`userId`/khoảng tiền, giữ lọc `status`, `fromDate`, `toDate` cũ | `BookingFilterRequest`, `BookingSpecification` |
| `my-bookings` thêm lọc theo trạng thái, loại đơn `CANCELLED` mặc định | `BookingController.getMyBookings` |
| Tìm phim theo tên **hoặc** tên diễn viên, không phân biệt hoa thường, loại phim `ENDED` | Catalog: `MovieController` search / Elasticsearch |
| Không cho hủy đơn khi suất chiếu còn < 30 phút | `BookingServiceImpl.cancel` |
| Không cho tạo voucher có `validTo < validFrom` hoặc `PERCENT` > 100 | `PromotionCreateRequest` + service |
