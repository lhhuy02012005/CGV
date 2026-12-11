<!--ENV: MovieGenreServiceImpl, Repository (MovieGenreId khóa kép), GlobalExceptionHandler và PostgreSQL (đếm câu SQL) được rút gọn thành hàm tĩnh/danh sách giả.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 21 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Mở rộng bài Hands-on Lab (Phụ lục F) từ bảng `genres` sang **quan hệ nhiều–nhiều phim ↔ thể loại** (`movie_genres`, khóa kép `MovieGenreId`), theo `MovieGenreServiceImpl` / `MovieGenreController` (`/movie-genres`):
- Gán thể loại cho phim **theo đúng thứ tự kiểm tra** trong source.
- Bỏ thể loại khỏi phim.
- Liệt kê thể loại của một phim.

1. **TODO 1 – createMovieGenre:**
   - Thiếu id → 400.
   - Thứ tự trong source: cặp đã có → 409; phim không có → 404; thể loại không có → 404.
   - Lưu xong trả `MovieGenreResponse`.
2. **TODO 2a – deleteMovieGenre:** cặp không tồn tại → 404.
3. **TODO 2b – getGenresByMovieId:** phim không có → 404; phim chưa gán thể loại → danh sách rỗng.
4. **TODO 3 – toResponse:** 400/404/409 trả message; còn lại → 500 "Lỗi hệ thống".
5. Chạy chương trình và đối chiếu 12 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

- Phim **M1**, **M2**.
- Thể loại 1 *Hành Động*, 2 *Hài*, 3 *Kinh Dị*.
- M1 đã gán sẵn *Kinh Dị*.

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** tối ưu truy vấn, khử N+1 bằng nạp theo lô (`IN`) và **đo bằng số câu SQL**.

Báo cáo (Mục 3.1) ghi:
- *"Tải lười quan hệ có thể gây N+1 khi duyệt danh sách cha rồi truy cập riêng từng tập con."*
- *"Báo cáo không đưa số câu SQL trước/sau khi chưa có output đo tương ứng."*

Phần này đo đúng chỗ còn thiếu đó: liệt kê phim kèm thể loại.

Hãy viết `listMoviesWithGenres`:
- 1 câu lấy phim.
- Chia id phim thành các lô 3 phần tử (như `hibernate.default_batch_fetch_size` / `@BatchSize`), mỗi lô **một** câu `IN`.
- Ghép kết quả giữ đúng thứ tự phim.
- Không có phim thì **không** được sinh câu `IN ()`.

Lưu ý: mỗi lời gọi repository giả được ghi vào `sqlLog` như một câu SQL; không phải PostgreSQL thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 4 dòng.
1. Cách cũ: **8** câu SQL (1 + 7).
2. Nạp theo lô: **4** câu (1 + ⌈7/3⌉).
3. Hai cách cho kết quả **giống hệt** (`true`), liệt kê các câu `IN`.
4. Không có phim: 1 câu, không lỗi.

```text
{{B_OUT}}
```

{{FOOTER}}