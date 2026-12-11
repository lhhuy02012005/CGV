<!--ENV: Spring Security (BearerTokenAuthenticationFilter, SecurityFilterChain, @PreAuthorize), CustomAuthoritiesConverter và Redis (có TTL theo đồng hồ giả) được rút gọn thành hàm tĩnh.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 24 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện **phân quyền** của BookingService theo `SecurityConfig` + `CustomAuthoritiesConverter` + `@PreAuthorize` trên `BookingController`:
- JWT do Keycloak phát có role trong `realm_access.roles`. Converter đổi role thành authority **giữ nguyên tên** (không thêm `ROLE_`).
- `SecurityFilterChain`: hai endpoint GET xem ghế và `PUBLIC_ENDPOINTS` là `permitAll`, còn lại `authenticated()`.
- `@PreAuthorize("hasAnyAuthority(...)")` cho các API admin.

1. **TODO 1 – convert:** đúng như `CustomAuthoritiesConverter`. Không có `realm_access` hoặc `roles` không phải `List` → rỗng.
2. **TODO 2 – evaluate:** `hasAnyAuthority`, `hasAuthority`, `hasRole` (Spring **tự thêm** `ROLE_`), `isAuthenticated()`.
3. **TODO 3 – authorize:** theo thứ tự:
   1. có token thì kiểm token **trước**: token lạ / hết hạn → 401, **kể cả endpoint công khai**;
   2. `permitAll`;
   3. chưa đăng nhập → 401;
   4. `@PreAuthorize` sai → **403**;
   5. còn lại → 200.
4. Chạy chương trình và đối chiếu 12 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

| Token | sub | realm_access.roles | Ghi chú |
|---|---|---|---|
| `t-admin` | admin-1 | SUPER_ADMIN, offline_access | |
| `t-staff` | staff-7 | TICKET_STAFF | |
| `t-user` | user_k | MEMBER_USER | |
| `t-old` | user_k | MEMBER_USER | **đã hết hạn** |
| `t-svc` | service-account | – | không có `realm_access` |

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** chống lạm dụng bằng Redis. Bộ đếm có cửa sổ trượt (TTL) và khóa phạt có thời hạn (cooldown).

Báo cáo (Mục 7.2) kể bài học: phiên giữ ghế cần TTL để *"giới hạn thời gian khóa khi ứng dụng dừng"*. `SeatLockServiceImpl` có thêm cơ chế phạt:
- Người dùng để **hết hạn giữ ghế 3 lần trong 1 giờ** bị khóa tính năng giữ ghế **15 phút**.
- Khóa Redis: `user:expired_count:<id>` có TTL 1 giờ, gia hạn mỗi lần tăng; `user:cooldown:<id>` có TTL 15 phút.
- Cờ `booking.seat-lock.cooldown-enabled` mặc định **tắt** (`application-dev.yml`).

Hãy viết:
- `reportExpiredLock`: bỏ qua khi tắt hoặc là khách; tăng bộ đếm và gia hạn 1 giờ; đủ 3 lần thì đặt cooldown, xóa bộ đếm và khóa `active_showtime`.
- Phần kiểm tra cooldown ở đầu `lockSeats`: còn TTL thì báo số phút **làm tròn lên**.

Lưu ý: Redis giả có TTL theo đồng hồ giả `now`.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 9 dòng.
- Tắt cờ thì không ghi gì.
- Lần thứ 3 → cooldown 900 giây, xóa bộ đếm và `active_showtime`.
- Giữ ghế bị chặn "15 phút", còn 30 giây vẫn báo "**1** phút", đủ 15 phút thì giữ được.
- 2 lần rồi chờ 61 phút → bộ đếm đã hết hạn, lần sau tính lại từ 1.
- `Guest` bị bỏ qua.

```text
{{B_OUT}}
```

{{FOOTER}}