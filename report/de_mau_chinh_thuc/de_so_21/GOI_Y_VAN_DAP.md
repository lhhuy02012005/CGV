# Gợi ý chấm và vấn đáp – Đề số 21 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_21.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám bài Hands-on Lab và tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A | Tầng 1 lõi: tầng service + Spring Data JPA (khóa kép `@EmbeddedId MovieGenreId`, `existsByIdMovieIdAndIdGenreId`, `existsById`) | Phụ lục F (cùng mảng Genre, 404/409), `MovieGenreServiceImpl`, `MovieGenreController` |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `catalogservice/.../GlobalExceptionHandler` |
| B | Tầng 3 – C2.1 Cache và **tối ưu truy vấn** (N+1, đọc kế hoạch thực thi, đo trước/sau) | Báo cáo 3.1 (fetch join, EntityGraph), test `BookingNPlusOneIntegrationTest` |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-2 | Kiểm phim tồn tại trước kiểm trùng | Kết quả vẫn 409 ở đây, nhưng sai thứ tự source. GV đổi dữ liệu là lộ ra |
| A-3 | Quên kiểm thể loại tồn tại | Lưu cặp `M1:9` với thể loại không có → lỗi khóa ngoại khi chạy thật (500) |
| A-5 | Không kiểm `null` | `NullPointerException` → 500 thay vì 400 |
| A-7 | Trả 404 khi phim chưa có thể loại | Sai: phim **có** tồn tại, chỉ là danh sách rỗng |
| A-10 | Xóa không kiểm tồn tại | Trả 200 cho thao tác không làm gì. Source trả 404 |
| B-2 | Gọi `findByMovieIdIn` cho từng phim | Vẫn 8 câu: chỉ đổi tên, chưa khử N+1 |
| B-2 | Gom **tất cả** id vào một câu `IN` | 2 câu: đúng kết quả nhưng sai yêu cầu lô 3. Hỏi: vì sao cần chia lô? (giới hạn tham số, kế hoạch thực thi, bộ nhớ) |
| B-3 | Dùng `HashMap` | Mất thứ tự phim → `false` hoặc thứ tự lộn |
| B-4 | Gọi `findByMovieIdIn(List.of())` | Lỗi `IN ()` |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm C2.1)** *"Trang 1 nhanh mà trang 500 chậm, vì sao?"* `OFFSET` lớn thì DB vẫn phải đọc qua các dòng bị bỏ qua. Cách khác: phân trang bằng con trỏ (keyset).
2. Ba cách khử N+1 trong JPA: **fetch join** (Listing 12, `findByIdWithDetails`), **`@EntityGraph`** (Listing 13), **batch fetch** (Phần B). Fetch join với `Pageable` gặp vấn đề gì? (Hibernate cảnh báo *HHH90003004*: phân trang trong bộ nhớ khi fetch collection.)
3. Muốn **chứng minh** số câu SQL như báo cáo yêu cầu thì đo thế nào trong Spring Boot? (`spring.jpa.properties.hibernate.generate_statistics=true`, `Statistics.getPrepareStatementCount()`, hoặc datasource-proxy. Xem `BookingNPlusOneIntegrationTest` đang làm gì.)
4. Vì sao `MovieGenre` dùng **khóa kép** `(movie_id, genre_id)` mà không dùng id tự tăng? Khóa kép đã chặn trùng ở DB, vậy kiểm tra `exists` ở service còn cần không? (Có, để trả thông điệp 409 rõ ràng; DB vẫn là chốt cuối khi có race, giống đề 20.)
5. Lỗi `LazyInitializationException` (dòng A-12) xảy ra khi nào? Liên hệ `open-in-view` và DTO.
