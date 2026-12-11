# Gợi ý chấm và vấn đáp – Đề số 25 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_25.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A (a) | **Tầng 1 – CHỌN THÊM: AOP** (proxy, `@Transactional`) | Báo cáo 2.4, `ProxyTransactionTest` (rollback + self-invocation), `BookingServiceImpl.createBooking` (`@Transactional`) |
| A (b) | **Tầng 1 – CHỌN THÊM: configuration và profile** | `application.properties` (`spring.profiles.active=dev`), `application-dev.yml`, `application-prod.yml` (`${DB_URL:...}`, `baseline-on-migrate`), `docker-compose-*.yml` truyền biến môi trường |
| B | Tầng 2 (khả năng tái lập) / dữ liệu – Flyway | Báo cáo 3.3, README mục 5 và 9, `flyway_booking_schema_history`, `db/migration/V1..V4` |

> Nói rõ khi vấn đáp: Flyway **không** nằm trong danh sách kỹ thuật Tầng 3 (Phần C) của tài liệu, mà gần với Tầng 2 "khả năng tái lập". Đề giữ phần này vì báo cáo dành riêng Mục 3.3 cho nó.

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| T2 | Rollback với mọi ngoại lệ | Sai so với Spring: `IOException` (checked) **mặc định vẫn commit**, nên BK2 phải có trong `db` |
| T3 | Bỏ qua `rollbackFor` | BK3 bị commit |
| T4 | Hàm con REQUIRED tự mở transaction riêng | BK4 được commit, không có `UnexpectedRollbackException` |
| T5 | REQUIRES_NEW ghi vào transaction của cha | Mất `AUDIT-BK5` khi cha rollback, tức là ghi log kiểm toán thất bại đúng lúc cần nhất |
| C2 | Biến môi trường không thắng file yml | Docker không đổi được cổng |
| C3 | Không làm relaxed binding | `SPRING_DATASOURCE_URL` bị bỏ qua |
| C6 | Trả `"${DB_URL}"` nguyên văn | Ứng dụng prod kết nối tới URL rác; Spring thật **không khởi động được** |
| B-3 | Không so checksum | Sửa migration cũ trôi qua, DB các máy lệch nhau |
| B-5 | Baseline xong không áp V1 | Với `baseline-version: 0`, V1 > 0 nên **phải** chạy (đó là lý do dự án chọn 0) |
| B-6 | Áp luôn V3_1 | Tương đương `outOfOrder=true`, không phải mặc định |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm Tầng 1)** Vì sao `@Transactional` chỉ rollback `RuntimeException`? (Quy ước EJB: lỗi checked được coi là kết quả nghiệp vụ "có thể dự đoán".) `BookingServiceImpl` gặp lỗi khi ghi Outbox thì làm gì để chắc chắn rollback? (Bọc thành `BusinessException`/`IllegalStateException`, đều là RuntimeException; báo cáo 3.2.)
2. Tình huống T4 thường gặp ở đâu trong dự án? Ví dụ service cha gọi `seatClaimRepository.saveAndFlush`: repository có `@Transactional` riêng, ném `DataIntegrityViolationException`, transaction bị đánh dấu rollback-only. Bắt lỗi rồi chạy tiếp là sai.
3. T6 = `ProxyTransactionTest.selfInvocation`. Ba cách sửa? (Tách sang bean khác, tự tiêm proxy của chính mình, `TransactionTemplate`.)
4. `application.properties` đặt `spring.profiles.active=dev`. Chạy production mà quên `SPRING_PROFILES_ACTIVE=prod` thì sao? (Chạy với cấu hình dev, `baseline-on-migrate: true`, lại có mật khẩu mặc định `postgrespassword`.)
5. Vì sao prod để `${DB_URL}` **không** có giá trị mặc định? (Thiếu cấu hình thì phải **không khởi động được**, còn hơn âm thầm trỏ về localhost.)
6. **(Flyway)** Đã lỡ sửa V2 trên máy dev thì làm gì? (Hoàn tác nội dung V2 và viết V5 mới; chỉ dùng `flyway repair` khi hiểu rõ hậu quả. README dặn không sửa lịch sử để vượt lỗi.)
7. Vì sao mỗi service có bảng lịch sử Flyway riêng trong cùng schema `public`? (Năm service dùng chung một DB local; chung một bảng thì version V1 của Booking và Catalog đụng nhau.)
