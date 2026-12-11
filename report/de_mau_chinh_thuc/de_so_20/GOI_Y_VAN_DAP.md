# Gợi ý chấm và vấn đáp – Đề số 20 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_20.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám bài Hands-on Lab và tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A | Tầng 1 lõi: tầng service + Spring Data JPA (`existsByIdGenreId`, `existsBySlug`, `existsBySlugAndIdNot`) | Phụ lục F (`SlugUtils`, Genre, 404/409), `GenreServiceImpl.deleteGenre`, `SlugUtils.generateUniqueSlug`, `ArticleServiceImpl.createArticle/updateArticle` |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `catalogservice/.../GlobalExceptionHandler` |
| B | Tầng 3 – C2 xử lý đồng thời (kiểm tra rồi ghi không an toàn; ràng buộc DB + thử lại) | `articles.slug UNIQUE` (Catalog V1), báo cáo 3.2 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-1 | Kiểm tồn tại trước kiểm phim đang dùng | Vẫn 409 ở đây. GV hỏi: xóa id 99 mà bảng `movie_genres` có rác `99` thì source trả gì? (409, không phải 404, do thứ tự kiểm tra) |
| A-5 | Hậu tố bắt đầu từ `-1`, hoặc không lặp | `review-dune-1` hoặc trùng `review-dune-2` |
| A-6 | Sửa bài dùng `existsBySlug` (không có `IdNot`) | Bài 1 tự trùng với chính nó → đổi thành `review-dune-4` |
| A-7 | Như trên | Bài 2 bị đổi sang một hậu tố mới (`-4` hoặc lớn hơn) thay vì giữ `review-dune-2` |
| A-10 | Không để `toSlug` ném lỗi khi kết quả rỗng | Lưu bài với slug rỗng |
| B-2 | Thử lại với **cùng** slug cũ | Đụng 23505 mãi → 409 sai |
| B-2 | Chỉ kiểm `e.getCause() instanceof SQLException` | SQLException ở tầng 2 → không nhận ra 23505 → ném lỗi |
| B-4 | Thử lại mọi lỗi | Lỗi khóa ngoại bị thử 3 lần vô ích rồi báo 409 sai nghĩa |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm lab, Thử thách 3)** Vì sao trùng slug là **409 nghiệp vụ** mà không phải 400 validation?
2. **Điểm yếu thật:** `createGenre`/`createArticle` chỉ kiểm tra rồi ghi, **không** bắt `DataIntegrityViolationException`. Khi hai request đua nhau, request thua sẽ được `GlobalExceptionHandler` của Catalog trả 409 *"Dữ liệu không hợp lệ hoặc đã tồn tại trên hệ thống!"*. Chấp nhận được không, hay nên thử lại như Phần B?
3. Thử lại trong **cùng** transaction có được không? (Với PostgreSQL, sau lỗi ràng buộc transaction bị đánh dấu hỏng, mọi câu lệnh sau đều lỗi `current transaction is aborted`. Phải thử lại ở **ngoài** transaction, hoặc dùng savepoint / `REQUIRES_NEW`.) Câu này phân biệt người hiểu sâu với người chép.
4. `generateUniqueSlug` gọi `existsBySlug` trong vòng lặp, mỗi vòng một câu SQL. Với 100 bài trùng tên thì sao? Cách tốt hơn: `SELECT slug FROM articles WHERE slug LIKE 'review-dune%'` một lần.
5. Xóa thể loại đang dùng: chọn 409 (chặn) hay xóa dây chuyền (`ON DELETE CASCADE` trên `movie_genres`)? Mỗi cách đánh đổi gì?
