# Gợi ý chấm và vấn đáp – Đề số 23 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_23.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A | **Tầng 1 – BẮT BUỘC LÕI: IoC và Dependency Injection** (câu tự kiểm: *"Bean này được tạo ra lúc nào và ai tạo? Nếu em tự new nó thì mất gì?"*) | Báo cáo 2.1 (constructor injection, vòng đời Bean, *"vòng phụ thuộc… làm quá trình khởi tạo ApplicationContext thất bại, không phải lỗi ở bước biên dịch Java"*), Listing 1 `AppConfig.objectMapper()` `@Primary`, `@RequiredArgsConstructor` |
| B | Tầng 3 – C2.7 Kiến trúc nhiều dịch vụ (API gateway đơn giản) | `apigateway/kong-dev.yml` (route, `strip_path`, `rate-limiting` 5/phút) |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-1 | Tạo phụ thuộc nhưng không lưu singleton | `jacksonObjectMapper`/`objectMapper` bị tạo nhiều lần; dòng 3 thành `false` |
| A-3 | `getBean` luôn `new` | Hai lần lấy ra hai đối tượng khác nhau, không còn là singleton |
| A-4 | Chọn ứng viên đầu tiên khi có nhiều ứng viên | Không báo lỗi khi thiếu `@Primary`; ứng dụng chạy với bean "ngẫu nhiên" |
| A-6/7 | Không theo dõi `inCreation` | Đệ quy vô hạn → `StackOverflowError` thay vì báo vòng phụ thuộc rõ ràng |
| B-4 | Chọn route đầu tiên khớp thay vì khớp dài nhất | `/register/init` đi vào `identity-route` → không bị giới hạn tần suất |
| B-2 | Không xử lý `strip_path` | Catalog nhận `/api/v1/api/v1/catalogs/movies` → 404 |
| B-5 | Đếm theo request thay vì theo cửa sổ phút | Sang phút mới vẫn 429 |

## Câu hỏi vấn đáp gợi ý
1. **(Câu tự kiểm số một của Spring Boot)** *"Bean `BookingServiceImpl` được tạo lúc nào và ai tạo? Nếu em `new BookingServiceImpl(...)` thì mất gì?"*
   - **Lúc nào:** lúc `ApplicationContext` refresh, khi khởi động.
   - **Ai tạo:** container. `@RequiredArgsConstructor` của Lombok chỉ **sinh constructor**.
   - **Tự `new` thì mất:** DI, proxy (`@Transactional`, `@Cacheable`, `@Async`), singleton, vòng đời (`@PostConstruct`).
2. Vì sao dự án ưu tiên constructor injection hơn `@Autowired` trên field? (Field `final`, dễ unit test như lab Bước 5, phát hiện vòng phụ thuộc sớm.)
3. Spring Boot 2.6+ **cấm** vòng phụ thuộc mặc định (`spring.main.allow-circular-references=false`). Có vòng thì sửa thế nào? (Tách trách nhiệm, dùng sự kiện, `@Lazy`, setter injection, nhưng ưu tiên sửa thiết kế.)
4. `@Primary` khác `@Qualifier` ở đâu? `@ConditionalOnMissingBean` của auto-configuration có liên quan gì đến `jacksonObjectMapper`? (Auto-config **lùi lại** khi người dùng tự khai báo bean cùng kiểu, nên dự án thật thường không có hai bean ObjectMapper. Đề cố tình giữ cả hai để luyện `@Primary`.)
5. **(Kong)** Kong khớp **tiền tố** nên `/api/v1/paymentsXYZ` cũng vào Payment (dòng B-8). Muốn khớp chính xác thì sao? (Path bằng regex `~/api/v1/payments$`, hoặc thêm `/` cuối.)
6. Rate-limiting `policy: local` đếm trong bộ nhớ **từng node Kong**. Chạy 2 node Kong thì giới hạn thực tế là bao nhiêu? (10/phút. Muốn chung thì dùng `policy: redis`.)
7. Gateway có kiểm JWT không? Trong dự án, **mỗi service tự kiểm** JWT (OAuth2 Resource Server). Ưu và nhược so với kiểm ở gateway?
