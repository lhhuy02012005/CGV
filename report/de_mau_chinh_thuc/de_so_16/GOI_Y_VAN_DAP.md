# Gợi ý chấm và vấn đáp – Đề số 16 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_16.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A – TODO 1, 2 | Tầng 1 lõi: Spring Data JPA (`Specification`, `Pageable`, `PageResponse`) | `MovieSpecification.containsKeyword`, `MovieServiceImpl.searchMovies` (nhánh dự phòng), `PageResponse` (CommonDTO: `pageNumber = page.getNumber() + 1`) |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `catalogservice/.../GlobalExceptionHandler` |
| B | Tầng 3 – C2.4 Tìm kiếm nâng cao (vì sao LIKE không đủ, tách từ tiếng Việt và bỏ dấu, đồng bộ CSDL ↔ chỉ mục) | `movie-analyzer.json`, `MovieDocument` (`@MultiField`, `autocomplete_analyzer`), `MovieSearchRepository.searchFuzzy`, `MovieElasticsearchSyncListener`, báo cáo 3.4 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-1/2 | Dùng `page` trực tiếp làm chỉ số | Trang 1 bỏ mất 2 phim đầu; `pageNumber` sai |
| A-2 | `totalPages = total / size` (chia nguyên) | 3 phim, cỡ 2 → 1 trang thay vì 2 |
| A-3 | Quên `trim()` | `"  spider "` không khớp gì |
| A-5 | Báo lỗi khi cỡ > 50 | Đề yêu cầu giới hạn về 50. GV hỏi: vì sao cần giới hạn? (chống tải trang quá lớn) |
| A-8 | Không kiểm `null` | `NullPointerException` ở phim 5 (đạo diễn null) → 500 |
| B-1 | Quên `đ → d` | `nguoi nhen` vẫn được, nhưng "Đời" thành `đoi`; NFD không tách `đ` |
| B-1 | Tách theo khoảng trắng | `nhện:` và `không-còn` còn dính dấu câu |
| B-4 | Bỏ quy tắc edge_ngram | `aven` (độ dài 4, sai tối đa 1) không khớp `avengers` → `[]` |
| B-8 | Cho phép sai với mọi độ dài | `xy` khớp lung tung |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm C2.4)** *"Vì sao LIKE %từ khóa% không dùng được ở quy mô thật?"* LIKE có `%` ở đầu thì không dùng được index B-tree nên phải quét toàn bảng. Không gấp dấu, không chịu lỗi gõ (dòng A-9/10). Elasticsearch dùng **chỉ mục đảo ngược**.
2. *"Tìm không dấu vẫn ra kết quả có dấu, em làm sao?"* `asciifolding` với `preserve_original: true` lưu **cả hai** dạng token (`hành` và `hanh`), nên gõ có dấu cho điểm khớp chính xác hơn.
3. Vì sao `edge_ngram` chỉ dùng lúc **lập chỉ mục** (`analyzer = autocomplete_analyzer`) mà lúc tìm dùng `searchAnalyzer = vietnamese_search_analyzer`? Nếu tìm cũng n-gram thì `aven` sinh ra `av` và khớp quá rộng.
4. Dòng B-7: fuzzy làm "hanh trinh" khớp cả "hành tinh" và "danh tính". Giảm nhiễu thế nào? (`prefix_length`, `fuzziness: 1`, `operator: and`, `minimum_should_match`, hoặc tăng trọng số khớp chính xác.)
5. **Đồng bộ CSDL ↔ chỉ mục:** `MovieElasticsearchSyncListener` dùng `@TransactionalEventListener(AFTER_COMMIT)` + `@Async`. Vì sao không ghi Elasticsearch ngay trong transaction? Lỗi lập chỉ mục chỉ được log, vậy dữ liệu lệch thì làm sao? README có `scripts/sync-movie-search.py` để nạp lại.
6. **Giới hạn báo cáo tự nêu:** API tìm kiếm trả `List<MovieResponse>` nên **không có tổng số trang**, trong khi nhánh dự phòng SQL có `Page`. Phần A là cách trả `PageResponse` thống nhất.
7. Báo cáo nói *"Không dùng số lượng phim mẫu để khẳng định Elasticsearch nhanh hơn SQL"*. Muốn chứng minh thì đo thế nào? (k6 `k6-elasticsearch-test.js` trên cùng dữ liệu lớn, so P95.)
