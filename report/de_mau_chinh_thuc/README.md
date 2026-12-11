# Bộ đề thực hành tại chỗ (mẫu tự luyện) – CineMatrix

Mỗi thư mục `de_so_NN/` gồm:

| File | Dùng khi nào |
|---|---|
| `DE_SO_NN.md` | Tờ đề: Phần A (45 phút) + Phần B "Xác nhận Tầng 3" (10 phút) + output mong đợi |
| `de/*.java` | Khung mã để tự giải. Chạy `javac -encoding UTF-8 X.java && java X` |
| `dap_an/*.java` | Lời giải. **Chỉ mở sau khi giải xong** |
| `GOI_Y_VAN_DAP.md` | Đối chiếu với tài liệu "các tầng", bẫy hay gặp, câu hỏi vấn đáp, điểm yếu thật trong source |

## Danh sách đề

| Đề | Phần A – Tầng 1 (service nào) | Phần B – Tầng 3 | Mục tài liệu |
|---|---|---|---|
| 8 | Giữ/nhả ghế Redis Lua (Booking) – *Phần A là Tầng 3, chỉ dùng để luyện thêm* | SeatClaim UNIQUE khi Redis hết TTL | C2 |
| **9** | Thể loại phim theo slug, theo Hands-on Lab (Catalog) | Consumer Kafka lũy đẳng (Marketing) | C2.2 |
| **10** | Tạo voucher + Bean Validation + tính giảm giá (Marketing) | Giữ lượt voucher nguyên tử bằng Lua, 200 luồng | C2.1 + Saga |
| **11** | Xem/sửa phim, chuyển trạng thái chiếu (Catalog) | Cache-aside `@Cacheable`/`@CacheEvict` + TTL + self-invocation | C2.1 Cache |
| **12** | Tạo đơn: kiểm tra đầu vào, tính tiền ghế (Booking) | Transactional Outbox + Debezium so với dual-write | C2.2 / C2.7 Kafka |
| **13** | Xem đơn của chính chủ + `confirmBooking` lũy đẳng, so tiền bằng `BigDecimal` (Booking) | Retry + backoff + DLT, thứ tự theo key | C2.2 Kafka |
| **14** | Khách hủy đơn + tra đơn đang chờ (Booking) | Saga `rollbackBooking`: bù trừ không nuốt lỗi, thử lại | C2.7 Microservices |
| **15** | Tạo suất chiếu: múi giờ VN, trùng lịch (Catalog) | gRPC client: deadline, thử lại, ánh xạ 400/503 | C2.7 Microservices |
| **16** | Tìm phim dự phòng bằng SQL + phân trang (Catalog) | Analyzer + fuzzy + edge_ngram + trọng số trường | C2.4 Elasticsearch |
| **17** | Sơ đồ ghế ghép DB + Redis (Booking, tính năng đề xuất) | AfterCommit + STOMP topic theo suất chiếu | C2.3 WebSocket |
| **18** | Đăng ký OTP + giới hạn nhập sai (Identity) | IPN VNPay: HMAC-SHA512, RspCode, IPN gửi trùng | C2.5 Tích hợp bên thứ ba |

### Nhóm đề bám sát bài Hands-on Lab (Phụ lục F – Genre / SlugUtils) – ưu tiên luyện

Đề mẫu chính thức của thầy ghi Phần A *"theo bài Hands-on Lab"*, nên đây là nhóm sát với đề thật nhất (cùng với đề 9).

| Đề | Phần A – Tầng 1 (mở rộng từ lab) | Phần B – Tầng 3 | Mục tài liệu |
|---|---|---|---|
| **19** | `getGenreById` + `updateGenre` (`...AndIdNot`, dirty checking, không gọi `save`) | Cache danh sách `genres:all`: khóa trang-cỡ-sắp xếp, `allEntries`, TTL 24 giờ | C2.1 Cache |
| **20** | `deleteGenre` (409 khi phim đang dùng) + `generateUniqueSlug` cho Article (`-2`, `-3`, `IdNot` khi sửa) | Race tạo slug: bắt 23505 → sinh lại và thử lại | C2 đồng thời |
| **21** | Gán/bỏ thể loại cho phim (`MovieGenreServiceImpl`, khóa kép) | Khử N+1 bằng nạp theo lô `IN`, **đếm câu SQL** (8 → 4) | C2.1 Tối ưu truy vấn |
| **22** | **Tự viết 3 unit test** kiểu Mockito (Bước 5 + Thử thách 3), chấm bằng 3 bản cài lỗi | Kiểm chứng k6 "1.000 → 1/999", tái hiện sự cố *HTTP 200 nhưng DTO rỗng* | Test + C2 |

### Nhóm đề lấp lỗ hổng Tầng 1 (Spring Boot – mục F2 của tài liệu)

| Đề | Phần A – Tầng 1 | Phần B | Mục tài liệu |
|---|---|---|---|
| **23** | **IoC/DI** (bắt buộc lõi): container mini – constructor injection, singleton, `@Primary` (`AppConfig.objectMapper` vs `jacksonObjectMapper`), vòng phụ thuộc báo lỗi **lúc khởi động** | Kong: route tiền tố dài nhất, `strip_path`, rate-limiting 5/phút | C2.7 API gateway |
| **24** | **Spring Security**: `CustomAuthoritiesConverter`, `SecurityFilterChain`, `@PreAuthorize hasAnyAuthority`, 401 khác 403, token hết hạn ở endpoint công khai, bẫy `hasRole` (thiếu `ROLE_`) | Redis cooldown chống lạm dụng giữ ghế (bộ đếm TTL trượt + khóa phạt 15 phút) | C2 Redis |
| **25** | **AOP `@Transactional`** (checked vẫn commit, `rollbackFor`, rollback-only → `UnexpectedRollbackException`, `REQUIRES_NEW`, self-invocation) + **profile/cấu hình** (env → profile yml → properties, `${DB_URL:...}`) | Flyway: baseline, checksum, out-of-order, file bị xóa | Tầng 2 tái lập |

### Độ phủ Tầng 1 sau khi có đề 23–25

| Mục Tầng 1 (F2) | Đề luyện |
|---|---|
| IoC và DI (lõi) | **23** (+ vấn đáp ở mọi đề) |
| REST controller + tầng service (lõi) | gần như mọi đề |
| Spring Data JPA (lõi) | 9, 13, 14, 16, 19, 20, 21 |
| Bean Validation | 10, 21 |
| Configuration và profile | **25** |
| Spring Security | **24**, 12, 13, 14 |
| AOP | **25**, 11, 17 |
| Exception handler toàn cục | mọi đề |
| Test slice / unit test | 22 |

**Thứ tự luyện gợi ý:** 9 → 19 → 22 → **23 → 24 → 25** → 20 → 21 → 10 → các đề 11–18 theo mục Tầng 3 bạn còn yếu.

## Cách các đề 11–25 được tạo (để soạn thêm đề)

Nguồn nằm trong `_build/de_NN/`:
- `<Class>.java`: lời giải đầy đủ. Dòng `// @STUB <câu lệnh>` đặt ngay trên hàm TODO.
- `de.md`: tờ đề có placeholder.
- `goi_y.md`: gợi ý chấm và vấn đáp.
- `order.txt`: tên class Phần A và Phần B.

```bash
cd report/de_mau_chinh_thuc/_build && python build.py 11 12 13 14 15 16 17 18 19 20 21 22 23 24 25
```

Script sẽ:
1. Sinh `dap_an/` và `de/` (thay thân hàm TODO bằng stub).
2. Biên dịch và chạy **cả hai**.
3. Lấy output **thật** của lời giải ghép vào tờ đề.

Vì vậy output in trong đề luôn khớp với lời giải.
