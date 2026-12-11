# TÓM TẮT ĐỒ ÁN: XÂY DỰNG HỆ THỐNG ĐẶT VÉ XEM PHIM TRỰC TUYẾN

| | |
|---|---|
| **Môn học** | Quản lý dự án phần mềm, Khoa CNTT – Trường Đại học Sài Gòn |
| **Nhóm** | Nhóm 20: Vũ Hồng Vĩnh Khang (trưởng nhóm), Nguyễn Văn Khanh, Huỳnh Chí Văn, Hoàng Phong Vũ, Lê Khang Huy |
| **Giảng viên hướng dẫn** | ThS. Nguyễn Minh Cảnh |
| **Khách hàng** | Hệ thống cụm rạp CGV (đại diện: Ban quản lý cụm rạp) |
| **Thời gian** | 8 tuần, 07/09/2026 – 01/11/2026 |
| **Ngân sách** | 110.000.000 đồng (gồm 10% dự phòng) |

Tài liệu này tóm tắt báo cáo chính *BaoCao_QLDAPM_CGV*. Số trang, số bảng và số hình ghi trong ngoặc là vị trí trong báo cáo chính.

## Các con số chính

| Nội dung | Con số | Vị trí trong báo cáo |
|---|---|---|
| Phạm vi | 2 phân hệ: Quản trị 8 mục, Khách hàng 6 mục | Mục 1.2.4, trang 6–7 |
| Danh sách chức năng | 21 nhóm, 70 chức năng cấp 2, 47 chức năng cấp 3 (138 dòng) | Bảng 1.1, trang 1–6 |
| Sản phẩm trên PBS | 70 = 23 (người dùng) + 47 (quản lý) | Hình 1.2–1.3, trang 13–14 |
| Công việc | 24 công việc (A → X), 6 nhóm TBS, 5 giai đoạn | Hình 1.1; Bảng 1.6; Bảng 2.1 |
| Đường găng | A – E – M – U – X = 8 tuần | Bảng 2.1, trang 17–18 |
| Chi phí nhân công | 72,1 triệu đồng cho 168,5 ngày công | Bảng 1.2–1.3, trang 8–10 |
| Rủi ro | 6 rủi ro, cao nhất R1 (20 điểm) | Bảng 4.1–4.2 |

## 1. Tổng quan dự án

Mua vé tại quầy thường quá tải vào giờ cao điểm, khách khó chọn ghế ưng ý, còn rạp dễ sai sót khi điều phối lịch chiếu và kiểm soát doanh thu. Dự án xây dựng một nền tảng đặt vé trực tuyến cho cả khách hàng và cụm rạp.

**Mục tiêu chính (mục 1.2.3):**
- Khách tra cứu phim, rạp, lịch chiếu và đặt vé trực tuyến mọi lúc, mọi nơi.
- Chọn ghế trực quan theo sơ đồ phòng chiếu, cập nhật trạng thái ghế theo thời gian thực.
- Thanh toán điện tử an toàn, áp dụng mã ưu đãi, phát hành vé điện tử kèm mã QR.
- Rạp quản lý tập trung phim, phòng chiếu, sơ đồ ghế, lịch chiếu và đơn vé.
- Soát vé nhanh bằng quét mã QR hoặc nhập mã vé.
- Thống kê doanh thu, số vé bán và phim được quan tâm để hỗ trợ ra quyết định.
- Hệ thống bảo mật, phân quyền chặt chẽ và sẵn sàng mở rộng.

## 2. Phạm vi và chức năng

| Phân hệ Quản trị (8 mục) | Phân hệ Khách hàng (6 mục) |
|---|---|
| Bảo mật và phân quyền | Tra cứu phim |
| Quản lý phim | Tra cứu cụm rạp và lịch chiếu |
| Cụm rạp, phòng chiếu, loại ghế, sơ đồ ghế | Quản lý và điều phối đơn hàng |
| Lịch chiếu | Chọn ghế và tạo đơn đặt vé |
| Đơn đặt vé và giao dịch thanh toán | Thanh toán và áp dụng ưu đãi |
| Khuyến mãi | Quản lý vé đã đặt |
| Soát vé (check-in) | |
| Báo cáo và thống kê | |

- **Danh sách chức năng (Bảng 1.1)** chia 3 cấp: 21 nhóm chức năng (9 của khách hàng, 12 của quản trị), 70 chức năng cấp 2 và 47 chức năng cấp 3.
- **Ngoài phạm vi:** ứng dụng di động, bán bắp nước và các chức năng không có trong Bảng 1.1.

## 3. Phân rã công việc và sản phẩm

**PBS** (cấu trúc phân rã sản phẩm) trả lời câu hỏi "làm ra cái gì". PBS có 70 sản phẩm, khớp đúng 70 chức năng cấp 2 của Bảng 1.1:
- Phân hệ người dùng: 9 nhóm, 23 sản phẩm.
- Phân hệ quản lý: 12 nhóm, 47 sản phẩm.

**TBS** (cấu trúc phân rã công việc) trả lời câu hỏi "phải làm gì". TBS có 24 công việc chia 6 nhóm:

| Nhóm TBS | Công việc |
|---|---|
| 1. Phân tích yêu cầu và thiết kế | A, B, C, D, E |
| 2. Chuẩn bị môi trường phát triển | F, G, H, I |
| 3. Phát triển chức năng người dùng | J, K, L, M |
| 4. Phát triển chức năng quản trị | N, O, P, Q |
| 5. Tích hợp và kiểm thử hệ thống | R, S, T, U |
| 6. Triển khai và hoàn thiện dự án | V, W, X |

Theo thời gian, cùng 24 công việc này được gom thành **5 giai đoạn** (Bảng 1.6). Nhóm 3 và 4 chạy song song nên gộp chung một giai đoạn.

| Giai đoạn | Thời gian | Công việc chính |
|---|---|---|
| 1.0 Khởi tạo và lập kế hoạch | 07/09 – 13/09 | Phân tích yêu cầu, xác định phạm vi, lập kế hoạch, họp kick-off |
| 2.0 Phân tích yêu cầu và thiết kế | 14/09 – 20/09 | Thiết kế giao diện, CSDL, kiến trúc; chuẩn bị môi trường |
| 3.0 Phát triển hệ thống | 21/09 – 11/10 | Thi công phân hệ khách hàng và phân hệ quản lý |
| 4.0 Kiểm thử hệ thống | 12/10 – 18/10 | Tích hợp; kiểm thử API, nghiệp vụ, hiệu năng, bảo mật; sửa lỗi |
| 5.0 Triển khai và bàn giao | 19/10 – 01/11 | Triển khai thực tế, kiểm tra sau triển khai, nghiệm thu |

## 4. Quản lý thời gian

- **Ước lượng PERT:** mỗi công việc có 3 ước lượng: lạc quan (O), khả năng nhất (M), bi quan (P). Thời gian kỳ vọng tính theo công thức **TE = (O + 4M + P) / 6**, đơn vị tuần (Bảng 2.1).
- **Quan hệ trước sau:**
  - A, B, C bắt đầu ngay.
  - D–I chờ A, B, C xong.
  - J–Q chờ D–I xong.
  - R–U chờ J–Q xong.
  - V, W, X chờ R–U xong.
- **Đường găng:** A → E → M → U → X = 1 + 1 + 3 + 1 + 2 = **8 tuần**. Các công việc trên đường găng có dự trữ bằng 0, nên trễ một việc là trễ cả dự án.
- **Thời gian dự trữ:** J, K, N, O chỉ cần 1 tuần trong khung tuần 3–5, nên dư 2 tuần. L và P dư 1 tuần.
- **Sơ đồ:**
  - Gantt (Hình 2.1, trang 16): độ dài mỗi thanh bằng TE × 7 ngày lịch.
  - AOA (Hình 2.2, trang 19) và AON (Hình 2.3, trang 20): thể hiện cùng một mạng công việc.
  - OPPM: Hình 1.4.

## 5. Chi phí

**Đơn giá nhân công (Bảng 1.2):** trưởng nhóm 500.000 đ/ngày, các thành viên 400.000 đ/ngày.

**Phân bổ chi phí theo giai đoạn (Bảng 1.5, triệu đồng):**

| Giai đoạn | Nhân công | Văn phòng | Thiết bị, hạ tầng | Năng lượng | Khác | Tổng |
|---|---|---|---|---|---|---|
| 1. Lập kế hoạch | 5,2 | 0,5 | 0,0 | 0,2 | 0,5 | 6,4 |
| 2. Phân tích và thiết kế | 10,2 | 1,0 | 6,0 | 0,5 | 0,5 | 18,2 |
| 3. Phát triển hệ thống | 38,0 | 2,0 | 2,0 | 1,0 | 1,0 | 44,0 |
| 4. Kiểm thử hệ thống | 14,5 | 1,0 | 9,4 | 0,5 | 0,5 | 25,9 |
| 5. Triển khai và bàn giao | 4,2 | 0,5 | 0,0 | 0,3 | 0,5 | 5,5 |
| **Cộng** | **72,1** | **5,0** | **17,4** | **2,5** | **3,0** | **100,0** |
| Dự phòng phí (10%) | | | | | | 10,0 |
| **Tổng ngân sách** | | | | | | **110,0** |

Thiết bị và hạ tầng (Bảng 1.4, 17,4 triệu) gồm: máy chủ cloud, tên miền, chứng chỉ SSL, phí cổng VNPay, dịch vụ email/OTP, máy in nhiệt, máy quét mã, thiết bị POS và bản quyền phần mềm.

**Chi phí nhân công từng thành viên** (việc có nhiều người làm thì chia đều ngày công):

| Thành viên | Vai trò | Ngày công | Thành tiền |
|---|---|---|---|
| Vũ Hồng Vĩnh Khang | Quản lý dự án / Fullstack | 47 | 23.500.000 đ |
| Nguyễn Văn Khanh | Backend / Database / Tester | 45,5 | 18.200.000 đ |
| Huỳnh Chí Văn | Backend Developer / System | 38 | 15.200.000 đ |
| Hoàng Phong Vũ | Frontend Developer | 21 | 8.400.000 đ |
| Lê Khang Huy | UI/UX Designer | 17 | 6.800.000 đ |
| **Tổng** | | **168,5** | **72.100.000 đ** |

## 6. Quản lý nhân sự

- **Huy động (Bảng 3.1):** dùng 5 thành viên, không thuê ngoài.
  - Giai đoạn 3 cần nhiều nhân lực nhất (90 ngày công), cả nhóm cùng thi công.
  - Mỗi đầu việc trọng yếu có một người hỗ trợ. Ví dụ: HCV hỗ trợ NVK phần đặt vé, thanh toán; NVK hỗ trợ HCV phần soát vé, thống kê.
- **Đánh giá hiệu suất (Bảng 3.2):** chấm thang 1–5 theo 4 tiêu chí:
  - Tiến độ 30%, Chất lượng 30%, Phối hợp 20%, Tài liệu và bàn giao 20%.
  - Đánh giá ở họp tuần, cuối mỗi giai đoạn và khi kết thúc dự án.
  - Dưới 3 điểm thì cùng trưởng nhóm tìm nguyên nhân và cách khắc phục.
- **Động viên và phát triển:** ghi nhận kết quả trong họp tuần, giao việc theo năng lực, làm việc theo cặp, chia sẻ kỹ thuật cuối giai đoạn, cân bằng khối lượng.
- **Giải quyết xung đột (4 bước):**
  1. Trao đổi trực tiếp trong 1 ngày.
  2. Trưởng nhóm hòa giải trong 2 ngày.
  3. Thảo luận toàn nhóm, quyết định theo đa số.
  4. Xin ý kiến giảng viên.

  Mọi quyết định đều ghi biên bản.

## 7. Quản lý rủi ro

Điểm rủi ro = Xác suất (P) × Tác động (I). Mức rủi ro: Thấp 1–9, Trung bình 10–15, Cao 16–25 (Bảng 4.2).

| Mã | Rủi ro | P × I | Mức | Biện pháp phòng ngừa chính |
|---|---|---|---|---|
| R1 | Sai lệch thanh toán và đơn đặt vé | 4 × 5 = 20 | Cao | Chỉ phát hành vé khi khớp mã đơn, mã giao dịch và số tiền |
| R2 | Đặt trùng ghế | 3 × 5 = 15 | Trung bình | Kiểm tra và ghi nhận giữ ghế trong cùng một giao dịch CSDL |
| R3 | Soát lại vé đã sử dụng | 3 × 4 = 12 | Trung bình | Một quy tắc xác thực chung cho quét QR và nhập mã |
| R4 | Chậm môi trường thử nghiệm thanh toán | 4 × 3 = 12 | Trung bình | Đăng ký tài khoản thử nghiệm ngay từ đầu giai đoạn phát triển |
| R5 | Vắng thành viên phụ trách việc trọng yếu | 3 × 3 = 9 | Thấp | Mỗi việc trọng yếu có người hỗ trợ; lưu tài liệu ở nơi chung |
| R6 | Lỗi trình bày trên điện thoại | 2 × 2 = 4 | Thấp | Kiểm tra giao diện trên các kích thước màn hình phổ biến |

Mỗi rủi ro đều có đủ 4 chiến lược: **phòng ngừa, giảm thiểu, chuyển giao, chấp nhận** (mục 4.2.4). Chuyển giao chỉ áp dụng khi có bên thứ ba, ví dụ cổng thanh toán ở R1 và R4.

## 8. Kết thúc dự án

**Bàn giao và nghiệm thu (mục 5.1):**
1. Chuẩn bị hồ sơ: mã nguồn theo phiên bản, tài liệu triển khai, hướng dẫn sử dụng, kết quả kiểm thử, danh sách lỗi còn mở.
2. Kiểm tra sau triển khai: chạy lại các luồng tra cứu, chọn ghế, thanh toán, nhận vé và soát vé.
3. Kiểm thử chấp nhận người dùng: đại diện rạp chạy một quy trình hoàn chỉnh, từ tạo suất chiếu đến check-in, kể cả các tình huống thanh toán thất bại và quét lại vé.
4. Xác nhận bàn giao: đối chiếu tiêu chí nghiệm thu, lập biên bản.

**Bài học kinh nghiệm (mục 5.2):**
- Quy tắc chuyển trạng thái của ghế, đơn, giao dịch và vé phải thống nhất ngay từ khâu thiết kế.
- Phân công theo chuyên môn cần đi kèm tài liệu bàn giao nội bộ và người phối hợp.
- Tích hợp bên thứ ba (VNPay sandbox) có thể khác tài liệu:
  - Cần kiểm thử sớm và có phương án dự phòng.
  - Nhóm đã bổ sung cơ chế tự đối soát giao dịch treo để nhả ghế.
- Xử lý đồng thời:
  - Phải có thời hạn giữ ghế và quy tắc hủy đơn quá hạn.
  - Kiểm thử tải với 1.000 tài khoản tranh một ghế cho kết quả 1 lượt thành công và 999 lượt bị từ chối.
- Bảo mật cấu hình:
  - Tách cấu hình môi trường phát triển và môi trường thực tế.
  - Không lưu khóa bí mật trong mã nguồn.

## 9. Kết luận

Nhóm đã lập kế hoạch quản lý dự án cho hệ thống đặt vé xem phim trực tuyến trong 8 tuần với ngân sách 110 triệu đồng. Kế hoạch đi đủ các bước:
- Phạm vi và danh sách chức năng.
- WBS (TBS, PBS) và OPPM.
- Lập lịch PERT, Gantt và sơ đồ mạng.
- Dự toán chi phí và kế hoạch nhân sự.
- Quản lý rủi ro và quy trình bàn giao.

Trọng tâm của dự án là đồng bộ chặt trạng thái ghế, đơn đặt vé, giao dịch thanh toán và vé điện tử. Khi triển khai, nhóm sẽ đối chiếu tiến độ, chi phí và chất lượng thực tế với kế hoạch. Kết quả kiểm thử và biên bản nghiệm thu là căn cứ đánh giá mức độ đáp ứng yêu cầu.
