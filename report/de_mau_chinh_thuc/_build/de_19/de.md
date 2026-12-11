<!--ENV: GenreServiceImpl, GenreRepository, SlugUtils, GlobalExceptionHandler và cache Redis "genres:all" được rút gọn thành hàm tĩnh; Redis thay bằng `TreeMap` có TTL theo đồng hồ giả.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 19 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Mở rộng bài Hands-on Lab "REST Controller & Service" (Phụ lục F) sang chức năng **xem và sửa thể loại phim**:
- `GenreServiceImpl.getGenreById` và `updateGenre`.
- Quy tắc trùng tên/slug phải **bỏ qua chính bản ghi đang sửa** (`...AndIdNot`).
- Cập nhật entity **không cần gọi `save()`** (Hibernate dirty checking).
- `GlobalExceptionHandler` ánh xạ 400/404/409.

1. **TODO 1 – getGenreById:** không tìm thấy → `EntityNotFoundException` (404).
2. **TODO 2 – updateGenre:** kiểm theo thứ tự trong source:
   1. tìm genre (404);
   2. tên rỗng → 400;
   3. tên trùng thể loại **khác** (không phân biệt hoa thường) → 409;
   4. slug trùng thể loại **khác** → 409;
   5. gán `name` và `slug` vào chính đối tượng đã tìm, **không** gọi `save()`.
3. **TODO 3 – toResponse:** `IllegalArgumentException` → 400; `EntityNotFoundException` → 404; `ResourceConflictException` → 409; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 10 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Kho thể loại: 1 *Hành Động* (`hanh-dong`), 2 *Khoa Học Viễn Tưởng* (`khoa-hoc-vien-tuong`), 3 *Hài* (`hai`). `SlugUtils.toSlug` đã viết sẵn.

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** cache danh sách có phân trang. Khóa cache phải gồm **đủ** tham số truy vấn, và sửa dữ liệu thì xóa **toàn bộ vùng** cache.

Báo cáo (Mục 3.4) ghi: *"các danh sách phim theo trạng thái dùng khóa gồm trang, kích thước và thứ tự sắp xếp để không trả nhầm trang"*. `GenreServiceImpl` làm y như vậy:
- `@Cacheable(value = "genres:all", key = "#pageable.pageNumber + '-' + #pageable.pageSize + '-' + #pageable.sort.toString()")`.
- `@CacheEvict(value = "genres:all", allEntries = true)` khi tạo, sửa, xóa.
- `RedisConfig` đặt TTL 24 giờ.

Hãy viết:
- `getAllGenres` (cache-aside với khóa đủ 3 phần).
- `updateGenre` (ghi DB rồi xóa **mọi** khóa `genres:all::*`).

Lưu ý: đây là mô phỏng bằng `TreeMap` và đồng hồ giả. `dbQueries` đếm số lần truy vấn DB thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 7 dòng.
1. Đọc lần đầu → truy vấn DB.
2. Đọc lại → lấy từ cache.
3. Cùng trang nhưng sắp `DESC` → **khóa khác**, truy vấn DB, thứ tự ngược.
4. Trang 1 → truy vấn DB.
5. Sửa tên → **cả 3 khóa** bị xóa; đọc trang 1 thấy tên mới.
6. Trang 0 cũng được nạp lại.
7. Quá 24 giờ → nạp lại.

```text
{{B_OUT}}
```

{{FOOTER}}