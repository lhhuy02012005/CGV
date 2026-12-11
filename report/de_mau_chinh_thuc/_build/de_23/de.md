<!--ENV: Spring IoC container được rút gọn thành lớp Context nhỏ (BeanDefinition, singleton, constructor injection); Kong được rút gọn thành bảng route lấy từ apigateway/kong-dev.yml.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 23 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Phần **bắt buộc lõi** của Spring Boot: **IoC và Dependency Injection**. Hãy tự viết phần cốt lõi của một IoC container thu nhỏ, đủ để khởi động "BookingService":
- Chọn bean cho một kiểu phụ thuộc, có xét `@Primary`. Ví dụ `AppConfig.objectMapper()` (Listing 1) gặp `jacksonObjectMapper` do Spring Boot tự cấu hình.
- Tạo bean bằng **constructor injection**, mỗi bean là **singleton**.
- Phát hiện **vòng phụ thuộc** ngay **lúc khởi động**, không phải lúc biên dịch.
- In báo cáo lỗi kiểu "APPLICATION FAILED TO START".

1. **TODO 1 – resolveCandidate:** không có ứng viên → `NoSuchBeanDefinitionException`; một ứng viên → chọn nó; nhiều ứng viên → chọn cái duy nhất có `@Primary`, không có thì `NoUniqueBeanDefinitionException`.
2. **TODO 2 – getBean:**
   - Đã tạo → trả lại đúng đối tượng đó (singleton).
   - Đang tạo dở mà bị yêu cầu lại → `BeanCurrentlyInCreationException`, kèm chuỗi vòng.
   - Ngược lại → tạo đệ quy các phụ thuộc trong constructor rồi mới tạo bean.
3. **TODO 3 – failureAnalysis:** chuyển từng loại ngoại lệ thành dòng báo cáo khởi động.
4. Chạy chương trình và đối chiếu 8 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Ngữ cảnh giống BookingService:

```
bookingController(BookingService)
bookingServiceImpl(BookingRepository, ObjectMapper, SeatLockService)
seatLockServiceImpl(StringRedisTemplate)
bookingRepository
stringRedisTemplate
objectMapper (@Primary)
jacksonObjectMapper
```

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** API Gateway (Kong) làm cổng vào duy nhất cho nhiều dịch vụ: định tuyến theo tiền tố đường dẫn, `strip_path`, và giới hạn tần suất.

Báo cáo (Mục 1.3) ghi: hệ thống chạy local với *"Redis, Kafka, Elasticsearch, Keycloak và Kong"*. Lát cắt k6 đi qua `http://localhost:8000` (Kong). `apigateway/kong-dev.yml` khai báo:
- `catalog-route` với `strip_path: true` tới `http://catalog-service:8083/api/v1`.
- `catalog-direct-route` với `strip_path: false`.
- Route riêng `/api/v1/auth/register/init` có plugin `rate-limiting` **5 lần/phút** để chống spam gửi OTP.

Hãy viết `proxy`:
- Chọn route có tiền tố **khớp dài nhất**.
- Áp giới hạn tần suất theo phút.
- Dựng URL upstream: `strip_path` cắt tiền tố, không cắt thì giữ nguyên đường dẫn; giữ query string.
- Không khớp route nào → 404 với thông điệp chuẩn của Kong.

Lưu ý: đây là mô phỏng bảng định tuyến, không chạy Kong thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 8 dòng.
1. `/api/v1/catalogs/movies` → `…:8083/api/v1/movies` (đã cắt `/catalogs`).
2. `/api/v1/movies/M1` → giữ nguyên đường dẫn.
3. `/register/init` thắng route ngắn hơn `/auth`.
4. Lần thứ 6 trong cùng phút → `429`; sang phút mới thì qua được.
5. `/api/v2` → 404.
6. `/api/v1/paymentsXYZ` vẫn khớp, vì Kong khớp **tiền tố**.

```text
{{B_OUT}}
```

{{FOOTER}}