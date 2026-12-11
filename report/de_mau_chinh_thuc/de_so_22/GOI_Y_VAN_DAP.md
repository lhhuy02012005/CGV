# Gợi ý chấm và vấn đáp – Đề số 22 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_22.md` được script lấy trực tiếp từ việc chạy lời giải.

**Bằng chứng harness chấm được:** khung mã chưa làm (3 test rỗng) cho ra `[PASS, PASS, PASS]` với **cả 4 bản**, kể cả 3 bản lỗi. Đó chính là bài học: test không có assert/verify thì luôn xanh.

## Đề bám bài Hands-on Lab và tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A | Tầng 1 chọn thêm: **test slice / unit test**; Tầng 2: kiểm thử | Phụ lục F Bước 5 (`GenreResolveServiceTest`: `verify(repository).findBySlug("hanh-dong")`, `verifyNoInteractions(repository)`) và Thử thách 3 (`verify(repository, never()).save(any())`) |
| B | Tầng 3 – kiểm chứng kỹ thuật xử lý đồng thời (Redis Lua) bằng đo tải (Phần E: k6) | `k6/seat-lock-1000.js` (`validSuccess`, `seat_unexpected`), `scripts/demo.py` (`verification.json`), `docs/LOCAL_RUN_20261022.md`, báo cáo 6.4 + 7.2 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-2 | Test 1 chỉ kiểm `resolveByName` không ném lỗi | BUG 1 ném `EntityNotFoundException` nên vẫn FAIL đúng, nhưng nếu stub thêm `"hành-động"` thì lọt |
| A-3 | Test 2 chỉ `assertThrows`, quên `verifyNoInteractions` | BUG 2 PASS: test không bắt được lỗi "chạm repo trước" |
| A-4 | Test 3 chỉ `assertThrows`, quên `verifyNeverSave` | BUG 3 PASS: lưu rác vào DB mà test vẫn xanh |
| A-1 | Stub sai slug (ví dụ `"Hành Động"`) | Bản ĐÚNG cũng FAIL |
| B-2 | `classify` chỉ nhìn HTTP 200 | `success=1, passed=true`: chính sai lầm báo cáo đã rút kinh nghiệm |
| B-3 | Không kiểm `expiresAt` ở tương lai | Coi khóa đã hết hạn là thành công |
| B-6 | Không kiểm TTL | Khóa đã mất (`-2`) mà vẫn đạt |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm lab)** Vì sao test của lab không cần Spring Context? (`new GenreServiceImpl(repository, movieGenres, mapper)` nhờ constructor injection; DI không bắt buộc phải có container.) Đây cũng là câu tự kiểm của Spring Boot: *"Nếu em tự new nó thì mất gì?"* (Mất proxy, nên `@Transactional`/`@CacheEvict` không chạy. Unit test chấp nhận điều đó.)
2. Unit test (Mockito) khác `@WebMvcTest` và `@SpringBootTest` ở đâu? Dự án có ví dụ nào cho mỗi loại? (`GenreResolveServiceTest` trong lab, `BookingControllerWebMvcTest`, `BookingserviceApplicationTests`.)
3. Kiểm thử đột biến (mutation testing) là gì? Công cụ thật cho Java? (PIT/pitest.) Vì sao độ phủ dòng 100% vẫn có thể bỏ lọt BUG 3?
4. **(Báo cáo 6.4)** Vì sao kết quả k6 1.000 request ngày 22/10 **không** đại diện bản hiện tại? (Đo trên JAR cũ, chưa bắt JWT; bản JWT mới đo 50 tài khoản → 1/49.)
5. P95 = 2.264 ms ở lần đo đó chủ yếu phản ánh nhánh nào? (999 phản hồi 409, không phải thời gian riêng của Lua; báo cáo đã ghi rõ.)
6. Vì sao `verify` phải kiểm **chủ khóa Redis trùng VU thắng**? Một server có thể trả 200 cho VU 8 nhưng Redis lại ghi VU 9, tức là lỗi ghi đè khóa.
