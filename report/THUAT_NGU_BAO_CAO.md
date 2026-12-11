# Bảng thuật ngữ đọc kèm báo cáo CineMatrix

Danh sách lấy từ chính báo cáo nhóm (chỉ giữ những thuật ngữ có xuất hiện trong báo cáo) và xếp theo thứ tự chương để tra trong lúc đọc. Mỗi dòng gồm **giải nghĩa ngắn** và **thuật ngữ đó nằm ở đâu trong CineMatrix**.

- ★ = rất hay bị hỏi trong vấn đáp hoặc dễ thành TODO trong đề.
- Nhãn Tầng 1 / Tầng 3 lấy theo tài liệu "các tầng".

---

## 1. Kiến trúc và nền tảng (Chương 1)

| Thuật ngữ | Giải nghĩa | Trong CineMatrix |
|---|---|---|
| Java 17 / JDK | Phiên bản Java (LTS); JDK là bộ công cụ biên dịch và chạy | Toàn bộ dự án build bằng JDK 17 |
| ★ Spring Boot | Framework dựng ứng dụng Spring "chạy ngay": tự cấu hình, có server nhúng, có starter | 7 service đều là Spring Boot 4.1.1 |
| Spring MVC | Phần web của Spring: nhận HTTP request, gọi Controller, trả JSON | Các `@RestController` |
| Servlet | Chuẩn Java xử lý HTTP; Spring MVC chạy trên Servlet container | `HttpServletRequest` trong GlobalExceptionHandler |
| DispatcherServlet | "Cổng" trung tâm của Spring MVC, chuyển request tới đúng Controller | Ẩn sau mọi endpoint |
| ★ Monolithic / Microservices | Một khối duy nhất / nhiều service nhỏ triển khai độc lập, mỗi service một nghiệp vụ | Identity, Catalog, Booking, Payment, Marketing, Media, Notification |
| Maven, multi-module, reactor | Công cụ build Java; một POM gốc build nhiều module theo đúng thứ tự phụ thuộc (reactor) | `pom.xml` gốc + 8 module |
| ★ CommonDTO | Thư viện dùng chung (DTO sự kiện, ErrorCode, Protobuf); không phải một service | Module `commondto` |
| ★ DTO | Object chỉ để chở dữ liệu vào/ra API, tách khỏi Entity | `SeatLockRequest`, `BookingResponse` |
| record | Kiểu class bất biến gọn của Java 16+ (tự sinh constructor/getter/equals) | `SeatRealtimeEvent`, `GenreResponse` |
| ★ Lombok | Thư viện sinh code lúc biên dịch (`@Getter`, `@Builder`, `@RequiredArgsConstructor`…) | Gần như mọi class |
| ★ API Gateway / Kong | Cổng vào duy nhất phía trước các service: định tuyến, gom endpoint | `apigateway/kong-dev.yml`, cổng 8000 |
| ★ gRPC / Protobuf | Gọi hàm giữa các service qua HTTP/2; Protobuf là định dạng nhị phân mô tả hợp đồng | Booking gọi Catalog lấy giá ghế (`CatalogGrpcClient`), gọi Marketing kiểm voucher |
| Feign / OpenFeign | Client HTTP khai báo bằng interface | Identity gọi API admin Keycloak (`KeycloakClient`) |
| REST, JSON, UUID | Kiểu API theo tài nguyên; định dạng dữ liệu; mã định danh 128-bit | Mọi id đơn/ghế/suất chiếu là UUID |

## 2. Cơ chế Spring (Chương 2) – Tầng 1

### 2.1 IoC/DI và Bean
| Thuật ngữ | Giải nghĩa | Trong CineMatrix |
|---|---|---|
| ★ IoC (Inversion of Control) | Đảo ngược điều khiển: container tạo và quản lý object thay cho code tự `new` | Spring tạo Service, Repository… |
| ★ DI (Dependency Injection) | Container "tiêm" phụ thuộc vào object (ưu tiên qua constructor) | Field `final` + `@RequiredArgsConstructor` |
| ★ Bean | Object do Spring container quản lý | Mọi `@Service`, `@Component`, `@Bean` |
| ApplicationContext | Chính là IoC container; tạo Bean khi khởi động | Lỗi vòng phụ thuộc nổ ở bước tạo ApplicationContext |
| Component scanning | Quét package để tự phát hiện `@Component/@Service/@RestController/@Configuration` | Gói `com.cgv.*` |
| `@Configuration` + `@Bean` | Class cấu hình; method `@Bean` trả về Bean | `AppConfig` (ObjectMapper), `RedisScriptConfig` |
| `@Autowired` | Tiêm phụ thuộc kiểu cũ (field); dự án ưu tiên constructor | Có trong một vài test |
| ★ `@Primary` | Khi có nhiều Bean cùng kiểu thì ưu tiên Bean này | ObjectMapper trong Listing 1 |
| `@PostConstruct` | Callback chạy sau khi Bean được tạo và tiêm xong | Khởi tạo dữ liệu |
| singleton | Phạm vi mặc định: một Bean dùng chung cho cả ứng dụng | Service không giữ state theo request |
| Jackson / ObjectMapper / JavaTimeModule | Thư viện chuyển object ↔ JSON; module xử lý `Instant`/`LocalDateTime` | `AppConfig` |
| `@Value`, `ConfigurationProperties`, Environment | Đọc cấu hình từ `application-*.yml`/biến môi trường | `booking.seat-lock.cooldown-enabled` |
| ★ Profile (dev/prod) | Bộ cấu hình theo môi trường | `application-dev.yml`, `application-prod.yml`; V4 demo chỉ nạp ở dev |
| ★ Auto-configuration / tự cấu hình, starter | Spring Boot tự tạo Bean khi thấy thư viện trên classpath; starter là gói phụ thuộc trọn bộ | `spring-boot-starter-data-jpa` tự tạo DataSource, EntityManager |

### 2.2 MVC, Validation, xử lý lỗi
| Thuật ngữ | Giải nghĩa | Trong CineMatrix |
|---|---|---|
| ★ `@RestController`, `@GetMapping/@PostMapping`, `@RequestParam/@PathVariable/@RequestBody` | Khai báo endpoint REST và cách lấy dữ liệu từ request | `BookingController`, `GenreController` |
| ★ Controller → Service → Repository | Phân tầng: HTTP / nghiệp vụ / truy cập dữ liệu | Lab Phụ lục F (Genre) |
| ResponseEntity, HttpStatus | Đối tượng phản hồi kèm mã HTTP | GlobalExceptionHandler |
| ApiResponse / PageResponse | Vỏ JSON thống nhất `{status, message, data}`; trang dữ liệu | Mọi controller |
| Pageable | Tham số phân trang/sắp xếp của Spring Data | `getAllPromotions(Pageable)` |
| ★ Bean Validation, `@Valid`, `@NotNull`, `@NotEmpty` | Kiểm tra **cấu trúc** đầu vào bằng annotation, trả 400 | `SeatLockRequest` |
| ★ GlobalExceptionHandler (`@RestControllerAdvice` + `@ExceptionHandler`) | Bắt ngoại lệ toàn cục và đổi thành JSON lỗi thống nhất | Mỗi service có một file |
| ★ BusinessException / ErrorCode | Ngoại lệ nghiệp vụ kèm mã; ErrorCode gắn HTTP status | `commondto/.../ErrorCode.java` (`DUPLICATE` → 409) |
| EntityNotFoundException / ResourceConflictException / IllegalArgumentException | Không tìm thấy → 404 / xung đột → 409 / đầu vào sai → 400 | Catalog |
| ErrorResponse / ProblemDetail | Định dạng body lỗi của dự án / chuẩn RFC 7807 (dự án **không** dùng) | Phụ lục A |
| ★ 400 / 401 / 403 / 404 / 409 / 500 | Sai dữ liệu / chưa đăng nhập / không đủ quyền / không có / xung đột / lỗi hệ thống | Giữ ghế trùng → 409 |

### 2.3 AOP, proxy, transaction
| Thuật ngữ | Giải nghĩa | Trong CineMatrix |
|---|---|---|
| ★ AOP | Lập trình hướng khía cạnh: chèn logic chung (transaction, cache, security) quanh method | `@Transactional`, `@Cacheable` |
| ★ Proxy / CGLIB | Spring bọc Bean bằng một lớp proxy (CGLIB = proxy kế thừa class) để chèn advice | `ProxyTransactionTest` kiểm `isCglibProxy` |
| Advice | Đoạn logic được chèn (trước/sau/quanh method) | Mở/commit/rollback transaction |
| ★ Self-invocation | Gọi `this.method()` trong cùng class thì **không qua proxy**, nên mất `@Transactional` | Chứng minh trong `ProxyTransactionTest` |
| ★ `@Transactional`, commit, rollback | Gom thao tác DB thành một giao dịch; RuntimeException → rollback | `BookingServiceImpl.createBooking` |
| readOnly | Transaction chỉ đọc, giúp tối ưu | `getById`, `resolveByName` |
| propagation | Cách transaction lồng nhau (REQUIRED mặc định…) | Báo cáo 2.4 |
| ★ TransactionSynchronization / afterCommit | Chạy việc **sau khi commit thành công** (ví dụ gửi WebSocket) | `bookingservice/.../service/AfterCommit.java` |
| `@Scheduled`, `@EnableScheduling`, fixedRate | Chạy định kỳ | `BookingTimeoutScheduler` 30 giây/lần hủy đơn quá hạn |
| `@Async` | Chạy method ở luồng khác, không chặn request | `MovieElasticsearchSyncListener` đồng bộ phim sang Elasticsearch |

## 3. Bảo mật – Keycloak và JWT (Chương 2.3, 2.5)

| Thuật ngữ | Giải nghĩa | Trong CineMatrix |
|---|---|---|
| ★ Keycloak | Máy chủ quản lý danh tính (đăng nhập, phát token, vai trò) mã nguồn mở | Container `keycloak`, cổng 8180 |
| ★ Realm | "Không gian" người dùng/role/client riêng trong Keycloak | Realm của CGV (file JSON trong `keycloak/`) |
| Client / client secret | Ứng dụng được Keycloak cấp quyền xin token; secret là mật khẩu của client | `CGV_App` |
| ★ OAuth2 / OAuth2 Resource Server | Chuẩn ủy quyền; Resource Server là API **chỉ kiểm token**, không tự đăng nhập | Mọi service kiểm JWT |
| ★ JWT, Bearer token | Token ký số gồm header.payload.signature; gửi trong header `Authorization: Bearer …` | Bắt buộc khi giữ ghế, tạo đơn, thanh toán |
| Access token / refresh token | Token ngắn hạn để gọi API / token dài hạn để xin token mới | Identity `AuthenticationController` |
| ★ Claim, `sub` | Trường trong JWT; `sub` = id người dùng | `userId` lấy từ `sub`, **không** từ header `X-User-Id` |
| Authorization code, Social login (Google) | Luồng OAuth2 đăng nhập qua trang Keycloak/Google | Đã bỏ Facebook, giữ Google |
| ★ Role | Vai trò trong realm | `SUPER_ADMIN`, `CINEMA_MANAGER`, `TICKET_STAFF`, `CONTENT_MANAGER`, `MEMBER_USER` |
| ★ SecurityConfig / SecurityFilterChain | Khai báo endpoint nào công khai (`permitAll`), endpoint nào cần đăng nhập/role | `*/config/SecurityConfig.java` |
| ★ JwtAuthenticationConverter / CustomAuthoritiesConverter | Đổi role trong JWT thành authority của Spring | `config/CustomAuthoritiesConverter.java` |
| JwtAuthenticationEntryPoint | Trả JSON 401 khi chưa đăng nhập/token sai | Mỗi service |
| `@PreAuthorize` | Kiểm quyền ngay trên method | Endpoint admin |
| CORS / CSRF | Cho phép frontend khác domain gọi API / chống giả mạo request (tắt với API dùng JWT) | SecurityConfig |
| OTP | Mã một lần gửi email để xác minh | Notification gửi qua Brevo; `docs/OTP_VERIFY.md` |
| Thu hồi token | JWT đã phát vẫn còn hiệu lực tới khi hết hạn, dù tài khoản đã bị khóa | Giới hạn nêu trong README |

## 4. Dữ liệu, transaction, Flyway, tìm kiếm (Chương 3) – Tầng 1

| Thuật ngữ | Giải nghĩa | Trong CineMatrix |
|---|---|---|
| ★ PostgreSQL / H2 | CSDL chính / CSDL nhúng trong bộ nhớ dùng cho test | Docker `cgv-postgres`; test Booking/Payment chạy trên H2 |
| ★ JPA / Hibernate / Spring Data JPA | Chuẩn ánh xạ object ↔ bảng / thư viện hiện thực JPA / lớp Spring tự sinh Repository | Toàn bộ tầng dữ liệu |
| ★ Entity | Class ánh xạ một bảng (`@Entity`, `@Column`…) | `Booking`, `SeatClaim`, `Promotion` |
| ★ Repository | Interface truy cập dữ liệu; Spring tự sinh code | `BookingRepository extends JpaRepository` |
| Derived query | Truy vấn sinh từ tên method (`findBySlug`, `existsBy…`) | `GenreRepository` |
| JPQL, `@Query`, `@Modifying` | Truy vấn trên Entity; `@Modifying` cho UPDATE/DELETE | `PromotionRepository.decrementUsageLimit` |
| ★ Specification / Criteria | Lắp điều kiện lọc động bằng code | `BookingSpecification` |
| ★ N+1 | 1 câu lấy danh sách + N câu lấy quan hệ của từng phần tử, gây chậm | Test `BookingNPlusOneIntegrationTest` |
| EntityGraph / JOIN FETCH | Nạp quan hệ trong cùng một câu để tránh N+1 | Báo cáo 3.1 |
| `@Version` / optimistic locking | Cột phiên bản; ai ghi sau trên bản cũ thì bị từ chối | `Promotion.version` |
| Pessimistic lock | Khóa dòng khi đọc (`SELECT … FOR UPDATE`) | Báo cáo chỉ nhắc so sánh |
| ★ save vs saveAndFlush | `saveAndFlush` đẩy SQL xuống DB ngay, nên lỗi ràng buộc nổ tại chỗ | SeatClaim dùng `saveAndFlush` |
| ★ UNIQUE constraint | Ràng buộc DB cấm trùng giá trị, là chốt chặn cuối khi có race | `UNIQUE(showtime_id, seat_id)` của `seat_claim` (V3) |
| ★ SQLSTATE 23505 / DataIntegrityViolationException | Mã lỗi Postgres "vi phạm unique" / ngoại lệ Spring bọc lỗi ràng buộc | Phần B của đề 8 và đề 9 |
| ★ SeatClaim | Bảng ghi ghế đã thuộc đơn nào; giữ quyền ghế khi khóa Redis hết hạn | Booking V3 |
| ★ Flyway, migration `V1__…sql` | Công cụ quản lý phiên bản schema; mỗi file chạy đúng một lần | `src/main/resources/db/migration/` |
| Seed | Dữ liệu mẫu nạp sẵn | `V2__seed_data.sql` |
| ★ Baseline / baseline-on-migrate | Đánh dấu mốc bắt đầu khi DB đã có sẵn bảng | `baseline-version: 0` ở dev |
| Checksum | Mã băm file migration; sửa file đã chạy thì Flyway báo lỗi | README mục 9 |
| ★ `ddl-auto: validate` | Hibernate chỉ **kiểm** schema khớp Entity, không tự tạo/sửa bảng | Tất cả service |
| HikariCP | Pool kết nối DB mặc định của Spring Boot | Tự cấu hình |
| ★ Elasticsearch, index, analyzer, fuzzy, multi_match | Máy tìm kiếm full-text; chỉ mục; bộ tách từ; tìm gần đúng (gõ sai vẫn ra); tìm trên nhiều trường | Tìm phim `keyword=Incepton` vẫn ra *Inception* |
| ★ Cache, `@Cacheable`, `@CacheEvict`, `@EnableCaching` | Lưu kết quả đọc vào Redis; xóa cache khi dữ liệu đổi | `movies:detail`, `genres:all` |
| Slug / SlugUtils | Chuỗi URL thân thiện (`Hành Động` → `hanh-dong`) | Lab Phụ lục F, đề 9 |

## 5. Redis Lua – giữ ghế (Chương 4) – Tầng 3

| Thuật ngữ | Giải nghĩa | Trong CineMatrix |
|---|---|---|
| ★ Redis | Kho key–value trong RAM, rất nhanh | Khóa ghế, cache, voucher |
| Lettuce, RedisTemplate / StringRedisTemplate | Thư viện kết nối Redis / API Spring thao tác Redis | `SeatLockServiceImpl` |
| ★ Lua script, DefaultRedisScript | Kịch bản chạy **trong** Redis; Redis chạy trọn một script không xen lệnh khác | `seat_lock.lua`, `seat_release.lua`, `seat_claim.lua` |
| ★ Nguyên tử (atomic) | Hoặc làm trọn, hoặc không làm; không ai chen giữa | Kiểm tra hết ghế rồi mới ghi |
| ★ Race condition / tranh chấp | Nhiều request cùng lúc giành một tài nguyên | k6: 1.000 request tranh 1 ghế |
| ★ TTL | Thời gian sống của key; hết hạn thì Redis tự xóa | Khóa ghế 240 giây |
| ★ Owner / quyền sở hữu khóa | Chỉ người giữ mới được nhả (so owner rồi xóa trong cùng một script) | B nhả ghế của A → 200 nhưng khóa A vẫn còn |
| GET–DEL | Đọc rồi xóa riêng lẻ; có kẽ hở nên phải gộp trong Lua | Báo cáo 7.2 |
| Redlock / Redis Cluster / failover | Thuật toán khóa nhiều node / Redis chia nhiều node / chuyển sang node dự phòng khi node chính chết | **Chưa** kiểm chứng (giới hạn) |
| ★ PAYMENT_PENDING, BookingStatus | Trạng thái đơn chờ thanh toán (ngoài ra CONFIRMED, CANCELLED, USED…) | `enums/BookingStatus` |
| Cool-down | Phạt tạm khóa giữ ghế nếu để hết hạn nhiều lần | `user:cooldown:*` (mặc định tắt) |
| ★ WebSocket, STOMP, SimpMessagingTemplate | Kênh hai chiều thời gian thực; giao thức nhắn tin trên WebSocket; API gửi tin | Phát sự kiện ghế tới `/topic/showtimes.{id}.seats` |
| SSE (Server-Sent Events) | Server đẩy một chiều xuống client qua HTTP | Báo cáo so sánh với WebSocket |
| SeatRealtimeEvent | Record sự kiện LOCK/RELEASE ghế | Listing 40 |

## 6. Kafka, Outbox, Saga, thanh toán (Chương 5) – Tầng 3

| Thuật ngữ | Giải nghĩa | Trong CineMatrix |
|---|---|---|
| ★ Kafka | Nền tảng hàng đợi/luồng sự kiện phân tán | 3 broker trong Compose |
| Broker, KRaft / Zookeeper | Máy chủ Kafka; cơ chế điều phối cụm mới (KRaft) thay Zookeeper | Báo cáo 5.1 |
| ★ Topic, partition, offset | Kênh sự kiện; phân vùng để chạy song song; vị trí đã đọc | `booking.confirmed`, `payment.completed` |
| Replication factor / replica | Số bản sao mỗi partition để chịu lỗi | Cấu hình topic |
| ★ Producer / consumer / consumer group | Bên gửi / bên nhận / nhóm chia nhau partition | `@KafkaListener(groupId=…)` |
| Rebalance | Chia lại partition khi consumer vào/ra, có thể gây giao lặp | Lý do cần lũy đẳng |
| ★ Acknowledgment / ack | Xác nhận đã xử lý để commit offset; không ack thì Kafka giao lại | `BookingConfirmedConsumer` |
| ★ DLT (Dead Letter Topic) | Topic chứa sự kiện lỗi mãi không xử lý được | `scripts/init-kafka-topics.sh` |
| Header, payload, aggregate_id | Siêu dữ liệu / nội dung sự kiện / khóa thực thể (dùng làm Kafka key) | `paymentId` làm key |
| BookingCreatedEvent / BookingConfirmedEvent / PaymentCompletedEvent | Các sự kiện nghiệp vụ trong CommonDTO | Chuỗi đặt vé → thanh toán → xác nhận |
| ★ Dual-write | Ghi DB **và** gửi Kafka riêng rẽ; một bên lỗi thì dữ liệu lệch | Vấn đề Outbox giải quyết |
| ★ Transactional Outbox | Ghi sự kiện vào bảng outbox **cùng transaction** với dữ liệu nghiệp vụ | `outbox_booking_events`, `outbox_payment_events`, entity `OutboxEvent` |
| Polling relay | Định kỳ đọc bảng outbox để gửi (cách cũ, **không** dùng) | Thay bằng CDC |
| ★ CDC (Change Data Capture) | Bắt thay đổi DB từ log giao dịch để phát ra ngoài | Debezium |
| ★ Debezium, Kafka Connect, connector | Công cụ CDC chạy trên Kafka Connect; connector là cấu hình đọc một DB | `debezium/`, `scripts/register-outbox-cdc.py` |
| ★ WAL, `wal_level=logical`, replication slot, publication | Nhật ký ghi trước của Postgres; chế độ cho phép đọc logic; "dấu trang" đọc WAL; danh sách bảng được phát | `docs/CDC_LOCAL.md` |
| OutboxEventRouter | Bộ chuyển của Debezium đưa row outbox thành sự kiện đúng topic | Cấu hình connector |
| ★ Saga, choreography / orchestration, bù trừ | Giao dịch dài qua nhiều service bằng chuỗi bước cục bộ; tự phản ứng theo sự kiện / có điều phối trung tâm; bước hoàn tác khi lỗi | Booking ↔ Payment; giới hạn ở báo cáo 5.4 |
| ★ Idempotent / lũy đẳng, guard, dedup | Xử lý lặp **không** gây thêm tác động; chốt kiểm tra; loại trùng | `existsByBookingId` + UNIQUE `booking_id` (đề 9 Phần B) |
| ★ VNPay, IPN, Return URL | Cổng thanh toán; IPN = VNPay gọi server báo kết quả (nguồn tin chuẩn); Return URL = trình duyệt quay về (chỉ để hiển thị) | `VnpayPayment.java` |
| HMAC SHA512, `vnp_TxnRef` | Chữ ký chống giả mạo callback; mã đơn gửi sang VNPay | Kiểm chữ ký IPN |
| QUERYDR / REFUND, REFUND_PENDING | API tra cứu/hoàn tiền của VNPay (dự án **chưa** gọi); trạng thái chờ đối soát | Giới hạn ở 7.3 |
| Brevo, QR | Dịch vụ gửi email; mã QR trên vé | NotificationService |
| Cloudinary, signed upload / S3 presigned URL | Lưu ảnh; FE tải ảnh thẳng lên bằng chữ ký do BE cấp | MediaService |

## 7. Chạy, kiểm thử, đo tải (Chương 6–7) – Tầng 2 và E

| Thuật ngữ | Giải nghĩa | Trong CineMatrix |
|---|---|---|
| ★ Docker, image, container, volume | Đóng gói ứng dụng; bản dựng; tiến trình chạy; ổ dữ liệu bền | `Dockerfile` mỗi service |
| ★ Docker Compose, healthcheck | Chạy nhiều container bằng một file; kiểm tra container sẵn sàng | `docker-compose-dev.yml` |
| `.env`, Secret | Biến môi trường chứa bí mật, không commit | `.env.demo.example` |
| Kubernetes / k8s | Hệ điều phối container | Thư mục `k8s/` (ngoài phạm vi kiểm chứng) |
| ★ JUnit, Mockito | Framework test; tạo đối tượng giả (mock) | Lab Bước 5 |
| ★ Unit test / integration test | Test một lớp cô lập / test nhiều thành phần thật cùng chạy | `SeatLockLuaIntegrationTest` dùng Redis thật |
| ★ `@WebMvcTest`, MockMvc | Test slice: chỉ dựng tầng web; giả lập gọi HTTP | `BookingControllerWebMvcTest` |
| `@SpringBootTest` | Dựng cả ApplicationContext để test | `BookingserviceApplicationTests` |
| Surefire | Plugin Maven chạy test và xuất báo cáo | "89 ca, 0 lỗi" lấy từ `surefire/` |
| ★ k6, VU | Công cụ đo tải; người dùng ảo | `k6/seat-lock-1000.js`: 1.000 VU |
| ★ P95 / P99, threshold, request rate | 95%/99% request nhanh hơn mức này; ngưỡng đạt/không đạt; số request/giây | P95 ≈ 2.264 ms, 378 req/s (bản cũ) |
| RUN_ID | Mã định danh mỗi lần đo, gắn với output | `20261022T032454Z-93bfdab0` |
| Swagger / OpenAPI / springdoc | Tài liệu API tự sinh | `/api/v1/swagger-ui.html` |
| Actuator / health | Endpoint giám sát tình trạng service | `/api/v1/actuator/health` |
