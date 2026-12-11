<!--ENV: Mockito/JUnit được thay bằng repository giả có ghi lời gọi và vài hàm assert; k6 + Kong + Redis được thay bằng 1.000 luồng Java gọi một server giả.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 22 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện **chặng kiểm chứng** của bài Hands-on Lab (Phụ lục F, Bước 5 và Thử thách 3): **tự viết 3 unit test** cho `GenreService`, không cần database, theo phong cách Mockito (`when`, `verify`, `verifyNoInteractions`, `never().save()`).

Harness ("JUnit runner", viết sẵn) chạy 3 test của bạn trên **bản đúng** và **3 bản cài lỗi** (kiểm thử đột biến). Test tốt phải **PASS với bản đúng** và **FAIL với bản lỗi tương ứng**. Một test rỗng thì PASS với mọi thứ, tức là không bắt được lỗi nào.

1. **TODO 1 – resolvesVietnameseNameToSlug:** `" Hành Động "` → slug `hanh-dong`, và repository **đã được gọi** với `findBySlug(hanh-dong)`.
2. **TODO 2 – blankNameStopsBeforeRepository:** tên toàn khoảng trắng → `IllegalArgumentException`, và repository **không bị chạm tới**.
3. **TODO 3 – duplicateNameIsBusinessConflict:** tên đã có → `ResourceConflictException` (409 nghiệp vụ, không phải 400), và **không gọi `save`**.
4. Chạy chương trình và đối chiếu 4 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Bốn bản cài đặt `GenreService`:

| Bản | Mô tả |
|---|---|
| ĐÚNG | Giống `GenreServiceImpl` + lab |
| BUG 1 | Tự "chuẩn hóa", không bỏ dấu |
| BUG 2 | Gọi repository trước khi kiểm tra đầu vào |
| BUG 3 | Lưu trước rồi mới kiểm tra trùng |

**Chỉ viết thân 3 hàm test.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** khẳng định thực nghiệm của báo cáo về giữ ghế khi tranh chấp: *1.000 request tranh một ghế → đúng 1 thành công, 999 xung đột*. Phải chứng minh bằng **hợp đồng phản hồi** chứ không chỉ đếm mã HTTP.

Báo cáo (Mục 7.2) ghi: *"HTTP 200 nhưng DTO rỗng. Lần đo đầu phát hiện response thiếu thuộc tính dù Redis đã có owner. Bổ sung Getter và kiểm tra cấu trúc JSON trong cả smoke/k6 giúp phát hiện lỗi hợp đồng; đếm status 200 riêng lẻ không đủ."* `docs/LOCAL_RUN_20261022.md` ghi lần chạy lỗi `20261022T032030Z-c0000f97` có `success=0, unexpected=1`.

Hãy viết:
- **`classify`**, đúng logic `k6/seat-lock-1000.js`:
  - HTTP 200 chỉ là `SUCCESS` khi DTO có đủ `showtimeId`, `seatIds` (đúng 1 ghế) và `expiresAt` ở tương lai.
  - 409 là `CONFLICT`.
  - Còn lại là `UNEXPECTED`.
- **`verify`**, đúng tiêu chí trong `scripts/demo.py`: số request, 1 thành công, n−1 xung đột, 0 bất thường, đúng 1 VU thắng, **chủ khóa Redis trùng VU thắng**, `0 < ttl ≤ 240`.

Lưu ý: 1.000 luồng Java gọi server giả, **không** phải k6/Kong/Redis thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 6 dòng.
1. Server đúng: `1/999/0`, `passed=true`.
2. Server lỗi DTO rỗng: `success=0, unexpected=1`, Redis **vẫn có chủ** nhưng `passed=false`, đúng như sự cố 22/10.
3. `expiresAt` đã qua → `UNEXPECTED`.
4. 502 → `UNEXPECTED`.
5. Hai người thắng → không đạt.
6. Khóa đã mất → không đạt.

```text
{{B_OUT}}
```

{{FOOTER}}