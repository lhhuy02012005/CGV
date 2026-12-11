# Gợi ý chấm và vấn đáp – Đề số 19 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_19.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám bài Hands-on Lab và tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A | Tầng 1 lõi: tầng service + Spring Data JPA (derived query `existsByNameIgnoreCaseAndIdNot`, `existsBySlugAndIdNot`, entity được quản lý) | Phụ lục F (Genre, `SlugUtils`, 400/404/409), `GenreServiceImpl.updateGenre/getGenreById` |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `catalogservice/.../GlobalExceptionHandler` |
| B | Tầng 3 – C2.1 Cache và tối ưu truy vấn (khóa cache, vô hiệu hóa) | `@Cacheable("genres:all", key=...)`, `@CacheEvict(allEntries=true)`, `RedisConfig` (24 giờ), báo cáo 3.4 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-4 | Dùng `existsByNameIgnoreCase` (không có `IdNot`) | Đổi "Hành Động" thành "HÀNH ĐỘNG" bị 409 với **chính nó** |
| A-6 | Chỉ kiểm tên, không kiểm slug | "Hành-Động!" lọt qua, hai thể loại cùng slug `hanh-dong` |
| A-7 | Gọi `toSlug` trước khi kiểm tên rỗng | Thông điệp thành "Không thể tạo slug từ chuỗi rỗng" (vẫn 400 nhưng sai message) |
| A-9 | Tạo `new Genre(...)` rồi `save()` | `saveCalls=1`. Kết quả vẫn đúng, nhưng GV hỏi: vì sao source không gọi `save()`? |
| B-3 | Khóa thiếu `sort` | Dòng 3 trả thứ tự ASC (nhầm trang) và `dbQueries` không tăng |
| B-5 | Chỉ xóa một khóa (trang đang sửa) | Trang khác vẫn hiện "Hài" cũ |
| B-5 | Xóa cache **trước** khi ghi DB | Có cửa sổ để request khác nạp lại dữ liệu cũ vào cache. Hỏi thêm về race giữa đọc và ghi |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm Spring Boot, Phần F)** *"Bean này được tạo ra lúc nào và ai tạo?"* Hỏi riêng về `@Transactional` trên `updateGenre`: bỏ annotation đi thì dirty checking còn chạy không? (Không: entity không còn trong persistence context của một transaction, nên thay đổi không được flush.)
2. Dirty checking hoạt động thế nào? (Hibernate giữ bản chụp lúc nạp; khi flush thì so field rồi sinh `UPDATE`.)
3. Lab dùng Mockito để test `resolveByName`. Muốn test `updateGenre` không cần DB thì mock những gì? `verify(repository, never()).save(any())` có hợp lý ở đây không?
4. Vì sao `@CacheEvict(allEntries = true)` mà không xóa đúng khóa? (Danh sách có phân trang: sửa một bản ghi có thể làm đổi thứ tự ở **mọi** trang.)
5. Sắp xếp theo tên tiếng Việt: dòng B-5 xếp "Âm Nhạc" **sau** "Kinh Dị" vì so theo mã Unicode. PostgreSQL thì phụ thuộc collation. Sửa thế nào? (`Collator` tiếng Việt, hoặc collation `vi-VN-x-icu`.)
6. Cache trả `PageResponse` có thể gặp lỗi gì khi deserialize từ Redis? (Kiểu generic, cấu hình `ObjectMapper` cho Redis.)
