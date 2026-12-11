<!--ENV: ShowtimeServiceImpl.createShowtime, GlobalExceptionHandler và CatalogGrpcClient (gRPC stub) được rút gọn thành hàm tĩnh/lớp giả; đồng hồ cố định ở 10:00 ngày 13/11/2026 giờ Việt Nam.-->
# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 15 – MẪU TỰ LUYỆN)

{{HEADER}}

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện chức năng **tạo suất chiếu** của CatalogService:
- Kiểm tra thời gian theo **múi giờ Việt Nam** (`Asia/Ho_Chi_Minh`).
- Kiểm tra suất chiếu nằm trong thời gian phát hành của phim.
- Chặn **trùng lịch** trong cùng phòng (bỏ qua suất đã `CANCELLED`).
- `GlobalExceptionHandler` trả 400/404/500.

1. **TODO 1 – validateShowtimeTime:** kiểm theo thứ tự:
   1. ngày chiếu không trước hôm nay;
   2. giờ kết thúc sau giờ bắt đầu;
   3. ngày của giờ bắt đầu **theo giờ Việt Nam** phải bằng ngày chiếu;
   4. giờ bắt đầu không ở quá khứ.
2. **TODO 2 – createShowtime:**
   - Thứ tự: phim (404) → khoảng phát hành của phim (400) → phòng (404) → thời gian → trùng lịch (400) → lưu.
   - Hai suất trùng lịch khi `start₁ < end₂` **và** `end₁ > start₂` (so sánh **chặt**).
3. **TODO 3 – toResponse:** `IllegalArgumentException` → 400; `EntityNotFoundException` → 404; còn lại → 500 "Lỗi hệ thống".
4. Chạy chương trình và đối chiếu 11 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

- Bây giờ: **10:00 ngày 13/11/2026** (giờ Việt Nam).
- Phim **M1**: phát hành 01/11/2026, kết thúc 31/12/2026. Phim **M2**: phát hành 18/12/2026.
- Phòng **R1** đã có:
  - **SH1** ngày 20/11, 19:00–21:46, `SCHEDULED`;
  - **SH2** ngày 20/11, 22:00–23:30, `CANCELLED`.

**Chỉ viết các hàm TODO.**

```java
{{A_CODE}}
```

## 3. Kết quả mong đợi (Output)

```text
{{A_OUT}}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** gọi gRPC giữa các service có deadline, thử lại có kiểm soát và ánh xạ lỗi đúng loại.

Báo cáo (Mục 3.2) ghi: Booking *"lấy thông tin suất chiếu qua Catalog gRPC"* trước khi tạo đơn. Mục 6.4 ghi một lần chạy k6 *"thất bại 2 HTTP 400 vì Catalog gRPC đang khởi động"*. Catalog chưa sẵn sàng là **lỗi tạm thời của hạ tầng**, không phải lỗi dữ liệu của người dùng, nên trả 400 là sai.

Hãy viết `getShowtimePricing`:
- Mỗi lần gọi có **deadline 2000 ms**.
- Lỗi nghiệp vụ (`INVALID_ARGUMENT`, `NOT_FOUND`, `FAILED_PRECONDITION`) → 400 với thông điệp Catalog trả, **không** thử lại.
- Lỗi tạm thời (`UNAVAILABLE`, `DEADLINE_EXCEEDED`) → thử tối đa 3 lần, chờ 200 ms × số lần đã thử; vẫn lỗi → **503**.
- Lỗi khác (`INTERNAL`) → 503 ngay, **không lộ** stack trace của Catalog.

Lưu ý: `FakeStub` mô phỏng gRPC theo kịch bản cho trước; `calls` đếm số lần gọi thật.

```java
{{B_CODE}}
```

**Kết quả cần thấy:** 7 dòng.
1. Gọi thành công ngay, 1 lần.
2. `UNAVAILABLE` rồi thành công: 2 lần gọi, chờ `[200]`.
3. Treo cả 3 lần → 503: 3 lần gọi, chờ `[200, 400]`.
4. `NOT_FOUND` → 400, gọi 1 lần.
5. `FAILED_PRECONDITION` → 400, gọi 1 lần.
6. `INTERNAL` → 503, thông điệp chung, gọi 1 lần.
7. Chậm rồi lỗi nghiệp vụ → 400 sau 2 lần gọi.

```text
{{B_OUT}}
```

{{FOOTER}}