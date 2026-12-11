# Lộ trình ôn 12 tiếng – Thực hành tại chỗ (Spring Boot / CineMatrix)

**Nguyên tắc:** đề có 3 phần, nên mọi khối lý thuyết đều trả lời 3 câu: *Nó là gì? Nằm ở file nào trong source? Bỏ nó đi thì hỏng chỗ nào?*

| Phần đề | Tầng | Thời gian |
|---|---|---|
| Phần A | Tầng 1 – Spring Boot lõi | 45 phút |
| Phần B | Tầng 3 – kỹ thuật nâng cao mà báo cáo tuyên bố | 10 phút |
| Vấn đáp | Câu hỏi tự kiểm (Phần F): *"Bean này được tạo ra lúc nào và ai tạo? Nếu em tự new nó thì mất gì?"* | — |

Tổng: **~7 giờ lý thuyết** (giờ 0–7) + **~5 giờ luyện đề** (giờ 7–12). Mỗi 90 phút nghỉ 10 phút.

---

## GIAI ĐOẠN 1 – LÝ THUYẾT (giờ 0 → 7)

### Khối 0 · Định hướng (0:00–0:20)
- Đọc lại tài liệu các tầng, mục **F2 Spring Boot**:
  - **Bắt buộc lõi:** IoC/DI, REST controller + tầng service, Spring Data JPA.
  - **Chọn thêm:** Bean Validation, config/profile, Spring Security, AOP, exception handler toàn cục, test slice.
- Mở mục lục báo cáo nhóm: Chương 2–5 là lý thuyết, Chương 6–7 là số liệu và giới hạn.

### Khối 1 · Tầng 1 lõi: IoC/DI và phân tầng (0:20–1:20)
| Học | Xem trong source / báo cáo |
|---|---|
| IoC container, Bean, component scan, constructor injection (`@RequiredArgsConstructor` + field `final`), vòng đời Bean, `@Primary` | Báo cáo 2.1, Listing 1 (`bookingservice/.../config/AppConfig.java` – ObjectMapper) |
| Controller → Service (interface + Impl) → Repository; `ApiResponse` bọc kết quả | `catalogservice/.../controller/GenreController.java`, `service/impl/GenreServiceImpl.java` |
| Vì sao quy tắc nghiệp vụ nằm ở Service, không ở Controller | Lab Phụ lục F (Bước 3–4) |

**Tự kiểm:**
- [ ] Tự `new GenreServiceImpl(...)` thì mất gì? (mất DI, `@Transactional`, `@CacheEvict` vì không có proxy)
- [ ] Vòng phụ thuộc constructor injection báo lỗi lúc nào? (lúc khởi tạo ApplicationContext, không phải lúc compile)

### Khối 2 · Tầng 1 lõi: Spring Data JPA (1:20–2:20)
| Học | Xem |
|---|---|
| Derived query (`findBySlug`, `existsByNameIgnoreCase`), trả `Optional` → `orElseThrow` | `GenreRepository`, `PromotionUsageRepository` |
| `@Query` JPQL, `@Param`, `@Modifying` UPDATE có điều kiện | `PromotionRepository.decrementUsageLimit` |
| Specification lọc động | `bookingservice/.../specification/BookingSpecification.java` |
| N+1 và cách nạp quan hệ | Báo cáo 3.1, test `BookingNPlusOneIntegrationTest` |
| `save` vs `saveAndFlush` | `BookingServiceImpl` (SeatClaim dùng `saveAndFlush` để lỗi UNIQUE nổ ngay) |

**Tự kiểm:**
- [ ] Vì sao `existsBySlug` rồi `save` vẫn chưa đủ chống trùng?
- [ ] N+1 là gì, phát hiện bằng cách nào?

— nghỉ 10 phút —

### Khối 3 · Tầng 1 chọn thêm: Validation, Exception Handler, Security (2:30–3:40)
| Học | Xem |
|---|---|
| `@Valid` + `@NotNull/@NotEmpty` chỉ kiểm cấu trúc; Service còn kiểm nghiệp vụ | `SeatLockRequest`, báo cáo 2.2 |
| `@RestControllerAdvice` + `@ExceptionHandler`: ánh xạ ngoại lệ → 400/401/403/404/409/500; **không lộ chi tiết lỗi 500** | `GlobalExceptionHandler` (Catalog, Booking), `commondto/.../ErrorCode.java` (`DUPLICATE` → 409) |
| JWT resource server, `permitAll` vs `authenticated`, `CustomAuthoritiesConverter` (role Keycloak → authority), `@PreAuthorize` | `bookingservice/.../config/SecurityConfig.java`, báo cáo 2.3, 2.5 |
| Vì sao `X-User-Id` không cấp quyền; `userId` lấy từ `sub` của JWT | README mục 1 |

**Tự kiểm:**
- [ ] 401 khác 403 thế nào?
- [ ] Endpoint `permitAll` mà gửi token sai thì sao? (vẫn 401)
- [ ] Lỗi validation 400 khác xung đột nghiệp vụ 409 ở đâu? (Thử thách 3 trong lab)

### Khối 4 · Tầng 1 chọn thêm: AOP, proxy, @Transactional, profile (3:40–4:30)
| Học | Xem |
|---|---|
| Proxy CGLIB; `@Transactional` rollback với RuntimeException; **self-invocation bỏ qua transaction** | `bookingservice/src/test/.../ProxyTransactionTest.java` (đọc kỹ, ngắn) |
| `readOnly = true`, `@CacheEvict`/`@Cacheable` cũng chạy qua proxy | `GenreServiceImpl`, `MovieServiceImpl` |
| Profile `dev`/`prod`, `application-*.yml`, auto-configuration | Báo cáo 2.4; `application-dev.yml` |
| Test slice `@WebMvcTest` vs unit test Mockito vs integration | `BookingControllerWebMvcTest`, lab Bước 5 |

**Tự kiểm:**
- [ ] Gọi `this.method()` có `@Transactional` từ trong cùng class thì sao?
- [ ] Vì sao test trong lab không cần Spring Context?

### Khối 5 · Dữ liệu: transaction, ràng buộc, Flyway (4:30–5:10)
| Học | Xem |
|---|---|
| Flyway V1..Vn, bảng history riêng mỗi service, `baseline-on-migrate`, checksum; Hibernate `ddl-auto: validate` | Báo cáo 3.3, `db/migration/`, README mục 5 |
| Ràng buộc DB là chốt cuối: `UNIQUE(showtime_id, seat_id)`, `promotion_usage.booking_id UNIQUE` | Booking `V3__...sql`, Marketing `V1` |
| SQLSTATE: **23505** unique_violation, **23503** foreign_key_violation; chuỗi ngoại lệ `DataIntegrityViolationException → ConstraintViolationException → SQLException` | Báo cáo 3.2 |

**Tự kiểm:**
- [ ] Sửa file migration đã chạy thì chuyện gì xảy ra?
- [ ] Vì sao không dùng `ddl-auto: update`?

— nghỉ 10 phút —

### Khối 6 · Tầng 3: Redis Lua giữ ghế và cache (5:20–6:10)
| Học | Xem |
|---|---|
| Vì sao cần nguyên tử: kiểm tra hết rồi mới ghi (tất cả hoặc không có gì), TTL 240 giây, khóa `user:active_showtime` | `seat_lock.lua`, `SeatLockServiceImpl.lockSeats`, báo cáo 4.1–4.2 |
| Nhả khóa phải so owner rồi xóa trong một lệnh | `seat_release.lua`, `SeatLockOwnership`, báo cáo 4.3 |
| Redis hết TTL → PostgreSQL `SeatClaim` giữ quyền ghế | `demo.py integrity`, báo cáo 3.2 |
| Cache-aside `@Cacheable`/`@CacheEvict`, vì sao không `FLUSHALL` | README mục 5 |
| Điểm yếu: `KEYS pattern` là O(N) | `releaseSeats`, `getActiveLockedSeatIds` |

**Tự kiểm:**
- [ ] Viết GET rồi SET bằng Java (không dùng Lua) thì 1.000 request hỏng ở đâu?
- [ ] B nhả ghế của A thì API trả gì, Redis còn gì?

### Khối 7 · Tầng 3: Kafka, Outbox/CDC, Saga, lũy đẳng (6:10–6:50)
| Học | Xem |
|---|---|
| Dual-write là gì; Outbox ghi cùng transaction; Debezium đọc WAL → Kafka | Báo cáo 5.1–5.3, `docs/CDC_LOCAL.md`, entity `OutboxEvent` |
| At-least-once → consumer phải lũy đẳng; ack/offset; DLT | `BookingConfirmedConsumer`, `PaymentEventConsumer`, báo cáo 5.2 (câu "Có header chưa đủ làm consumer idempotent") |
| Saga và bù trừ; giới hạn: chưa có QUERYDR/REFUND | Báo cáo 5.4, 7.3 |
| VNPay: IPN vs Return URL, kiểm chữ ký | `VnpayPayment.java`, README mục 12 |

**Tự kiểm:**
- [ ] Sự kiện bị giao 2 lần thì voucher bị trừ mấy lần? Chặn ở đâu?
- [ ] Vì sao không dùng polling OutboxRelay?

### Khối 8 · Số liệu, Tầng 2 và giới hạn (6:50–7:00)
Học thuộc, vì vấn đáp hay hỏi:
- **Kiểm thử:** 89 test đạt (Booking 44, Payment 14, Marketing 12, Identity 11, Catalog 2, CommonDTO 1…).
- **k6 bản cũ:** 1.000 request → 1 thành công / 999 xung đột, P95 ≈ 2,26 giây. Bản cũ **chưa bắt JWT**, nên không đại diện bản hiện tại.
- **k6 bản JWT:** 50 tài khoản → 1 / 49.
- **Tầng 2:** Git + PR, `docker compose` + `demo.py`, `.env` không commit, test, OWASP, README, khai báo AI.
- **Giới hạn:** chưa test VNPay end-to-end, chưa đo failover Redis, JWT chưa thu hồi tức thời.

---

## GIAI ĐOẠN 2 – LUYỆN ĐỀ (giờ 7 → 12)

| Giờ | Việc | Cách làm |
|---|---|---|
| 7:00–7:50 | **Đề số 9 – Phần A** (`report/de_mau_chinh_thuc/de_so_9/de/GenreLabExam.java`) | Bấm giờ 45 phút, không mở `dap_an/`, không AI |
| 7:50–8:05 | Đề số 9 – Phần B (`PromotionUsageExam.java`) | Bấm 10 phút |
| 8:05–8:30 | Chấm bằng output + đọc `GOI_Y_VAN_DAP.md` | Ghi lại lỗi sai vào một tờ "sổ lỗi" |
| 8:30–8:40 | Nghỉ | |
| 8:40–9:40 | **Đề số 10** (nhờ mình soạn mới) | Bấm giờ như thi thật |
| 9:40–10:20 | Đề số 8 (Redis giữ ghế + SeatClaim) làm lại | Không cần bấm giờ chặt; tập trung phần tất cả hoặc không có gì và duyệt `getCause()` |
| 10:20–11:20 | **Luyện vấn đáp**: tự nói to câu trả lời các ô "Tự kiểm" ở trên + câu hỏi trong 2 file GOI_Y | Trả lời theo khung: *khái niệm → file trong source → bỏ đi thì hỏng gì* |
| 11:20–12:00 | Ôn sổ lỗi + chuẩn bị máy | `java -version`; nhớ `javac -encoding UTF-8`; mở sẵn source và báo cáo PDF |

### Mẫu code Java phải gõ được không cần tra (các đề đều dùng)
```java
Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")    // bỏ dấu
list.stream().distinct().toList()                                          // bỏ trùng
repo.findBySlug(slug).orElseThrow(() -> new EntityNotFoundException("..."))
for (Throwable c = e; c != null; c = c.getCause())                         // duyệt chuỗi nguyên nhân
    if (c instanceof SQLException sql && "23505".equals(sql.getSQLState())) { ... }
if (t instanceof IllegalArgumentException) return new ApiError(400, ...);  // ánh xạ lỗi
// tất cả hoặc không có gì: vòng 1 kiểm tra hết -> vòng 2 mới ghi
```
