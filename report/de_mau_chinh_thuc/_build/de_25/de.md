<!--ENV: TransactionInterceptor (proxy AOP của @Transactional), Environment của Spring Boot (profile, biến môi trường, placeholder) và Flyway được rút gọn thành hàm tĩnh; dữ liệu cấu hình lấy từ bookingservice/src/main/resources.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 25 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hai cơ chế **Tầng 1 – chọn thêm** của Spring Boot mà báo cáo trình bày ở Mục 2.4 (*"AOP, proxy, transaction, profile và tự cấu hình"*):

**(a) `@Transactional` qua proxy AOP.** Viết phần lõi của `TransactionInterceptor`:
- Quy tắc rollback mặc định.
- `rollbackFor`.
- `REQUIRED` tham gia transaction đang có (con lỗi thì cả transaction bị đánh dấu *rollback-only*).
- `REQUIRES_NEW` mở transaction độc lập.

Kịch bản T6 (viết sẵn) minh họa self-invocation, giống `ProxyTransactionTest`.

**(b) Cấu hình theo profile.** Viết cách Spring Boot chọn giá trị của một khóa cấu hình theo thứ tự ưu tiên:
- biến môi trường (relaxed binding);
- `application-<profile>.yml`;
- `application.properties`.

Kèm theo việc thay placeholder `${DB_URL:...}` như trong `application-dev.yml`/`application-prod.yml` của BookingService.

1. **TODO 1 – shouldRollback:** `RuntimeException`/`Error` → rollback. Lỗi checked → **commit**, trừ khi khai báo trong `rollbackFor`.
2. **TODO 2 – execute:** tham gia hoặc tạo transaction mới; commit hoặc rollback; ném `UnexpectedRollbackException` khi transaction bị đánh dấu rollback-only mà hàm cha vẫn kết thúc bình thường.
3. **TODO 3 – resolveProperty:** biến môi trường (`spring.datasource.url` ↔ `SPRING_DATASOURCE_URL`) → file của profile (`SPRING_PROFILES_ACTIVE` hoặc `spring.profiles.active=dev`) → `application.properties`; rồi thay placeholder; thiếu biến và không có giá trị mặc định → lỗi.
4. Chạy chương trình và đối chiếu 13 dòng kết quả. Lưu ý `db` dùng **chung** cho các dòng T, nên dữ liệu tích lũy dần.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

- `application.properties`: `spring.profiles.active=dev`.
- **dev**: `server.port=${SERVER_PORT:8082}`, `spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/cgv}`, `baseline-on-migrate=true`, `cooldown-enabled=${SEAT_LOCK_COOLDOWN_ENABLED:false}`.
- **prod**: `spring.datasource.url=${DB_URL}` (**không có giá trị mặc định**), `baseline-on-migrate=false`.

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 2/3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** quản lý tiến hóa schema bằng Flyway: version, checksum, baseline, validate khi khởi động.

Theo tài liệu các tầng, đây là mục *khả năng tái lập*, nằm giữa Tầng 2 và Tầng 3.

Báo cáo (Mục 3.3) và README mục 5 ghi:
- Flyway chạy khi ứng dụng khởi động; mỗi service có **bảng lịch sử riêng** (`flyway_booking_schema_history`).
- Hibernate dùng `ddl-auto: validate`.
- *"Baseline 0 trong profile dev cho phép V1 vẫn được thực hiện khi schema dùng chung đã có bảng của dịch vụ khác"*, còn prod đặt `baseline-on-migrate: false`.
- README mục 9 dặn: lỗi *"Flyway checksum/schema validation"* thì *"Không xóa volume hoặc sửa lịch sử để bỏ qua lỗi"*.

Hãy viết `migrate`, thực hiện theo thứ tự:
1. Baseline (hoặc báo lỗi) khi schema chung đã có bảng mà chưa có lịch sử.
2. Validate các migration đã chạy: còn file không, checksum còn khớp không.
3. Chặn migration cũ chưa chạy (out-of-order).
4. Áp các phiên bản mới theo thứ tự.

Lưu ý: checksum dùng CRC32 như Flyway; không chạy SQL thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 8 dòng.
1. DB mới → áp V1–V4.
2. Khởi động lại → không làm gì.
3. Sửa V2 đã chạy → **checksum mismatch**.
4. Prod + schema chung chưa có lịch sử → lỗi *non-empty schema*.
5. Dev baseline 0 → ghi baseline v0 rồi áp V1–V4.
6. Thêm V3_1 khi đã ở v4 → lỗi *not applied*.
7. Xóa file V4 → lỗi *not resolved locally*.
8. Thêm V5 → áp đúng 1.

```text
{{B_OUT}}
```

{{FOOTER}}