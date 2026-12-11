# Gợi ý chấm và vấn đáp – Đề số 11 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_11.md` được script lấy trực tiếp từ việc chạy lời giải, nên luôn khớp.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A – TODO 1, 2 | Tầng 1 lõi: tầng service + Spring Data JPA (`findById` → `Optional`) | `MovieServiceImpl.getMovieById/updateMovie/updateMovieShowingStatus` |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `catalogservice/.../GlobalExceptionHandler` |
| B | Tầng 3 – C2.1 Cache và tối ưu truy vấn (cache-aside, vòng đời và vô hiệu hóa cache) | `@Cacheable("movies:detail")`, `@CacheEvict(allEntries = true)`, `RedisConfig` (TTL 2 giờ), báo cáo 3.4 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-4 | Tạo `Movie` mới nhưng quên giữ `showingStatus` | Trạng thái thành `null` |
| A-7 | So sánh `next != cur` mà không kiểm "bước kế tiếp" | Cho nhảy COMING_SOON → ENDED |
| A-9 | Không xét trường hợp trùng trạng thái | Thông báo sai |
| B-4 | Xóa cache **trước** khi gọi bean thật (tương đương `beforeInvocation = true`) | Sửa lỗi vẫn làm mất cache → `dbReads=3` ở dòng 4 |
| B-6/7 | Lưu "không tìm thấy" vào cache (ví dụ lưu `null`) | Dòng 7 không đọc DB nữa. Hỏi tiếp: Spring có cache `null` không? (có, trừ khi đặt `unless = "#result == null"` hoặc `disableCachingNullValues()`) |
| B-8 | Cho rằng self-invocation vẫn được cache | Không hiểu proxy |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm Tầng 3 – C2.1)** *"Sửa một sản phẩm xong, cache cũ xử lý thế nào?"* Trả lời bằng chính `@CacheEvict(allEntries = true)`. Vì sao xóa **cả vùng** mà không xóa đúng một key? (Còn danh sách `now-showing`/`coming-soon` dùng khóa trang.)
2. TTL 2 giờ có nghĩa gì nếu ai đó sửa thẳng DB (như script `seed-search-movies.sql` trong README)? README ghi: cache có thể còn dữ liệu cũ tới hết TTL, **không được** `FLUSHALL` vì Redis còn giữ khóa ghế.
3. Vì sao `@Cacheable` không chạy khi gọi `this.getMovieById()`? Liên hệ `ProxyTransactionTest`: cùng cơ chế proxy với `@Transactional`.
4. **Điểm yếu thật:** `ShowtimeServiceImpl` ném `IllegalStateException` (ví dụ "Không thể đổi phòng chiếu vì đã có … vé"), nhưng `GlobalExceptionHandler` của Catalog **không** có handler cho `IllegalStateException`, nên client nhận lỗi 500. TODO 3 của đề chính là cách sửa: ánh xạ sang 409.
5. Cache-aside khác write-through ở đâu? Khi hai request cùng đọc trượt cache (cache stampede) thì sao?
