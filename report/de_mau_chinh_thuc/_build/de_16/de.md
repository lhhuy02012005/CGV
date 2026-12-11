<!--ENV: MovieSpecification.containsKeyword + phân trang, GlobalExceptionHandler, analyzer và truy vấn multi_match của Elasticsearch được rút gọn thành hàm tĩnh.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 16 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện **truy vấn dự phòng bằng SQL** mà `MovieServiceImpl.searchMovies` dùng khi Elasticsearch lỗi:
- `MovieSpecification.containsKeyword` (giống `LIKE %từ khóa%` trên tiêu đề, tên gốc, đạo diễn), cộng thêm lọc trạng thái chiếu.
- Phân trang theo `Pageable` của Spring Data (trang bắt đầu từ **0**) nhưng trả `PageResponse` cho client (trang bắt đầu từ **1**).

1. **TODO 1 – toPageable:**
   - Mặc định trang 1, cỡ 12.
   - Trang < 1 hoặc cỡ < 1 → 400. Cỡ > 50 thì dùng 50.
   - Đổi sang `pageIndex = page − 1`.
2. **TODO 2 – search:**
   - Từ khóa rỗng → không lọc. Ngược lại so khớp chứa chuỗi, không phân biệt hoa thường; trường `null` coi như không khớp.
   - Lọc thêm `status` nếu có.
   - Sắp `releaseDate` giảm dần, trùng thì `title` tăng dần.
   - Cắt trang; tính `totalPages = ⌈totalElements / pageSize⌉`.
3. **TODO 3 – toResponse:** `IllegalArgumentException` → 400; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 10 dòng kết quả. Dòng 9–10 cho thấy **giới hạn của LIKE**: gõ sai hoặc gõ không dấu thì không ra kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

7 phim:
- Ba phim của Christopher Nolan: *Inception* 2010, *Interstellar* 2014, *Oppenheimer* 2023.
- *Dune: Part Two* (NOW_SHOWING).
- *Người Nhện: Không Còn Nhà* (tên gốc *Spider-Man: No Way Home*).
- *Avengers: Doomsday* (đạo diễn `null`).
- *Mai*.

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** tìm kiếm nâng cao bằng Elasticsearch, gồm tìm không dấu, chịu lỗi gõ sai và xếp hạng theo trọng số trường.

Báo cáo (Mục 3.4) ghi: *"cấu hình phân tích từ dùng chữ thường, ASCII folding và edge n-gram cho tiêu đề. MovieSearchRepository.searchFuzzy() tìm nhiều trường: tiêu đề có trọng số cao hơn tên gốc, tóm tắt và đạo diễn; fuzziness: AUTO mở rộng truy vấn khi có sai khác ký tự."* README nêu ví dụ `keyword=Incepton` vẫn tìm ra.

Hãy viết hai hàm mô phỏng chỉ mục `movies`:
- `analyze`: analyzer `vietnamese_search_analyzer` (tokenizer standard, lowercase, asciifolding).
- `tokenMatches`:
  - `fuzziness: AUTO`: từ 1–2 ký tự không cho sai, 3–5 ký tự sai tối đa 1, trên 5 ký tự sai tối đa 2.
  - Riêng trường **title** có `edge_ngram` (min 2), nên gõ **phần đầu** của từ cũng khớp.

`searchFuzzy` (viết sẵn) cho điểm kiểu `best_fields` với trọng số `title^3, originalTitle^2, synopsis, director`.

Lưu ý: điểm ở đây là mô phỏng đơn giản (số từ khớp × trọng số), không phải BM25 thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 8 dòng.
1. Tách và gấp dấu đúng.
2. *Incepton* vẫn ra *Inception*.
3. Gõ không dấu vẫn khớp có dấu.
4. *aven* gợi ý *Avengers*.
5. Khớp ở tiêu đề (3 điểm) xếp trên khớp ở tóm tắt (1 điểm).
6. Tìm theo đạo diễn.
7. Fuzzy khớp rộng hơn mong muốn.
8. Từ 2 ký tự không được phép sai.

```text
{{B_OUT}}
```

{{FOOTER}}