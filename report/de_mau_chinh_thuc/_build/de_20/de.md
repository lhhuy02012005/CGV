<!--ENV: GenreServiceImpl.deleteGenre, ArticleServiceImpl.createArticle/updateArticle, SlugUtils, GlobalExceptionHandler và bảng articles (UNIQUE slug) được rút gọn thành hàm tĩnh/lớp giả.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 20 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Mở rộng bài Hands-on Lab (Phụ lục F) với `SlugUtils`:
- **Xóa thể loại** không được làm mồ côi phim đang dùng thể loại đó.
- **Slug duy nhất cho bài viết**: trùng thì thêm hậu tố `-2`, `-3`… như `SlugUtils.generateUniqueSlug`, dùng trong `ArticleServiceImpl`.
- Khi **sửa** bài viết, slug của **chính bài đó** không bị tính là trùng (`existsBySlugAndIdNot`).

1. **TODO 1 – generateUniqueSlug:** thử slug gốc, rồi `-2`, `-3`… tới khi chưa ai dùng.
2. **TODO 2a – deleteGenre:**
   - Thứ tự trong source: đang có phim dùng → 409; không tồn tại → 404.
   - Xóa xong trả thông báo.
3. **TODO 2b – createArticle / updateArticle:**
   - Tiêu đề rỗng → 400; bài không tồn tại → 404.
   - Tạo bài: kiểm trùng bằng `existsBySlug`.
   - Sửa bài: kiểm trùng bằng `existsBySlugAndIdNot`.
4. **TODO 3 – toResponse:** 400/404/409 trả message; còn lại → 500 "Lỗi hệ thống".
5. Chạy chương trình và đối chiếu 12 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

- Thể loại: 1 *Hành Động* (phim **M1 đang dùng**), 2 *Hài*.
- Bài viết: 1 *Review Dune* (`review-dune`).
- `toSlug` đã viết sẵn.

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** xử lý race condition kiểu kiểm tra rồi mới ghi. Ràng buộc `UNIQUE` của DB là chốt cuối, ứng dụng bắt lỗi 23505 để **sinh lại slug và thử lại**.

Báo cáo (Mục 3.2) ghi: *"Để xử lý hai yêu cầu đồng thời cùng vượt qua bước đọc đó, bảng … đặt ràng buộc UNIQUE"*. `generateUniqueSlug` cũng là một bước **đọc** (`existsBySlug`). Hai quản trị viên cùng tạo bài "Review Dune" có thể cùng nhận `review-dune-2`, và bảng `articles` (`slug … NOT NULL UNIQUE`) sẽ chặn người thứ hai.

Hãy viết `createArticleWithRetry`:
- Gặp 23505 → sinh slug mới (lúc này slug kia đã có trong DB) rồi thử lại, tối đa 3 lần.
- Hết lượt → 409.
- Lỗi khác (23503) → ném lại nguyên ngoại lệ.

Lưu ý: `steal` mô phỏng một request khác chèn đúng slug ta vừa chọn ngay trước khi ta lưu. Không phải chạy đồng thời thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 4 dòng.
1. Không tranh chấp → `review-dune-2` sau 1 lần.
2. Bị chiếm 1 lần → `review-dune-4` sau 2 lần (request kia đã lấy `-3`).
3. Bị chiếm liên tục → 409 sau 3 lần.
4. Lỗi 23503 → ném lại sau 1 lần.

```text
{{B_OUT}}
```

{{FOOTER}}