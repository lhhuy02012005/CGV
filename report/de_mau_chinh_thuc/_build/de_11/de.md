<!--ENV: MovieServiceImpl, GlobalExceptionHandler và proxy cache của Spring được rút gọn thành hàm tĩnh/lớp nhỏ, Redis thay bằng `HashMap` có TTL theo đồng hồ giả.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 11 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện chức năng **xem và sửa phim** của CatalogService:
- `MovieServiceImpl` tìm phim qua Repository (không có thì 404) và kiểm dữ liệu sửa phim theo đúng thứ tự.
- Trạng thái chiếu chỉ được đi **tiến** (COMING_SOON → NOW_SHOWING → ENDED).
- `GlobalExceptionHandler` trả 400/404/409/500 thống nhất, không lộ chi tiết lỗi hệ thống.

1. **TODO 1 – getMovieById:** id rỗng → 400; không tìm thấy → `EntityNotFoundException` (404).
2. **TODO 2a – updateMovie:**
   - Kiểm theo thứ tự: tên không rỗng; thời lượng > 0; ngày kết thúc không trước ngày phát hành.
   - Lưu tên đã `trim`, **giữ nguyên** `id` và `showingStatus`.
3. **TODO 2b – updateShowingStatus:**
   - Trùng trạng thái hiện tại → `IllegalStateException`.
   - Không phải bước kế tiếp (nhảy cóc hoặc đi lùi) → `IllegalStateException`.
4. **TODO 3 – toResponse:**
   - `IllegalArgumentException` → 400.
   - `EntityNotFoundException` → 404.
   - `IllegalStateException` → 409.
   - Còn lại → 500 "Lỗi hệ thống".
5. Chạy chương trình và đối chiếu 10 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Kho phim có sẵn:
- **M1** *Dune: Part Two* – 166 phút, phát hành 20/11/2026, kết thúc 31/12/2026, trạng thái `COMING_SOON`.
- **M2** *Inception* – trạng thái `ENDED`.

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** cache-aside bằng Redis với `@Cacheable`/`@CacheEvict`, giới hạn TTL và vô hiệu hóa khi dữ liệu đổi.

Báo cáo (Mục 3.4) ghi:
- *"@Cacheable trên getMovieById() dùng khóa ID"*.
- *"RedisCacheManager giới hạn TTL … chi tiết phim hai giờ"*.
- *"Các thao tác tạo/cập nhật phim có @CacheEvict xóa vùng cache phim"*.

Báo cáo cũng nhắc đây là cơ chế **proxy AOP** (Mục 2.4).

Hãy tự viết hai method của `CachingProxy`, mô phỏng proxy mà Spring sinh ra quanh `MovieServiceImpl`:
- `getMovieById`: đọc cache trước; trượt thì gọi bean thật rồi lưu với TTL. Bean thật ném ngoại lệ thì **không** lưu gì.
- `updateMovie`: gọi bean thật, **thành công rồi mới** xóa toàn bộ vùng `movies:detail` (`allEntries = true`).

Dòng 8 cho thấy giới hạn của proxy: gọi `this.getMovieById` bên trong bean thì **không** đi qua cache.

Lưu ý: đây là mô phỏng bằng `HashMap` và đồng hồ giả, không phải Redis thật. `dbReads` đếm số lần thật sự đọc DB.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 8 dòng.
- Lần đọc thứ 2 không chạm DB.
- Sửa xong đọc lại thấy tên mới.
- Sửa lỗi (M9) thì cache **vẫn còn** (`dbReads` không tăng).
- Quá TTL thì đọc lại DB.
- Phim không tồn tại thì đọc DB **cả hai lần** (lỗi không bị cache).
- Self-invocation đọc DB 2 lần.

```text
{{B_OUT}}
```

{{FOOTER}}